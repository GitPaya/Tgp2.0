package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GeminiExplanationService
import com.example.data.AppThemeMode
import com.example.data.ExplanationUiState
import com.example.data.FirestoreProgressRepository
import com.example.data.HistoryItem
import com.example.data.PersistedState
import com.example.data.ProgressRepository
import com.example.data.Question
import com.example.data.QuestionBank
import com.example.data.QuestionBankRepository
import com.example.data.QuestionStats
import com.example.data.QuizRun
import com.example.data.QuizSettings
import com.example.data.RemoteUserProfile
import com.example.data.ResultFilter
import com.example.data.ReviewQueueKind
import com.example.data.RunEntry
import com.example.data.Topic
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "TgpViewModel"

enum class AppScreen {
    HOME, QUIZ, RESULT, REVIEW, PROGRESS
}

sealed interface PendingConfirmDialog {
    data class ReplaceSession(val ids: List<String>, val mode: String, val shuffleChoices: Boolean) : PendingConfirmDialog
    data class FinishWithUnanswered(val unansweredCount: Int) : PendingConfirmDialog
    data class ImportProgress(val imported: PersistedState) : PendingConfirmDialog
}

data class TopicProgressRow(
    val topic: Topic,
    val total: Int,
    val seen: Int,
    val attempts: Int,
    val hits: Int
) {
    val accuracyPercent: Int?
        get() = if (attempts > 0) Math.round(100f * hits / attempts) else null
}

data class TgpUiState(
    val isLoading: Boolean = true,
    val bank: QuestionBank = QuestionBank(emptyList(), emptyMap(), emptyList()),
    val persisted: PersistedState = PersistedState(),
    val screen: AppScreen = AppScreen.HOME,
    val topicSearch: String = "",
    val mapOpen: Boolean = false,
    val resultFilter: ResultFilter = ResultFilter.MISSED,
    val explanations: Map<String, ExplanationUiState> = emptyMap(),
    val confirmDialog: PendingConfirmDialog? = null,
    val noticeMessage: String? = null,
    val syncError: String? = null
) {
    val themeMode: AppThemeMode
        get() = AppThemeMode.fromKey(persisted.theme)

    fun availableQuestionIds(): List<String> =
        persisted.settings.topics
            .sorted()
            .flatMap { bank.topics.getOrNull(it)?.questionIds.orEmpty() }

    fun visibleTopics(): List<Topic> {
        val query = topicSearch.trim().lowercase().replace('ё', 'е')
        if (query.isEmpty()) return bank.topics
        return bank.topics.filter { topic ->
            topic.title.lowercase().replace('ё', 'е').contains(query)
        }
    }

    fun queue(kind: ReviewQueueKind, now: Long = System.currentTimeMillis()): List<String> = when (kind) {
        ReviewQueueKind.SAVED -> persisted.marks.reversed()
        ReviewQueueKind.MISTAKES -> bank.questionIds.filter { id ->
            persisted.stats[id]?.lastCorrect == false
        }
        ReviewQueueKind.DUE -> bank.questionIds
            .filter { id -> (persisted.stats[id]?.due ?: Long.MAX_VALUE) <= now }
            .sortedBy { id -> persisted.stats[id]?.due ?: Long.MAX_VALUE }
    }

    fun nextDueTimestamp(now: Long = System.currentTimeMillis()): Long? =
        persisted.stats.values
            .mapNotNull { it.due }
            .filter { it > now }
            .minOrNull()

    fun topicProgressRows(): List<TopicProgressRow> =
        bank.topics.map { topic ->
            val rows = topic.questionIds.mapNotNull { persisted.stats[it] }
            TopicProgressRow(
                topic = topic,
                total = topic.questionIds.size,
                seen = rows.size,
                attempts = rows.sumOf { it.attempts },
                hits = rows.sumOf { it.hits }
            )
        }.sortedWith(
            compareBy<TopicProgressRow> { row ->
                if (row.attempts > 0) row.hits.toDouble() / row.attempts else 2.0
            }.thenByDescending { it.attempts }
        )
}

