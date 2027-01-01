package com.example.word_impostor_mobile

import android.content.Context
import org.json.JSONArray

fun loadWordCategories(context: Context): List<WordCategory> {
    val json = context.assets.open("words.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
    val categories = JSONArray(json)
    return List(categories.length()) { index ->
        val category = categories.getJSONObject(index)
        val words = category.getJSONArray("words")
        WordCategory(category.getString("id"), category.getString("name"),
            List(words.length()) { wordIndex ->
                val word = words.getJSONObject(wordIndex)
                GameWord(word.getString("text"), word.optString("hint", ""))
            })
    }
}
