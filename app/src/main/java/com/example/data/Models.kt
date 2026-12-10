package com.example.data

import kotlinx.serialization.Serializable

@Serializable
data class TopicDto(
    val title: String,
    val questions: List<QuestionDto>
)

@Serializable
data class QuestionDto(
    val q: String,
    val choices: List<String>,
    val correct: String,
    val topic: String = ""
)

data class Question(
    val id: String,
    val topicIndex: Int,
    val topic: String,
    val text: String,
    val choices: List<String>,
    val correct: String
)

data class Topic(
    val index: Int,
    val title: String,
    val questionIds: List<String>
)

enum class AppThemeMode(val key: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark"),
    GLASS("glass");

    companion object {
        fun fromKey(key: String?): AppThemeMode =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

@Serializable
data class QuizSettings(
    val topics: List<Int> = emptyList(),
    val count: String = "10",
    val custom: Int = 10,
    val mode: String = MODE_STUDY,
    val shuffle: Boolean = true,
    val shuffleChoices: Boolean = true
) {
    companion object {
        const val MODE_STUDY = "study"
        const val MODE_EXAM = "exam"
        val COUNT_OPTIONS = listOf("5", "10", "15", "20", "25", "30", "40", "50", "all", "custom")
    }
}

@Serializable
data class RunEntry(
    val id: String,
    val order: List<Int>,
    val pick: Int? = null,
    val checked: Boolean = false
)

@Serializable
data class QuizRun(
    val mode: String,
    val index: Int,
    val entries: List<RunEntry>,
    val finished: Long? = null
)

@Serializable
data class QuestionStats(
    val attempts: Int,
    val hits: Int,
    val lastCorrect: Boolean,
    val step: Int = 0,
    val due: Long? = null
)

@Serializable
data class HistoryItem(
    val date: Long,
    val mode: String,
    val total: Int,
    val answered: Int,
    val right: Int
)

@Serializable
data class PersistedState(
    val version: Int = 2,
    val theme: String = AppThemeMode.SYSTEM.key,
    val settings: QuizSettings = QuizSettings(),
    val marks: List<String> = emptyList(),
    val stats: Map<String, QuestionStats> = emptyMap(),
    val history: List<HistoryItem> = emptyList(),
    val session: QuizRun? = null,
    val result: QuizRun? = null
)

@Serializable
data class MaterialBookDto(
    val title: String,
    val kind: String = "secondary",
    val pages: List<MaterialPageDto>
)

@Serializable
data class MaterialPageDto(
    val label: String,
    val text: String
)

data class MaterialExcerpt(
    val id: String,
    val title: String,
    val label: String,
    val text: String,
    val kind: String
)

data class AiExplanation(
    val explanation: String,
    val example: String,
    val explanationSources: List<MaterialExcerpt>,
    val exampleSource: MaterialExcerpt?
)

sealed interface ExplanationUiState {
    data object Idle : ExplanationUiState
    data object Loading : ExplanationUiState
    data class Success(val data: AiExplanation, val expanded: Boolean = true) : ExplanationUiState
    data class Error(val message: String) : ExplanationUiState
}

enum class ResultFilter { MISSED, ALL }

enum class ReviewQueueKind { DUE, MISTAKES, SAVED }
