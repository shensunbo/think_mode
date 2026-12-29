package com.example.thinkingmode.together

import android.content.Context
import kotlinx.serialization.json.Json

/** Read-only migration from 0.4.0, until the first version 2 snapshot is written. */
class PoolStore(context: Context) {
    private val prefs = context.getSharedPreferences("decision_pools", Context.MODE_PRIVATE)

    fun load(): List<Pool> {
        val text = prefs.getString("pools", null) ?: return emptyList()
        require(text.length <= 128 * 1024)
        return Json.decodeFromString<List<Pool>>(text).also { pools ->
            require(pools.size <= MAX_POOLS && pools.all { it.valid() } && pools.distinctBy { it.name }.size == pools.size)
        }
    }
}
