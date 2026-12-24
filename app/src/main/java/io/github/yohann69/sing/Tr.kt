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
        runCatching { loadWords(context.assets.open("words.json").bufferedReader().use { it.readText() }) }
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

    /** The Mac's messages (English) and the quiz (French), each with its translation; "{}" stands for a name or a number. */
    private class Words(val exact: Map<String, String>) {
        class Pattern(val parts: List<String>, val out: String, val size: Int)
        // Longest first, so the most precise sentence wins.
        val patterns = exact.filterKeys { "{}" in it }.map { (k, v) -> Pattern(k.split("{}"), v, k.length - 2 * (k.split("{}").size - 1)) }.sortedByDescending { it.size }

        fun of(s: String, shortest: Int): String {
            exact[s]?.let { return it }
            for (p in patterns) {
                if (p.size < shortest) continue
                val args = match(s, p.parts) ?: continue
                val pieces = p.out.split("{}")
                return buildString { pieces.forEachIndexed { i, t -> append(t); if (i < args.size) append(exact[args[i]] ?: args[i]) } }
            }
            return s
        }

        private fun match(s: String, parts: List<String>): List<String>? {
            if (s.length < parts.sumOf { it.length } || !s.startsWith(parts.first()) || !s.endsWith(parts.last())) return null
            var rest = s.substring(parts.first().length, s.length - parts.last().length)
            val args = mutableListOf<String>()
            for (p in parts.subList(1, parts.size - 1)) {
                val i = rest.indexOf(p)
                if (i < 0) return null
                args += rest.substring(0, i); rest = rest.substring(i + p.length)
            }
            args += rest
            return args.takeIf { "" !in it }
        }
    }
    private var host = Words(emptyMap())
    private var quiz = Words(emptyMap())
    val isFrench get() = table.isNotEmpty()

    fun loadWords(text: String) {
        val j = Json.parseToJsonElement(text).jsonObject
        fun part(k: String) = Words(j.getValue(k).jsonObject.mapValues { it.value.jsonPrimitive.content })
        host = part("host"); quiz = part("quiz")
    }

    fun ofHost(s: String): String = ofHost(s, isFrench)
    fun ofHost(s: String, french: Boolean): String = if (french) host.of(s, 4) else quiz.of(s, 10)
    fun ofQuiz(s: String): String = if (isFrench) s else quiz.of(s, 0)
}

fun tr(s: String): String = Tr.get(s)

/** A sentence received from the Mac, in this device's language; unknown ones are shown as they came. */
fun trHost(s: String): String = Tr.get(s).let { if (it != s) it else Tr.ofHost(s) }

/** A sentence of the quiz, written in French, in this device's language. */
fun say(french: String): String = Tr.ofQuiz(french)
