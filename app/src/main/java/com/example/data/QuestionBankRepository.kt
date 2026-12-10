package com.example.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

data class QuestionBank(
    val topics: List<Topic>,
    val questionMap: Map<String, Question>,
    val questionIds: List<String>
)

class QuestionBankRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun loadBank(): QuestionBank = withContext(Dispatchers.IO) {
        val raw = context.assets.open("bank.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val topicDtos = json.decodeFromString<List<TopicDto>>(raw)

        val topics = mutableListOf<Topic>()
        val questionMap = LinkedHashMap<String, Question>()

        topicDtos.forEachIndexed { topicIndex, topicDto ->
            val ids = mutableListOf<String>()
            topicDto.questions.forEachIndexed { questionIndex, qDto ->
                val id = "$topicIndex-$questionIndex"
                ids.add(id)
                questionMap[id] = Question(
                    id = id,
                    topicIndex = topicIndex,
                    topic = topicDto.title,
                    text = qDto.q,
                    choices = qDto.choices,
                    correct = qDto.correct
                )
            }
            topics.add(Topic(index = topicIndex, title = topicDto.title, questionIds = ids))
        }

        QuestionBank(
            topics = topics,
            questionMap = questionMap,
            questionIds = questionMap.keys.toList()
        )
    }
}
