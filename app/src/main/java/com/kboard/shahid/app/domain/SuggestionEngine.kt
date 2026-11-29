package com.kboard.shahid.app.domain

import com.kboard.shahid.app.data.repository.DictionaryRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.min

data class Suggestion(
    val text: String,
    val isAutocorrect: Boolean = false,
    val isShortcut: Boolean = false,
    val shortcutTrigger: String? = null
)

class SuggestionEngine(
    private val dictionaryRepository: DictionaryRepository,
    private val scope: CoroutineScope
) {
    private class TrieNode {
        val children = HashMap<Char, TrieNode>(4)
        var word: String? = null
        var frequency: Int = 0
    }

    private val root = TrieNode()
    private val wordFrequencies = ConcurrentHashMap<String, Int>(24_000)
    private val bigrams = ConcurrentHashMap<String, MutableMap<String, Int>>()
    private val shortcuts = ConcurrentHashMap<String, String>()
    private val wordsByLength = ConcurrentHashMap<Int, MutableList<String>>()

    private val _suggestions = MutableStateFlow<List<Suggestion>>(emptyList())
    val suggestions: StateFlow<List<Suggestion>> = _suggestions.asStateFlow()

    @Volatile
    private var loaded = false
    private var queryJob: Job? = null

    fun preloadAsync() {
        if (loaded) return
        scope.launch(Dispatchers.IO) {
            reloadFromDb()
        }
    }

    suspend fun reloadFromDb() = withContext(Dispatchers.IO) {
        val words = dictionaryRepository.getAllDictionaryWords()
        val personal = dictionaryRepository.getAllPersonalWords()
        val allBigrams = dictionaryRepository.getAllBigrams()
        val allShortcuts = dictionaryRepository.getAllShortcuts()

        wordFrequencies.clear()
        wordsByLength.clear()
        bigrams.clear()
        shortcuts.clear()
        root.children.clear()

        for (w in words) {
            insertWordInMemory(w.word.lowercase(), w.frequency)
        }
        for (p in personal) {
            insertWordInMemory(p.word.lowercase(), 55_000)
        }
        for (b in allBigrams) {
            val map = bigrams.getOrPut(b.prevWord.lowercase()) { ConcurrentHashMap() }
            map[b.nextWord.lowercase()] = b.count
        }
        for (s in allShortcuts) {
            shortcuts[s.trigger.lowercase()] = s.expansion
        }
        loaded = true
    }

    private fun insertWordInMemory(word: String, freq: Int) {
        if (word.isEmpty()) return
        wordFrequencies[word] = maxOf(wordFrequencies[word] ?: 0, freq)
        var node = root
        for (ch in word) {
            node = node.children.getOrPut(ch) { TrieNode() }
        }
        node.word = word
        node.frequency = maxOf(node.frequency, freq)
        wordsByLength.getOrPut(word.length) { ArrayList() }.add(word)
    }

    fun updateQuery(currentWord: String, previousWord: String?, enabled: Boolean) {
        queryJob?.cancel()
        if (!enabled) {
            _suggestions.value = emptyList()
            return
        }
        queryJob = scope.launch(Dispatchers.Default) {
            val result = computeSuggestions(currentWord, previousWord)
            _suggestions.value = result
        }
    }

    fun clear() {
        queryJob?.cancel()
        _suggestions.value = emptyList()
    }

    fun getAutocorrectCandidate(currentWord: String): String? {
        val clean = currentWord.trim()
        if (clean.length < 2) return null
        val lower = clean.lowercase()
        // Check shortcut exact match first? Shortcuts are tapped explicitly, not forced on space.
        if (wordFrequencies.containsKey(lower)) return null
        val center = _suggestions.value.firstOrNull { it.isAutocorrect }
        return center?.text?.let { matchCasing(clean, it) }
    }

    fun recordCommittedWord(word: String, previousWord: String?, canLearn: Boolean) {
        if (!canLearn) return
        val clean = word.trim().lowercase()
        if (clean.length < 2) return
        scope.launch(Dispatchers.IO) {
            dictionaryRepository.learnWord(clean, previousWord)
            insertWordInMemory(clean, (wordFrequencies[clean] ?: 1000) + 25)
            val prev = previousWord?.trim()?.lowercase()
            if (!prev.isNullOrEmpty()) {
                val map = bigrams.getOrPut(prev) { ConcurrentHashMap() }
                map[clean] = (map[clean] ?: 0) + 1
            }
        }
    }

    fun removeSuggestion(word: String) {
        val lower = word.trim().lowercase()
        wordFrequencies.remove(lower)
        _suggestions.value = _suggestions.value.filterNot { it.text.equals(word, ignoreCase = true) }
        scope.launch(Dispatchers.IO) {
            dictionaryRepository.removeWordFromSuggestions(lower)
        }
    }

    private fun computeSuggestions(rawCurrent: String, rawPrev: String?): List<Suggestion> {
        val current = rawCurrent.trim()
        val lower = current.lowercase()

        // Next-word prediction after space
        if (lower.isEmpty()) {
            val prev = rawPrev?.trim()?.lowercase()
            if (!prev.isNullOrEmpty()) {
                val nextMap = bigrams[prev]
                if (!nextMap.isNullOrEmpty()) {
                    return nextMap.entries.sortedByDescending { it.value }.take(3)
                        .map { Suggestion(text = it.key) }
                }
            }
            return listOf("the", "I", "you").map { Suggestion(text = it) }
        }

        val results = mutableListOf<Suggestion>()

        // 1. Exact text shortcut match
        val shortcutExpansion = shortcuts[lower]
        if (shortcutExpansion != null) {
            results.add(Suggestion(text = shortcutExpansion, isShortcut = true, shortcutTrigger = lower))
        }

        // 2. Prefix matches from Trie
        val prefixMatches = collectPrefixMatches(lower, limit = 12)
            .sortedByDescending { it.second }
            .map { matchCasing(current, it.first) }

        val isExactKnown = wordFrequencies.containsKey(lower)

        // 3. Fuzzy autocorrect (Damerau-Levenshtein <= 2) when word isn't exact match
        var autocorrectWord: String? = null
        if (!isExactKnown && lower.length >= 2) {
            autocorrectWord = findBestCorrection(lower)?.let { matchCasing(current, it) }
        }

        val completions = prefixMatches.filter { !it.equals(current, ignoreCase = true) }

        // Build 3 chips: [left completion, center bold autocorrect/top, right completion]
        val center = when {
            shortcutExpansion != null -> results.first()
            autocorrectWord != null -> Suggestion(text = autocorrectWord, isAutocorrect = true)
            isExactKnown -> Suggestion(text = current, isAutocorrect = false)
            completions.isNotEmpty() -> Suggestion(text = completions.first(), isAutocorrect = true)
            else -> Suggestion(text = current)
        }

        val others = (completions + listOfNotNull(if (isExactKnown) null else current))
            .distinctBy { it.lowercase() }
            .filterNot { it.equals(center.text, ignoreCase = true) }

        val ordered = mutableListOf<Suggestion>()
        if (others.isNotEmpty()) ordered.add(Suggestion(text = others[0]))
        ordered.add(center)
        if (others.size > 1) ordered.add(Suggestion(text = others[1]))
        return ordered.take(3)
    }

    private fun collectPrefixMatches(prefix: String, limit: Int): List<Pair<String, Int>> {
        var node = root
        for (ch in prefix) {
            node = node.children[ch] ?: return emptyList()
        }
        val out = ArrayList<Pair<String, Int>>(limit * 2)
        val stack = ArrayDeque<TrieNode>()
        stack.add(node)
        var visited = 0
        while (stack.isNotEmpty() && visited < 400) {
            val cur = stack.removeFirst()
            visited++
            val w = cur.word
            if (w != null && wordFrequencies.containsKey(w)) {
                out.add(w to cur.frequency)
            }
            cur.children.values.forEach { stack.addLast(it) }
        }
        return out.sortedByDescending { it.second }.take(limit)
    }

    private fun findBestCorrection(input: String): String? {
        val maxDist = if (input.length <= 4) 1 else 2
        val len = input.length
        var bestWord: String? = null
        var bestScore = Int.MIN_VALUE
        val firstChar = input[0]

        for (candidateLen in (len - 1).coerceAtLeast(2)..(len + 1)) {
            val list = wordsByLength[candidateLen] ?: continue
            for (cand in list) {
                // Fast filter: share first char or second char
                if (cand[0] != firstChar && (cand.length < 2 || cand[1] != firstChar) && (input.length < 2 || cand[0] != input[1])) {
                    continue
                }
                val dist = damerauLevenshtein(input, cand, maxDist)
                if (dist in 1..maxDist) {
                    val freq = wordFrequencies[cand] ?: 100
                    val score = freq - dist * 18_000
                    if (score > bestScore) {
                        bestScore = score
                        bestWord = cand
                    }
                }
            }
        }
        return bestWord
    }

    private fun damerauLevenshtein(a: String, b: String, maxDist: Int): Int {
        val n = a.length
        val m = b.length
        if (kotlin.math.abs(n - m) > maxDist) return maxDist + 1
        val d = Array(n + 1) { IntArray(m + 1) }
        for (i in 0..n) d[i][0] = i
        for (j in 0..m) d[0][j] = j
        for (i in 1..n) {
            var rowMin = Int.MAX_VALUE
            for (j in 1..m) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                var v = min(min(d[i - 1][j] + 1, d[i][j - 1] + 1), d[i - 1][j - 1] + cost)
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                    v = min(v, d[i - 2][j - 2] + 1)
                }
                d[i][j] = v
                if (v < rowMin) rowMin = v
            }
            if (rowMin > maxDist) return maxDist + 1
        }
        return d[n][m]
    }

    private fun matchCasing(typed: String, target: String): String {
        if (typed.isEmpty()) return target
        if (typed.length > 1 && typed.all { !it.isLetter() || it.isUpperCase() }) {
            return target.uppercase()
        }
        if (typed[0].isUpperCase()) {
            return target.replaceFirstChar { it.uppercaseChar() }
        }
        return target
    }
}
