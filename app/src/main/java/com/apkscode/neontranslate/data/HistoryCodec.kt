package com.apkscode.neontranslate.data

import org.json.JSONArray
import org.json.JSONObject

data class TranslationHistoryItem(
    val id: Long,
    val source: String,
    val target: String,
    val input: String,
    val output: String,
    val provider: TranslationProvider,
)

/**
 * Serialización estable del historial. Se mantiene independiente de Android
 * para poder probarla en la JVM.
 */
object HistoryCodec {

    fun encode(items: List<TranslationHistoryItem>): String {
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject()
                    .put("id", item.id)
                    .put("source", item.source)
                    .put("target", item.target)
                    .put("input", item.input)
                    .put("output", item.output)
                    .put("provider", item.provider.name),
            )
        }
        return array.toString()
    }

    fun decode(raw: String?): List<TranslationHistoryItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val output = item.optString("output")
                    if (output.isBlank()) continue
                    val provider = runCatching {
                        TranslationProvider.valueOf(item.optString("provider"))
                    }.getOrDefault(TranslationProvider.ONLINE)
                    add(
                        TranslationHistoryItem(
                            id = item.optLong("id", 0L),
                            source = item.optString("source", "auto"),
                            target = item.optString("target", "es"),
                            input = item.optString("input"),
                            output = output,
                            provider = provider,
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
