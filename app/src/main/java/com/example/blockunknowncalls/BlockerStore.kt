package com.example.blockunknowncalls

import android.content.Context
import android.content.SharedPreferences

/**
 * Acesso centralizado às preferências usadas pelo app e pelo serviço de bloqueio.
 */
object BlockerStore {
    const val PREFS = "Settings"
    const val KEY_ENABLED = "enabled"
    const val KEY_AUTO_BLOCK = "auto_block"
    const val KEY_ONLY_DDDS = "only_ddds"
    private const val KEY_BLOCKED_DDDS = "blocked_ddds"
    private const val KEY_WHITELIST = "whitelist"
    private const val KEY_HISTORY = "history_log"
    private const val KEY_HISTORY_LEGACY = "history"
    private const val MAX_HISTORY = 200

    data class Entry(val number: String, val time: Long)

    fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ---------- Histórico ----------

    fun history(prefs: SharedPreferences): List<Entry> {
        migrateLegacyHistory(prefs)
        return prefs.getStringSet(KEY_HISTORY, emptySet()).orEmpty().map(::parse)
    }

    fun addToHistory(prefs: SharedPreferences, number: String) {
        val set = prefs.getStringSet(KEY_HISTORY, emptySet()).orEmpty().toMutableSet()
        set.add("${System.currentTimeMillis()};$number")
        val trimmed = if (set.size > MAX_HISTORY) {
            set.sortedByDescending { parse(it).time }.take(MAX_HISTORY).toSet()
        } else set
        prefs.edit().putStringSet(KEY_HISTORY, trimmed).apply()
    }

    fun removeFromHistory(prefs: SharedPreferences, number: String) {
        val set = prefs.getStringSet(KEY_HISTORY, emptySet()).orEmpty()
            .filterNot { numberKey(parse(it).number) == numberKey(number) }.toSet()
        prefs.edit().putStringSet(KEY_HISTORY, set).apply()
    }

    fun clearHistory(prefs: SharedPreferences) {
        prefs.edit().remove(KEY_HISTORY).remove(KEY_HISTORY_LEGACY).apply()
    }

    private fun parse(raw: String): Entry {
        val i = raw.indexOf(';')
        if (i < 0) return Entry(raw, 0)
        return Entry(raw.substring(i + 1), raw.substring(0, i).toLongOrNull() ?: 0)
    }

    /** Versões antigas guardavam só o número, sem horário. */
    private fun migrateLegacyHistory(prefs: SharedPreferences) {
        val legacy = prefs.getStringSet(KEY_HISTORY_LEGACY, null) ?: return
        val set = prefs.getStringSet(KEY_HISTORY, emptySet()).orEmpty().toMutableSet()
        legacy.forEach { set.add("0;$it") }
        prefs.edit().putStringSet(KEY_HISTORY, set).remove(KEY_HISTORY_LEGACY).apply()
    }

    // ---------- Whitelist ----------

    fun whitelist(prefs: SharedPreferences): Set<String> =
        prefs.getStringSet(KEY_WHITELIST, emptySet()).orEmpty()

    fun addToWhitelist(prefs: SharedPreferences, number: String) {
        val set = whitelist(prefs).toMutableSet()
        if (set.any { PhoneNumbers.sameNumber(it, number) }) return
        set.add(number)
        prefs.edit().putStringSet(KEY_WHITELIST, set).apply()
    }

    fun removeFromWhitelist(prefs: SharedPreferences, number: String) {
        val set = whitelist(prefs).toMutableSet()
        set.remove(number)
        prefs.edit().putStringSet(KEY_WHITELIST, set).apply()
    }

    fun isWhitelisted(prefs: SharedPreferences, number: String): Boolean =
        whitelist(prefs).any { PhoneNumbers.sameNumber(it, number) }

    // ---------- DDDs bloqueados ----------

    fun blockedDdds(prefs: SharedPreferences): Set<String> =
        prefs.getStringSet(KEY_BLOCKED_DDDS, emptySet()).orEmpty()

    fun addBlockedDdds(prefs: SharedPreferences, ddds: Collection<String>) {
        prefs.edit().putStringSet(KEY_BLOCKED_DDDS, blockedDdds(prefs) + ddds).apply()
    }

    fun removeBlockedDdd(prefs: SharedPreferences, ddd: String) {
        prefs.edit().putStringSet(KEY_BLOCKED_DDDS, blockedDdds(prefs) - ddd).apply()
    }

    /**
     * Bloquear só os DDDs da lista, deixando os demais desconhecidos tocarem.
     * Com a lista vazia não vale, senão o app não bloquearia nada.
     */
    fun onlyDdds(prefs: SharedPreferences): Boolean =
        prefs.getBoolean(KEY_ONLY_DDDS, false) && blockedDdds(prefs).isNotEmpty()

    // ---------- Comparação de números ----------

    /**
     * Chave usada para agrupar o mesmo número escrito de formas diferentes
     * (+55 11 98765-4321, 011987654321, 98765-4321...). Número privado vira "".
     */
    fun numberKey(number: String): String {
        val digits = number.filter(Char::isDigit)
        return if (digits.length >= 8) digits.takeLast(8) else digits
    }

    /** Quantas vezes o número já foi bloqueado (considerando formatos diferentes). */
    fun blockedCount(prefs: SharedPreferences, number: String): Int {
        val key = numberKey(number)
        return history(prefs).count { numberKey(it.number) == key }
    }
}
