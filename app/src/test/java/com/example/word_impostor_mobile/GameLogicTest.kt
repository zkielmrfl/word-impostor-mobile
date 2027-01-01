package com.example.word_impostor_mobile

import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class GameLogicTest {
    private val categories = listOf(
        WordCategory("a", "Animals", listOf(GameWord("Cat", "Meow"), GameWord("Dog", "Bark"))),
        WordCategory("b", "Foods", listOf(GameWord("Cake", "Sweet")))
    )

    @Test fun `initialization preserves players and chooses from selected words`() {
        repeat(100) { seed ->
            val game = initializeGame(listOf(" Alice ", "Bob", "Charlie"), setOf("Animals"), categories, true, Random(seed))
            assertEquals(listOf("Alice", "Bob", "Charlie"), game.playerNames)
            assertTrue(game.impostorIndex in game.playerNames.indices)
            assertTrue(categories[0].words.contains(GameWord(game.secretWord, game.wordHint)))
            assertTrue(game.hintsEnabled)
        }
    }

    @Test fun `empty word pools and invalid players are rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            initializeGame(listOf("A", "B", "C"), emptySet(), categories, false)
        }
        assertThrows(IllegalArgumentException::class.java) {
            initializeGame(listOf("A", "", "C"), setOf("Foods"), categories, false)
        }
    }

    @Test fun `voting matches the original win and continuation rules`() {
        val game = GameSession(listOf("A", "B", "C", "D"), "Cat", "Meow", 1, false)
        assertEquals(RoundOutcome.CIVILIANS_WIN, resolveVote(game, listOf(0, 1, 2, 3), 1).outcome)
        val first = resolveVote(game, listOf(0, 1, 2, 3), 0)
        assertEquals(RoundOutcome.CONTINUE, first.outcome)
        assertEquals(listOf(1, 2, 3), first.remainingPlayers)
        assertEquals(RoundOutcome.IMPOSTOR_WINS, resolveVote(game, first.remainingPlayers, 2).outcome)
        assertThrows(IllegalArgumentException::class.java) { resolveVote(game, first.remainingPlayers, 0) }
    }
}
