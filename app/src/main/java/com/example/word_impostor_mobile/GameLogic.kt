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

enum class RoundOutcome { CIVILIANS_WIN, IMPOSTOR_WINS, CONTINUE }

data class RoundResult(val eliminatedIndex: Int, val remainingPlayers: List<Int>, val outcome: RoundOutcome)

fun resolveVote(game: GameSession, alivePlayers: List<Int>, selectedPlayer: Int): RoundResult {
    require(alivePlayers.distinct().size == alivePlayers.size)
    require(alivePlayers.all { it in game.playerNames.indices } && game.impostorIndex in alivePlayers)
    require(selectedPlayer in alivePlayers)
    val remaining = alivePlayers.filter { it != selectedPlayer }
    val outcome = when {
        selectedPlayer == game.impostorIndex -> RoundOutcome.CIVILIANS_WIN
        remaining.size <= 2 -> RoundOutcome.IMPOSTOR_WINS
        else -> RoundOutcome.CONTINUE
    }
    return RoundResult(selectedPlayer, remaining, outcome)
}