class TgpViewModel(
    private val bankRepo: QuestionBankRepository,
    private val progressRepo: ProgressRepository,
    private val firestoreRepo: FirestoreProgressRepository,
    private val geminiService: GeminiExplanationService,
    private val currentUserId: String,
    private val currentUserDisplayName: String?
) : ViewModel() {

    private val _uiState = MutableStateFlow(TgpUiState())
    val uiState: StateFlow<TgpUiState> = _uiState.asStateFlow()

    private var remoteSyncJob: Job? = null
    private var seededInitialProfile = false

    init {
        viewModelScope.launch {
            val bank = bankRepo.loadBank()
            val localFallback = progressRepo.load(bank)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    bank = bank,
                    persisted = localFallback
                )
            }
            startCloudObservation(bank, localFallback)
        }
    }

    private fun startCloudObservation(bank: QuestionBank, initialLocal: PersistedState) {
        if (currentUserId.isBlank()) return
        remoteSyncJob?.cancel()
        remoteSyncJob = viewModelScope.launch {
            combine(
                firestoreRepo.observeUserProfile(currentUserId),
                firestoreRepo.observeQuestionStats(currentUserId),
                firestoreRepo.observeHistory(currentUserId)
            ) { profile, remoteStats, remoteHistory ->
                Triple(profile, remoteStats, remoteHistory)
            }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing Firestore user progress", rootError)
                    _uiState.update {
                        it.copy(syncError = rootError.message ?: "Не удалось синхронизировать прогресс.")
                    }
                }
                .collect { (profile, remoteStats, remoteHistory) ->
                    if (profile == null) {
                        if (!seededInitialProfile) {
                            seededInitialProfile = true
                            val seedState = progressRepo.normalize(initialLocal, bank)
                            if (seedState.stats.isNotEmpty() || seedState.history.isNotEmpty() || seedState.marks.isNotEmpty()) {
                                firestoreRepo.syncImportedProgress(currentUserId, currentUserDisplayName, seedState)
                            } else {
                                firestoreRepo.saveUserProfile(currentUserId, currentUserDisplayName, seedState)
                            }
                        }
                        return@collect
                    }

                    val merged = mergeRemoteState(profile, remoteStats, remoteHistory, bank)
                    progressRepo.save(merged)
                    _uiState.update { current ->
                        current.copy(
                            persisted = merged,
                            syncError = null
                        )
                    }
                }
        }
    }

    private fun mergeRemoteState(
        profile: RemoteUserProfile,
        stats: Map<String, QuestionStats>,
        history: List<HistoryItem>,
        bank: QuestionBank
    ): PersistedState {
        val raw = PersistedState(
            version = 2,
            theme = profile.theme,
            settings = profile.settings,
            marks = profile.marks,
            stats = stats,
            history = history,
            session = profile.session,
            result = profile.result
        )
        return progressRepo.normalize(raw, bank)
    }

    fun navigateTo(screen: AppScreen) {
        _uiState.update { it.copy(screen = screen) }
    }

    fun setTheme(mode: AppThemeMode) {
        updateProfileState { it.copy(theme = mode.key) }
    }

    fun setTopicSearch(query: String) {
        _uiState.update { it.copy(topicSearch = query) }
    }

    fun toggleTopic(topicIndex: Int) {
        updateProfileState { state ->
            val current = state.settings.topics
            val updated = if (topicIndex in current) current - topicIndex else (current + topicIndex).distinct()
            state.copy(settings = state.settings.copy(topics = updated))
        }
    }

    fun selectAllTopics(selectAll: Boolean) {
        val all = if (selectAll) _uiState.value.bank.topics.indices.toList() else emptyList()
        updateProfileState { state ->
            state.copy(settings = state.settings.copy(topics = all))
        }
    }

    fun setMode(mode: String) {
        updateProfileState { state ->
            state.copy(settings = state.settings.copy(mode = mode))
        }
    }

    fun setCountOption(count: String) {
        updateProfileState { state ->
            state.copy(settings = state.settings.copy(count = count))
        }
    }

    fun setCustomCount(value: Int) {
        val max = _uiState.value.bank.questionIds.size.coerceAtLeast(1)
        val clamped = value.coerceIn(1, max)
        updateProfileState { state ->
            state.copy(settings = state.settings.copy(custom = clamped))
        }
    }

    fun setShuffleQuestions(enabled: Boolean) {
        updateProfileState { state ->
            state.copy(settings = state.settings.copy(shuffle = enabled))
        }
    }

    fun setShuffleChoices(enabled: Boolean) {
        updateProfileState { state ->
            state.copy(settings = state.settings.copy(shuffleChoices = enabled))
        }
    }

    fun continueSavedSession() {
        if (_uiState.value.persisted.session != null) {
            _uiState.update { it.copy(screen = AppScreen.QUIZ) }
        }
    }

    fun startFromSetup() {
        val current = _uiState.value
        val settings = current.persisted.settings
        val ids = current.availableQuestionIds()
        if (ids.isEmpty()) return
        val limit = when (settings.count) {
            "all" -> ids.size
            "custom" -> settings.custom.coerceIn(1, ids.size)
            else -> settings.count.toIntOrNull()?.coerceIn(1, ids.size) ?: ids.size
        }
        val ordered = if (settings.shuffle) ids.shuffled() else ids
        requestStartQuiz(ordered.take(limit), settings.mode, settings.shuffleChoices)
    }

    fun startQueue(kind: ReviewQueueKind) {
        val current = _uiState.value
        val ids = current.queue(kind)
        if (ids.isEmpty()) return
        requestStartQuiz(ids, QuizSettings.MODE_STUDY, current.persisted.settings.shuffleChoices)
    }

    fun retryMissedFromResult() {
        val current = _uiState.value
        val run = current.persisted.result ?: return
        val missedIds = run.entries
            .filter { !isAnswered(run.mode, it) || !isCorrect(it, current.bank) }
            .map { it.id }
        if (missedIds.isEmpty()) return
        requestStartQuiz(missedIds, QuizSettings.MODE_STUDY, current.persisted.settings.shuffleChoices)
    }

    fun retryAllFromResult() {
        val current = _uiState.value
        val run = current.persisted.result ?: return
        val ids = run.entries.map { it.id }
        val ordered = if (current.persisted.settings.shuffle) ids.shuffled() else ids
        requestStartQuiz(ordered, run.mode, current.persisted.settings.shuffleChoices)
    }

    private fun requestStartQuiz(ids: List<String>, mode: String, shuffleChoices: Boolean) {
        if (ids.isEmpty()) return
        if (_uiState.value.persisted.session != null) {
            _uiState.update {
                it.copy(confirmDialog = PendingConfirmDialog.ReplaceSession(ids, mode, shuffleChoices))
            }
        } else {
            beginQuiz(ids, mode, shuffleChoices)
        }
    }

    private fun beginQuiz(ids: List<String>, mode: String, shuffleChoices: Boolean) {
        val bank = _uiState.value.bank
        val entries = ids.mapNotNull { id ->
            val q = bank.questionMap[id] ?: return@mapNotNull null
            val baseOrder = q.choices.indices.toList()
            RunEntry(
                id = id,
                order = if (shuffleChoices) baseOrder.shuffled() else baseOrder,
                pick = null,
                checked = false
            )
        }
        if (entries.isEmpty()) return

        val run = QuizRun(mode = mode, index = 0, entries = entries, finished = null)
        var savedState: PersistedState? = null
        _uiState.update { state ->
            val updated = state.persisted.copy(session = run)
            savedState = updated
            state.copy(
                persisted = updated,
                screen = AppScreen.QUIZ,
                mapOpen = false,
                confirmDialog = null
            )
        }
        savedState?.let { persistProfileAsync(it) }
    }

    fun pickOption(optionIndex: Int) {
        val run = _uiState.value.persisted.session ?: return
        val item = run.entries.getOrNull(run.index) ?: return
        if (item.checked || optionIndex !in item.order) return

        val updatedEntries = run.entries.toMutableList()
        updatedEntries[run.index] = item.copy(pick = optionIndex)
        updateProfileState { it.copy(session = run.copy(entries = updatedEntries)) }
    }

    fun clearPick() {
        val run = _uiState.value.persisted.session ?: return
        if (run.mode != QuizSettings.MODE_EXAM) return
        val item = run.entries.getOrNull(run.index) ?: return
        if (item.pick == null) return

        val updatedEntries = run.entries.toMutableList()
        updatedEntries[run.index] = item.copy(pick = null)
        updateProfileState { it.copy(session = run.copy(entries = updatedEntries)) }
    }

    fun checkStudyAnswer() {
        val state = _uiState.value
        val run = state.persisted.session ?: return
        if (run.mode != QuizSettings.MODE_STUDY) return
        val item = run.entries.getOrNull(run.index) ?: return
        if (item.checked || item.pick == null) return

        val checkedItem = item.copy(checked = true)
        val updatedEntries = run.entries.toMutableList()
        updatedEntries[run.index] = checkedItem
        val now = System.currentTimeMillis()
        val updatedStats = recordAnswer(state.persisted.stats, checkedItem, state.bank, now)
        val changedStat = updatedStats[checkedItem.id]

        val updatedPersisted = state.persisted.copy(
            session = run.copy(entries = updatedEntries),
            stats = updatedStats
        )
        _uiState.update { it.copy(persisted = updatedPersisted) }
        viewModelScope.launch {
            progressRepo.save(updatedPersisted)
            val profileResult = firestoreRepo.saveUserProfile(currentUserId, currentUserDisplayName, updatedPersisted)
            if (profileResult.isFailure) {
                reportSyncFailure(profileResult.exceptionOrNull())
            }
            if (changedStat != null) {
                val statResult = firestoreRepo.saveQuestionStats(currentUserId, mapOf(checkedItem.id to changedStat))
                if (statResult.isFailure) {
                    reportSyncFailure(statResult.exceptionOrNull())
                }
            }
        }
    }

    fun goToQuestion(index: Int) {
        val run = _uiState.value.persisted.session ?: return
        if (index !in run.entries.indices) return
        updateProfileState { it.copy(session = run.copy(index = index)) }
    }

    fun goForward() {
        val run = _uiState.value.persisted.session ?: return
        if (run.index + 1 >= run.entries.size) {
            requestFinishQuiz()
        } else {
            goToQuestion(run.index + 1)
        }
    }

    fun goBack() {
        val run = _uiState.value.persisted.session ?: return
        if (run.index > 0) {
            goToQuestion(run.index - 1)
        }
    }

    fun toggleMapOpen() {
        _uiState.update { it.copy(mapOpen = !it.mapOpen) }
    }

    fun toggleBookmarkCurrent() {
        val run = _uiState.value.persisted.session ?: return
        val item = run.entries.getOrNull(run.index) ?: return
        toggleBookmark(item.id)
    }

    fun toggleBookmark(questionId: String) {
        updateProfileState { state ->
            val marks = if (questionId in state.marks) {
                state.marks - questionId
            } else {
                state.marks + questionId
            }
            state.copy(marks = marks)
        }
    }

    fun requestFinishQuiz() {
        val run = _uiState.value.persisted.session ?: return
        val answeredCount = run.entries.count { isAnswered(run.mode, it) }
        val unansweredCount = run.entries.size - answeredCount
        if (unansweredCount > 0) {
            _uiState.update {
                it.copy(confirmDialog = PendingConfirmDialog.FinishWithUnanswered(unansweredCount))
            }
        } else {
            completeQuiz()
        }
    }

    private fun completeQuiz() {
        val state = _uiState.value
        val run = state.persisted.session ?: return
        val now = System.currentTimeMillis()
        val answered = run.entries.filter { isAnswered(run.mode, it) }
        val right = answered.count { isCorrect(it, state.bank) }

        var stats = state.persisted.stats
        val changedStats = LinkedHashMap<String, QuestionStats>()
        if (run.mode == QuizSettings.MODE_EXAM) {
            for (item in answered) {
                stats = recordAnswer(stats, item, state.bank, now)
                stats[item.id]?.let { changedStats[item.id] = it }
            }
        }

        val newHistoryItem = HistoryItem(
            date = now,
            mode = run.mode,
            total = run.entries.size,
            answered = answered.size,
            right = right
        )
        val updatedHistory = (listOf(newHistoryItem) + state.persisted.history).take(60)
        val completedRun = run.copy(finished = now)

        val updatedPersisted = state.persisted.copy(
            stats = stats,
            history = updatedHistory,
            session = null,
            result = completedRun
        )

        _uiState.update { current ->
            current.copy(
                persisted = updatedPersisted,
                screen = AppScreen.RESULT,
                resultFilter = ResultFilter.MISSED,
                confirmDialog = null
            )
        }

        viewModelScope.launch {
            progressRepo.save(updatedPersisted)
            val profileRes = firestoreRepo.saveUserProfile(currentUserId, currentUserDisplayName, updatedPersisted)
            if (profileRes.isFailure) reportSyncFailure(profileRes.exceptionOrNull())
            if (changedStats.isNotEmpty()) {
                val statsRes = firestoreRepo.saveQuestionStats(currentUserId, changedStats)
                if (statsRes.isFailure) reportSyncFailure(statsRes.exceptionOrNull())
            }
            val historyRes = firestoreRepo.addHistoryAttempt(currentUserId, newHistoryItem)
            if (historyRes.isFailure) reportSyncFailure(historyRes.exceptionOrNull())
        }
    }

    fun setResultFilter(filter: ResultFilter) {
        _uiState.update { it.copy(resultFilter = filter) }
    }

    fun openLastResult() {
        if (_uiState.value.persisted.result != null) {
            _uiState.update {
                it.copy(screen = AppScreen.RESULT, resultFilter = ResultFilter.MISSED)
            }
        }
    }

    fun explanationKey(questionId: String, selectedIndex: Int?): String =
        "$questionId:${selectedIndex ?: "none"}"

    fun requestExplanation(question: Question, selectedIndex: Int?) {
        val key = explanationKey(question.id, selectedIndex)
        val existing = _uiState.value.explanations[key]
        if (existing is ExplanationUiState.Success) {
            _uiState.update { state ->
                state.copy(
                    explanations = state.explanations + (key to existing.copy(expanded = !existing.expanded))
                )
            }
            return
        }
        if (existing is ExplanationUiState.Loading) return

        _uiState.update { state ->
            state.copy(explanations = state.explanations + (key to ExplanationUiState.Loading))
        }

        viewModelScope.launch {
            try {
                val explanation = geminiService.explain(question, selectedIndex)
                _uiState.update { state ->
                    state.copy(
                        explanations = state.explanations + (key to ExplanationUiState.Success(explanation, expanded = true))
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini explanation timed out", e)
                _uiState.update { state ->
                    state.copy(
                        explanations = state.explanations + (key to ExplanationUiState.Error("Ответ задерживается. Попробуй позже."))
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini explanation failed", e)
                val msg = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Разбор пока недоступен. Попробуй ещё раз."
                _uiState.update { state ->
                    state.copy(
                        explanations = state.explanations + (key to ExplanationUiState.Error(msg))
                    )
                }
            }
        }
    }

    fun exportProgressJson(): String = progressRepo.exportJson(_uiState.value.persisted)

    fun stageImportJson(rawText: String, invalidMessage: String) {
        val imported = progressRepo.parseAndValidateImport(rawText, _uiState.value.bank)
        if (imported == null) {
            showNotice(invalidMessage)
            return
        }
        _uiState.update {
            it.copy(confirmDialog = PendingConfirmDialog.ImportProgress(imported))
        }
    }

    fun confirmPendingDialog(importSuccessMessage: String) {
        val dialog = _uiState.value.confirmDialog ?: return
        when (dialog) {
            is PendingConfirmDialog.ReplaceSession ->
                beginQuiz(dialog.ids, dialog.mode, dialog.shuffleChoices)
            is PendingConfirmDialog.FinishWithUnanswered ->
                completeQuiz()
            is PendingConfirmDialog.ImportProgress -> {
                _uiState.update { state ->
                    state.copy(
                        persisted = dialog.imported,
                        mapOpen = false,
                        screen = AppScreen.PROGRESS,
                        confirmDialog = null,
                        noticeMessage = importSuccessMessage
                    )
                }
                viewModelScope.launch {
                    progressRepo.save(dialog.imported)
                    val res = firestoreRepo.syncImportedProgress(
                        currentUserId,
                        currentUserDisplayName,
                        dialog.imported
                    )
                    if (res.isFailure) reportSyncFailure(res.exceptionOrNull())
                }
            }
        }
    }

    fun dismissConfirmDialog() {
        _uiState.update { it.copy(confirmDialog = null) }
    }

    fun showNotice(message: String) {
        _uiState.update { it.copy(noticeMessage = message) }
    }

    fun clearNotice() {
        _uiState.update { it.copy(noticeMessage = null) }
    }

    fun dismissSyncError() {
        _uiState.update { it.copy(syncError = null) }
    }

    fun isAnswered(mode: String, item: RunEntry): Boolean =
        if (mode == QuizSettings.MODE_EXAM) item.pick != null else item.checked

    fun isCorrect(item: RunEntry, bank: QuestionBank = _uiState.value.bank): Boolean {
        val question = bank.questionMap[item.id] ?: return false
        val pickedIndex = item.pick ?: return false
        return question.choices.getOrNull(pickedIndex) == question.correct
    }

    private fun recordAnswer(
        currentStats: Map<String, QuestionStats>,
        item: RunEntry,
        bank: QuestionBank,
        now: Long
    ): Map<String, QuestionStats> {
        val prev = currentStats[item.id] ?: QuestionStats(
            attempts = 0,
            hits = 0,
            lastCorrect = false,
            step = 0,
            due = null
        )
        val correct = isCorrect(item, bank)
        val intervals = ProgressRepository.SPACED_INTERVALS_DAYS
        val updated = if (correct) {
            val shouldAdvance = prev.due != null && prev.due <= now
            val nextDue = if (shouldAdvance) {
                now + intervals[minOf(prev.step, intervals.lastIndex)] * ProgressRepository.DAY_MS
            } else {
                prev.due
            }
            val nextStep = if (shouldAdvance) minOf(prev.step + 1, intervals.size) else prev.step
            prev.copy(
                attempts = prev.attempts + 1,
                hits = prev.hits + 1,
                lastCorrect = true,
                step = nextStep,
                due = nextDue
            )
        } else {
            prev.copy(
                attempts = prev.attempts + 1,
                lastCorrect = false,
                step = 0,
                due = now
            )
        }
        return currentStats + (item.id to updated)
    }

    private fun updateProfileState(transform: (PersistedState) -> PersistedState) {
        var latest: PersistedState? = null
        _uiState.update { state ->
            val updated = transform(state.persisted)
            latest = updated
            state.copy(persisted = updated)
        }
        latest?.let { persistProfileAsync(it) }
    }

    private fun persistProfileAsync(state: PersistedState) {
        viewModelScope.launch {
            progressRepo.save(state)
            val res = firestoreRepo.saveUserProfile(currentUserId, currentUserDisplayName, state)
            if (res.isFailure) {
                reportSyncFailure(res.exceptionOrNull())
            }
        }
    }

    private fun reportSyncFailure(error: Throwable?) {
        val msg = error?.localizedMessage?.takeIf { it.isNotBlank() }
            ?: "Не удалось сохранить изменения в облако."
        _uiState.update { it.copy(syncError = msg) }
    }

    override fun onCleared() {
        super.onCleared()
        remoteSyncJob?.cancel()
    }
}
