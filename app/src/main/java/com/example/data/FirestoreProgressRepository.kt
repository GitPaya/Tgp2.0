package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

data class RemoteUserProfile(
    val theme: String,
    val settings: QuizSettings,
    val marks: List<String>,
    val session: QuizRun?,
    val result: QuizRun?
)

class FirestoreProgressRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user access." }
        return uid
    }

    fun observeUserProfile(userId: String): Flow<RemoteUserProfile?> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot -> parseProfile(snapshot) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeQuestionStats(userId: String): Flow<Map<String, QuestionStats>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/questionStats"
        emitAll(
            db.collection("users").document(uid).collection("questionStats")
                .snapshots()
                .map { querySnapshot ->
                    val result = LinkedHashMap<String, QuestionStats>()
                    for (doc in querySnapshot.documents) {
                        val parsed = parseQuestionStat(doc) ?: continue
                        result[doc.id] = parsed
                    }
                    result
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeHistory(userId: String): Flow<List<HistoryItem>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/history"
        emitAll(
            db.collection("users").document(uid).collection("history")
                .orderBy("dateMillis", Query.Direction.DESCENDING)
                .limit(60)
                .snapshots()
                .map { querySnapshot ->
                    querySnapshot.documents.mapNotNull { parseHistoryItem(it) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveUserProfile(
        userId: String,
        displayName: String?,
        state: PersistedState
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid)
            val cleanName = displayName?.trim()?.take(100)?.takeIf { it.isNotEmpty() }
            val settingsMap = encodeSettings(state.settings)
            val marksList = state.marks.distinct().filter { it.isNotBlank() && it.length <= 64 }.take(500)
            val sessionMap = state.session?.takeIf { it.entries.isNotEmpty() }?.let { encodeQuizRun(it) }
            val resultMap = state.result?.takeIf { it.entries.isNotEmpty() }?.let { encodeQuizRun(it) }

            db.runTransaction { tx ->
                val existing = tx.get(docRef)
                if (existing.exists()) {
                    val updateMap = LinkedHashMap<String, Any?>()
                    if (cleanName != null) {
                        updateMap["displayName"] = cleanName
                    }
                    updateMap["theme"] = AppThemeMode.fromKey(state.theme).key
                    updateMap["settings"] = settingsMap
                    updateMap["marks"] = marksList
                    updateMap["session"] = sessionMap
                    updateMap["result"] = resultMap
                    updateMap["updatedAt"] = FieldValue.serverTimestamp()
                    tx.update(docRef, updateMap)
                } else {
                    val createMap = LinkedHashMap<String, Any>()
                    createMap["userId"] = uid
                    if (cleanName != null) {
                        createMap["displayName"] = cleanName
                    }
                    createMap["theme"] = AppThemeMode.fromKey(state.theme).key
                    createMap["settings"] = settingsMap
                    createMap["marks"] = marksList
                    if (sessionMap != null) {
                        createMap["session"] = sessionMap
                    }
                    if (resultMap != null) {
                        createMap["result"] = resultMap
                    }
                    createMap["createdAt"] = FieldValue.serverTimestamp()
                    createMap["updatedAt"] = FieldValue.serverTimestamp()
                    tx.set(docRef, createMap)
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveQuestionStats(
        userId: String,
        statsToSave: Map<String, QuestionStats>
    ): Result<Unit> {
        val basePath = "users/$userId/questionStats"
        return try {
            val uid = requireUserId(userId)
            if (statsToSave.isEmpty()) return Result.success(Unit)
            val collectionRef = db.collection("users").document(uid).collection("questionStats")

            for ((questionId, stats) in statsToSave) {
                if (questionId.isBlank() || questionId.length > 64) continue
                val docRef = collectionRef.document(questionId)
                val safeAttempts = stats.attempts.coerceIn(1, 100_000)
                val safeHits = stats.hits.coerceIn(0, safeAttempts)
                val safeStep = stats.step.coerceIn(0, 5)
                val safeDue = stats.due?.takeIf { it >= 1L }

                db.runTransaction { tx ->
                    val existing = tx.get(docRef)
                    if (existing.exists()) {
                        val updateMap = LinkedHashMap<String, Any?>()
                        updateMap["attempts"] = safeAttempts
                        updateMap["hits"] = safeHits
                        updateMap["lastCorrect"] = stats.lastCorrect
                        updateMap["step"] = safeStep
                        updateMap["dueMillis"] = safeDue
                        updateMap["updatedAt"] = FieldValue.serverTimestamp()
                        tx.update(docRef, updateMap)
                    } else {
                        val createMap = LinkedHashMap<String, Any>()
                        createMap["userId"] = uid
                        createMap["questionId"] = questionId
                        createMap["attempts"] = safeAttempts
                        createMap["hits"] = safeHits
                        createMap["lastCorrect"] = stats.lastCorrect
                        createMap["step"] = safeStep
                        if (safeDue != null) {
                            createMap["dueMillis"] = safeDue
                        }
                        createMap["createdAt"] = FieldValue.serverTimestamp()
                        createMap["updatedAt"] = FieldValue.serverTimestamp()
                        tx.set(docRef, createMap)
                    }
                }.await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, basePath)
            Result.failure(e)
        }
    }

    suspend fun addHistoryAttempt(userId: String, item: HistoryItem): Result<Unit> {
        val path = "users/$userId/history"
        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid).collection("history").document()
            val safeTotal = item.total.coerceIn(1, 1000)
            val safeAnswered = item.answered.coerceIn(0, safeTotal)
            val safeRight = item.right.coerceIn(0, safeAnswered)
            val payload = mapOf(
                "userId" to uid,
                "mode" to if (item.mode == QuizSettings.MODE_EXAM) QuizSettings.MODE_EXAM else QuizSettings.MODE_STUDY,
                "dateMillis" to item.date.coerceAtLeast(1L),
                "total" to safeTotal,
                "answered" to safeAnswered,
                "right" to safeRight,
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun syncImportedProgress(
        userId: String,
        displayName: String?,
        imported: PersistedState
    ): Result<Unit> {
        val rootPath = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            saveUserProfile(uid, displayName, imported).getOrThrow()

            val userRef = db.collection("users").document(uid)
            val statsRef = userRef.collection("questionStats")
            val existingStats = statsRef.get().await()
            val toDeleteStats = existingStats.documents.filter { it.id !in imported.stats }
            for (chunk in toDeleteStats.chunked(400)) {
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            saveQuestionStats(uid, imported.stats).getOrThrow()

            val historyRef = userRef.collection("history")
            val existingHistory = historyRef.get().await()
            for (chunk in existingHistory.documents.chunked(400)) {
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            for (item in imported.history.take(60)) {
                addHistoryAttempt(uid, item).getOrThrow()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, rootPath)
            Result.failure(e)
        }
    }

    private fun parseProfile(snapshot: DocumentSnapshot): RemoteUserProfile? {
        if (!snapshot.exists()) return null
        val data = snapshot.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
        val theme = AppThemeMode.fromKey(data["theme"] as? String).key

        @Suppress("UNCHECKED_CAST")
        val settingsMap = data["settings"] as? Map<String, Any?> ?: emptyMap()
        val topicsList = (settingsMap["topics"] as? List<*>)
            ?.mapNotNull { (it as? Number)?.toInt() }
            ?: emptyList()
        val count = (settingsMap["count"] as? String)
            ?.takeIf { it in QuizSettings.COUNT_OPTIONS }
            ?: "10"
        val custom = (settingsMap["custom"] as? Number)?.toInt()?.coerceIn(1, 1000) ?: 10
        val mode = when (settingsMap["mode"] as? String) {
            QuizSettings.MODE_EXAM -> QuizSettings.MODE_EXAM
            else -> QuizSettings.MODE_STUDY
        }
        val shuffle = settingsMap["shuffle"] as? Boolean ?: true
        val shuffleChoices = settingsMap["shuffleChoices"] as? Boolean ?: true

        val marks = (data["marks"] as? List<*>)
            ?.mapNotNull { it as? String }
            ?: emptyList()

        @Suppress("UNCHECKED_CAST")
        val session = (data["session"] as? Map<String, Any?>)?.let { decodeQuizRun(it) }
        @Suppress("UNCHECKED_CAST")
        val result = (data["result"] as? Map<String, Any?>)?.let { decodeQuizRun(it) }

        return RemoteUserProfile(
            theme = theme,
            settings = QuizSettings(
                topics = topicsList,
                count = count,
                custom = custom,
                mode = mode,
                shuffle = shuffle,
                shuffleChoices = shuffleChoices
            ),
            marks = marks,
            session = session,
            result = result
        )
    }

    private fun parseQuestionStat(doc: DocumentSnapshot): QuestionStats? {
        val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
        val attempts = (data["attempts"] as? Number)?.toInt() ?: return null
        if (attempts < 1) return null
        val hits = (data["hits"] as? Number)?.toInt()?.coerceIn(0, attempts) ?: 0
        val lastCorrect = data["lastCorrect"] as? Boolean ?: false
        val step = (data["step"] as? Number)?.toInt()?.coerceIn(0, 5) ?: 0
        val due = (data["dueMillis"] as? Number)?.toLong()?.takeIf { it >= 1L }
        return QuestionStats(
            attempts = attempts,
            hits = hits,
            lastCorrect = lastCorrect,
            step = step,
            due = due
        )
    }

    private fun parseHistoryItem(doc: DocumentSnapshot): HistoryItem? {
        val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
        val mode = when (data["mode"] as? String) {
            QuizSettings.MODE_EXAM -> QuizSettings.MODE_EXAM
            QuizSettings.MODE_STUDY -> QuizSettings.MODE_STUDY
            else -> return null
        }
        val date = (data["dateMillis"] as? Number)?.toLong() ?: return null
        val total = (data["total"] as? Number)?.toInt() ?: return null
        if (total < 1) return null
        val answered = (data["answered"] as? Number)?.toInt()?.coerceIn(0, total) ?: 0
        val right = (data["right"] as? Number)?.toInt()?.coerceIn(0, answered) ?: 0
        return HistoryItem(
            date = date,
            mode = mode,
            total = total,
            answered = answered,
            right = right
        )
    }

    private fun encodeSettings(settings: QuizSettings): Map<String, Any> = mapOf(
        "topics" to settings.topics.distinct().take(50),
        "count" to if (settings.count in QuizSettings.COUNT_OPTIONS) settings.count else "10",
        "custom" to settings.custom.coerceIn(1, 1000),
        "mode" to if (settings.mode == QuizSettings.MODE_EXAM) QuizSettings.MODE_EXAM else QuizSettings.MODE_STUDY,
        "shuffle" to settings.shuffle,
        "shuffleChoices" to settings.shuffleChoices
    )

    private fun encodeQuizRun(run: QuizRun): Map<String, Any> {
        val encodedEntries = run.entries.take(500).map { entry ->
            val map = LinkedHashMap<String, Any>()
            map["id"] = entry.id
            map["order"] = entry.order
            if (entry.pick != null) {
                map["pick"] = entry.pick
            }
            map["checked"] = entry.checked
            map
        }
        val map = LinkedHashMap<String, Any>()
        map["mode"] = if (run.mode == QuizSettings.MODE_EXAM) QuizSettings.MODE_EXAM else QuizSettings.MODE_STUDY
        map["index"] = run.index.coerceIn(0, (encodedEntries.size - 1).coerceAtLeast(0))
        map["entries"] = encodedEntries
        if (run.finished != null && run.finished >= 1L) {
            map["finished"] = run.finished
        }
        return map
    }

    private fun decodeQuizRun(map: Map<String, Any?>): QuizRun? {
        val mode = when (map["mode"] as? String) {
            QuizSettings.MODE_EXAM -> QuizSettings.MODE_EXAM
            QuizSettings.MODE_STUDY -> QuizSettings.MODE_STUDY
            else -> return null
        }
        val rawEntries = map["entries"] as? List<*> ?: return null
        val entries = rawEntries.mapNotNull { item ->
            @Suppress("UNCHECKED_CAST")
            val entryMap = item as? Map<String, Any?> ?: return@mapNotNull null
            val id = entryMap["id"] as? String ?: return@mapNotNull null
            val order = (entryMap["order"] as? List<*>)?.mapNotNull { (it as? Number)?.toInt() }
                ?: return@mapNotNull null
            val pick = (entryMap["pick"] as? Number)?.toInt()
            val checked = entryMap["checked"] as? Boolean ?: false
            RunEntry(id = id, order = order, pick = pick, checked = checked)
        }
        if (entries.isEmpty()) return null
        val index = (map["index"] as? Number)?.toInt()?.coerceIn(0, entries.lastIndex) ?: 0
        val finished = (map["finished"] as? Number)?.toLong()?.takeIf { it >= 1L }
        return QuizRun(mode = mode, index = index, entries = entries, finished = finished)
    }
}
