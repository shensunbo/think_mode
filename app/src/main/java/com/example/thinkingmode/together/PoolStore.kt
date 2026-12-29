package com.example.thinkingmode.together

import android.content.Context
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Independent of the journal file and GitHub backup. Only explicitly saved pools are persisted. */
class PoolStore(context: Context) {
    private val prefs = context.getSharedPreferences("decision_pools", Context.MODE_PRIVATE)

    fun load(): List<Pool> {
        val text = prefs.getString("pools", null) ?: return emptyList()
        require(text.length <= 128 * 1024)
        return Json.decodeFromString<List<Pool>>(text).also { pools ->
            require(pools.size <= MAX_POOLS && pools.all { it.valid() } && pools.distinctBy { it.name }.size == pools.size)
        }
    }

    fun save(pools: List<Pool>) {
        require(pools.size <= MAX_POOLS && pools.all { it.valid() })
        prefs.edit().putString("pools", Json.encodeToString(pools)).apply()
    }
}
