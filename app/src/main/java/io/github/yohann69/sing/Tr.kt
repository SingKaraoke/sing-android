package io.github.yohann69.sing

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.Locale

/** UI text: English stays the key, assets/fr.json holds the French. The language is chosen per device;
 *  the table is Compose state, so changing it redraws every screen at once. */
object Tr {
    val choices = listOf("system" to "System", "fr" to "Français", "en" to "English")
    var language by mutableStateOf("system")
        private set
    private var table by mutableStateOf(emptyMap<String, String>())
    private var french: Map<String, String>? = null

    fun load(context: Context) {
        language = context.getSharedPreferences("sing", Context.MODE_PRIVATE).getString("language", "system") ?: "system"
        apply(context)
    }

    fun set(context: Context, lang: String) {
        context.getSharedPreferences("sing", Context.MODE_PRIVATE).edit().putString("language", lang).apply()
        language = lang
        apply(context)
    }

    private fun apply(context: Context) {
        val fr = when (language) { "fr" -> true; "en" -> false; else -> Locale.getDefault().language == "fr" }
        table = if (!fr) emptyMap() else french ?: runCatching {
            val text = context.assets.open("fr.json").bufferedReader().use { it.readText() }
            Json.parseToJsonElement(text).jsonObject.mapValues { it.value.jsonPrimitive.content }
        }.getOrDefault(emptyMap()).also { french = it }
    }

    fun get(s: String) = table[s] ?: s
}

fun tr(s: String): String = Tr.get(s)
