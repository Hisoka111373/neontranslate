package com.apkscode.neontranslate.data

import android.content.Context

/** Historial local, limitado y sin salir del dispositivo. */
class HistoryStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(): List<TranslationHistoryItem> =
        HistoryCodec.decode(prefs.getString(KEY_HISTORY, null)).take(MAX_ITEMS)

    fun save(items: List<TranslationHistoryItem>) {
        prefs.edit()
            .putString(KEY_HISTORY, HistoryCodec.encode(items.take(MAX_ITEMS)))
            .apply()
    }

    companion object {
        const val MAX_ITEMS = 100
        private const val PREFS = "neontranslate_history"
        private const val KEY_HISTORY = "history_v1"
    }
}
