package com.example.lifeos.data.assets

import android.content.Context
import com.example.lifeos.domain.Book
import com.example.lifeos.domain.Template
import com.example.lifeos.domain.WisdomData
import com.example.lifeos.domain.WorkspaceDef
import kotlinx.serialization.json.Json

class AssetRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    val books: List<Book> by lazy {
        loadAsset("books.json")
    }

    val templates: List<Template> by lazy {
        loadAsset("templates.json")
    }

    val wisdom: WisdomData by lazy {
        loadAsset("wisdom.json")
    }

    val workspaces: List<WorkspaceDef> by lazy {
        loadAsset("workspaces.json")
    }

    private inline fun <reified T> loadAsset(fileName: String): T {
        val text = context.assets.open(fileName).bufferedReader().use { it.readText() }
        return json.decodeFromString(text)
    }
}
