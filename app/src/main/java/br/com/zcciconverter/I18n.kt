package br.com.zcciconverter

import android.content.Context

object I18n {
    val codes = listOf("pt", "en", "es", "fr", "zh", "hi", "ar", "ru")
    val names = listOf("Português (Brasil)", "English", "Español", "Français", "中文", "हिन्दी", "العربية", "Русский")
    private var table = emptyMap<String, String>()
    private var regex: Regex? = null

    /** choice < 0 segue o idioma do aparelho; sem tradução, usa inglês. */
    fun load(c: Context, choice: Int) {
        val i = if (choice >= 0) choice
            else codes.indexOf(java.util.Locale.getDefault().language).let { if (it < 0) 1 else it }
        table = if (i == 0) emptyMap() else c.assets.open("i18n.txt").bufferedReader().readLines()
            .map { it.split('|') }.associate { it[0] to it[i] }
        regex = if (table.isEmpty()) null
            else Regex(table.keys.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) })
    }

    fun tr(s: String): String = regex?.replace(s) { table[it.value] ?: it.value } ?: s
}
