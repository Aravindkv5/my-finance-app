package com.example.myfinance.util

import android.content.Context

/**
 * Persists SMS messages / patterns explicitly marked by the user as "Not a Transaction"
 * so full inbox rescans and future live SMS broadcasts never re-import them.
 */
object IgnoredSmsStore {
    private const val PREFS_NAME = "ignored_sms_rules"
    private const val KEY_IGNORED_TEXTS = "ignored_normalized_texts"

    private fun normalize(raw: String): String {
        return raw.trim().replace(Regex("""\s+"""), " ").lowercase()
    }

    fun ignoreSms(context: Context, rawContent: String) {
        val norm = normalize(rawContent)
        if (norm.isBlank()) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = prefs.getStringSet(KEY_IGNORED_TEXTS, emptySet())?.toMutableSet() ?: mutableSetOf()
        current.add(norm)
        prefs.edit().putStringSet(KEY_IGNORED_TEXTS, current).apply()
    }

    fun isIgnored(context: Context, rawContent: String?): Boolean {
        if (rawContent.isNullOrBlank()) return false
        val norm = normalize(rawContent)
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = prefs.getStringSet(KEY_IGNORED_TEXTS, emptySet()) ?: return false
        return norm in current
    }

    fun getCount(context: Context): Int {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getStringSet(KEY_IGNORED_TEXTS, emptySet())?.size ?: 0
    }

    fun clearAll(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove(KEY_IGNORED_TEXTS).apply()
    }
}
