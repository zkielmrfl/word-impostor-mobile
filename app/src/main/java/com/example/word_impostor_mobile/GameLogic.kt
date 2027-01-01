package com.example.word_impostor_mobile

import kotlin.random.Random

data class GameWord(val text: String, val hint: String)
data class WordCategory(val id: String, val name: String, val words: List<GameWord>)

data class GameSession(
    val playerNames: List<String>,
    val secretWord: String,
    val wordHint: String,
    val impostorIndex: Int,
    val hintsEnabled: Boolean
)

fun initializeGame(
    playerNames: List<String>,
    selectedCategories: Set<String>,
    categories: List<WordCategory>,
    hintsEnabled: Boolean,
    random: Random = Random.Default
): GameSession {
    require(playerNames.size >= 3 && playerNames.none { it.isBlank() })
    val words = categories.filter { it.name in selectedCategories }.flatMap { it.words }
    require(words.isNotEmpty())
    val word = words[random.nextInt(words.size)]
    return GameSession(playerNames.map { it.trim() }, word.text, word.hint,
        random.nextInt(playerNames.size), hintsEnabled)
}
