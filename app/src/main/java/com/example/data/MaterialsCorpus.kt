package com.example.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlin.math.ln

class MaterialsCorpus(private val context: Context) {
    private data class IndexedExcerpt(
        val title: String,
        val label: String,
        val text: String,
        val kind: String,
        val words: Set<String>
    )

    private val json = Json { ignoreUnknownKeys = true }
    private val loadMutex = Mutex()

    @Volatile
    private var excerpts: List<IndexedExcerpt>? = null
    private var frequency: Map<String, Int> = emptyMap()

    suspend fun find(question: Question): List<MaterialExcerpt> = withContext(Dispatchers.Default) {
        ensureLoaded()
        val corpus = excerpts ?: return@withContext emptyList()
        if (corpus.isEmpty()) return@withContext emptyList()

        val focus = extractTerms("${question.text} ${question.correct}")
        val contextTerms = extractTerms(question.topic)
        val totalExcerpts = corpus.size

        val candidates = ArrayList<Pair<Double, IndexedExcerpt>>()
        for (excerpt in corpus) {
            var relevance = 0.0
            var matchedFocus = false
            for (word in focus) {
                if (word in excerpt.words) {
                    matchedFocus = true
                    val df = frequency[word] ?: 0
                    relevance += 1.0 + ln((totalExcerpts + 1).toDouble() / (df + 1).toDouble())
                }
            }
            if (!matchedFocus) continue
            var contextHits = 0
            for (word in contextTerms) {
                if (word in excerpt.words) contextHits++
            }
            relevance += 0.35 * contextHits
            candidates.add(relevance to excerpt)
        }

        candidates.sortByDescending { it.first }
        val primary = candidates.asSequence().map { it.second }.filter { it.kind == "primary" }.take(4).toList()
        val secondary = candidates.asSequence().map { it.second }.filter { it.kind == "secondary" }.take(4).toList()

        val selected = if (secondary.isEmpty()) {
            primary.take(4)
        } else {
            val primaryPicked = primary.take(3)
            val secondaryNeeded = maxOf(1, 4 - primaryPicked.size)
            primaryPicked + secondary.take(secondaryNeeded)
        }

        selected.mapIndexed { idx, item ->
            MaterialExcerpt(
                id = "S${idx + 1}",
                title = item.title,
                label = item.label,
                text = item.text,
                kind = item.kind
            )
        }
    }

    private suspend fun ensureLoaded() {
        if (excerpts != null) return
        loadMutex.withLock {
            if (excerpts != null) return
            withContext(Dispatchers.IO) {
                val files = context.assets.list("materials")?.sorted().orEmpty()
                val loaded = ArrayList<IndexedExcerpt>()
                val freq = HashMap<String, Int>()

                for (fileName in files) {
                    if (!fileName.endsWith(".json", ignoreCase = true)) continue
                    val raw = context.assets.open("materials/$fileName")
                        .bufferedReader(Charsets.UTF_8)
                        .use { it.readText() }
                        .removePrefix("\uFEFF")
                    val book = json.decodeFromString<MaterialBookDto>(raw)
                    val kind = if (book.kind == "primary") "primary" else "secondary"

                    for (page in book.pages) {
                        val words = page.text.trim().split(WHITESPACE_REGEX).filter { it.isNotEmpty() }
                        if (words.isEmpty()) continue
                        var start = 0
                        while (start < words.size) {
                            val end = minOf(start + 108, words.size)
                            val sample = words.subList(start, end).joinToString(" ")
                            val sampleTerms = extractTerms(sample)
                            loaded.add(
                                IndexedExcerpt(
                                    title = book.title,
                                    label = page.label,
                                    text = sample,
                                    kind = kind,
                                    words = sampleTerms
                                )
                            )
                            for (term in sampleTerms) {
                                freq[term] = (freq[term] ?: 0) + 1
                            }
                            if (end >= words.size) break
                            start += 84
                        }
                    }
                }
                frequency = freq
                excerpts = loaded
            }
        }
    }

    private fun extractTerms(text: String): Set<String> {
        val normalized = text.lowercase().replace('ё', 'е')
        val out = HashSet<String>()
        for (match in WORD_REGEX.findAll(normalized)) {
            val word = match.value
            if (word !in STOP_WORDS) {
                out.add(if (word.length > 6) word.substring(0, 6) else word)
            }
        }
        return out
    }

    companion object {
        private val WHITESPACE_REGEX = Regex("\\s+")
        private val WORD_REGEX = Regex("[а-яa-z0-9]{4,}")
        private val STOP_WORDS = setOf(
            "какие", "какой", "является", "определите", "относится", "говорится",
            "основные", "относятся", "следующих", "следующий", "существуют",
            "включает", "определение", "соответствии", "признаков"
        )
    }
}
