package com.example.word_impostor_mobile

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WordRepositoryTest {
    @Test fun originalWordListLoadsIncludingEntryWithoutHint() {
        val categories = loadWordCategories(InstrumentationRegistry.getInstrumentation().targetContext)
        assertEquals(17, categories.size)
        assertTrue(categories.all { it.words.isNotEmpty() })
        val superInggo = categories.single { it.id == "superheroes" }.words.single { it.text == "Super Inggo" }
        assertEquals("", superInggo.hint)
    }
}
