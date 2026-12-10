package com.example.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class ProgressRepository(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    private val storageFile: File
        get() = File(context.filesDir, "tgp_progress_v2.json")

    fun defaultState(bank: QuestionBank): PersistedState = PersistedState(
        version = 2,
        theme = AppThemeMode.SYSTEM.key,
        settings = QuizSettings(
            topics = bank.topics.indices.toList(),
            count = "10",
            custom = 10,
            mode = QuizSettings.MODE_STUDY,
            shuffle = true,
            shuffleChoices = true
        )
    )

    suspend fun load(bank: QuestionBank): PersistedState = withContext(Dispatchers.IO) {
        val file = storageFile
        if (!file.exists()) return@withContext defaultState(bank)
        runCatching {
            val raw = json.decodeFromString<PersistedState>(file.readText(Charsets.UTF_8))
            normalize(raw, bank)
        }.getOrElse { defaultState(bank) }
    }

    suspend fun save(state: PersistedState) = withContext(Dispatchers.IO) {
        runCatching {
            val temp = File(context.filesDir, "tgp_progress_v2.tmp")
            temp.writeText(json.encodeToString(state), Charsets.UTF_8)
            if (!temp.renameTo(storageFile)) {
                storageFile.writeText(temp.readText(Charsets.UTF_8), Charsets.UTF_8)
                temp.delete()
            }
        }
    }

    fun exportJson(state: PersistedState): String = json.encodeToString(state)

    fun parseAndValidateImport(rawText: String, bank: QuestionBank): PersistedState? {
        if (rawText.toByteArray(Charsets.UTF_8).size > 2_000_000) return null
        val parsed = runCatching { json.decodeFromString<PersistedState>(rawText) }.getOrNull() ?: return null
        if (parsed.version != 2) return null
        val normalized = normalize(parsed, bank)
        if (parsed.session != null && normalized.session == null) return null
        if (parsed.result != null && normalized.result == null) return null
        return normalized
    }

    fun normalize(raw: PersistedState, bank: QuestionBank): PersistedState {
        val clean = defaultState(bank)
        if (raw.version != clean.version) return clean

        val theme = AppThemeMode.fromKey(raw.theme).key
        val validTopics = raw.settings.topics
            .filter { it in bank.topics.indices }
            .distinct()
        val count = if (raw.settings.count in QuizSettings.COUNT_OPTIONS) raw.settings.count else clean.settings.count
        val custom = if (raw.settings.custom in 1..bank.questionIds.size) raw.settings.custom else clean.settings.custom
        val mode = if (raw.settings.mode == QuizSettings.MODE_STUDY || raw.settings.mode == QuizSettings.MODE_EXAM) {
            raw.settings.mode
        } else {
            clean.settings.mode
        }

        val marks = raw.marks.filter { it in bank.questionMap }.distinct()
        val stats = LinkedHashMap<String, QuestionStats>()
        for (id in bank.questionIds) {
            val row = raw.stats[id] ?: continue
            if (row.attempts < 1 || row.hits !in 0..row.attempts) continue
            stats[id] = QuestionStats(
                attempts = row.attempts,
                hits = row.hits,
                lastCorrect = row.lastCorrect,
                step = row.step.coerceIn(0, SPACED_INTERVALS_DAYS.size),
                due = row.due?.takeIf { it > 0L }
            )
        }

        val history = raw.history
            .filter { row ->
                (row.mode == QuizSettings.MODE_STUDY || row.mode == QuizSettings.MODE_EXAM) &&
                    row.date > 0L &&
                    row.total in 1..bank.questionIds.size &&
                    row.answered in 0..row.total &&
                    row.right in 0..row.answered
            }
            .take(60)

        return PersistedState(
            version = 2,
            theme = theme,
            settings = QuizSettings(
                topics = validTopics,
                count = count,
                custom = custom,
                mode = mode,
                shuffle = raw.settings.shuffle,
                shuffleChoices = raw.settings.shuffleChoices
            ),
            marks = marks,
            stats = stats,
            history = history,
            session = normalizeRun(raw.session, completed = false, bank = bank),
            result = normalizeRun(raw.result, completed = true, bank = bank)
        )
    }

    private fun normalizeRun(run: QuizRun?, completed: Boolean, bank: QuestionBank): QuizRun? {
        if (run == null) return null
        if (run.mode != QuizSettings.MODE_STUDY && run.mode != QuizSettings.MODE_EXAM) return null
        if (run.entries.isEmpty() || run.entries.size > bank.questionIds.size) return null

        val seen = HashSet<String>()
        for (item in run.entries) {
            val question = bank.questionMap[item.id] ?: return null
            if (!seen.add(item.id)) return null
            val len = question.choices.size
            if (item.order.size != len || item.order.toSet().size != len || item.order.any { it !in 0 until len }) {
                return null
            }
            if (item.pick != null && item.pick !in 0 until len) return null
            if (item.checked && item.pick == null) return null
        }

        if (run.index !in run.entries.indices) return null
        if (completed && (run.finished == null || run.finished <= 0L)) return null

        return QuizRun(
            mode = run.mode,
            index = run.index,
            entries = run.entries,
            finished = if (completed) run.finished else null
        )
    }

    companion object {
        val SPACED_INTERVALS_DAYS = intArrayOf(1, 3, 7, 14, 30)
        const val DAY_MS = 86_400_000L
    }
}
