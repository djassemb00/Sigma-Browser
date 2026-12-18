package app.sigma.data

import android.content.Context
import app.sigma.engine.SitePermission

/**
 * Site permission decisions the user asked us to remember.
 *
 * Storage format is deliberately flat `host|permission=1|0` instead of a table:
 * this is a handful of rows per person, and a schema would be more code than
 * data. The codec is pure so the parsing rules are testable without Android.
 */
object PermissionMemoryCodec {

    const val SEPARATOR = "\n"

    fun key(host: String, permission: SitePermission): String =
        host.trim().lowercase() + "|" + permission.name.lowercase()

    fun encode(decisions: Map<String, Boolean>): String =
        decisions.entries.joinToString(SEPARATOR) { (key, allowed) -> "$key=${if (allowed) 1 else 0}" }

    /**
     * Unknown or damaged lines are dropped, not thrown: a corrupted preference
     * must not stop the browser from starting.
     */
    fun decode(raw: String?): Map<String, Boolean> {
        if (raw.isNullOrBlank()) return emptyMap()
        val result = LinkedHashMap<String, Boolean>()
        raw.split(SEPARATOR).forEach { line ->
            val key = line.substringBefore('=', "").trim()
            val value = line.substringAfter('=', "").trim()
            if (key.isBlank() || key.count { it == '|' } != 1) return@forEach
            when (value) {
                "1" -> result[key] = true
                "0" -> result[key] = false
                else -> Unit
            }
        }
        return result
    }

    /** Most recent decisions win, and the list never grows without bound. */
    fun trim(decisions: Map<String, Boolean>, limit: Int): Map<String, Boolean> =
        if (decisions.size <= limit) {
            decisions
        } else {
            // Map.entries is a Set, so keep insertion order explicitly.
            decisions.entries.toList().takeLast(limit).associate { it.key to it.value }
        }
}

interface PermissionMemory {

    /** null means "ask again"; true and false are remembered answers. */
    fun decisionFor(host: String, permission: SitePermission): Boolean?

    fun remember(host: String, permission: SitePermission, allow: Boolean)

    fun clear()
}

class AndroidPermissionMemory(context: Context) : PermissionMemory {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun decisionFor(host: String, permission: SitePermission): Boolean? {
        if (host.isBlank()) return null
        val decisions = PermissionMemoryCodec.decode(prefs.getString(KEY_DECISIONS, null))
        return decisions[PermissionMemoryCodec.key(host, permission)]
    }

    override fun remember(host: String, permission: SitePermission, allow: Boolean) {
        if (host.isBlank()) return
        val current = PermissionMemoryCodec.decode(prefs.getString(KEY_DECISIONS, null)).toMutableMap()
        // Re-insert so the newest decision is the last one kept by trim().
        val key = PermissionMemoryCodec.key(host, permission)
        current.remove(key)
        current[key] = allow
        val trimmed = PermissionMemoryCodec.trim(current, MAX_DECISIONS)
        prefs.edit().putString(KEY_DECISIONS, PermissionMemoryCodec.encode(trimmed)).apply()
    }

    override fun clear() {
        prefs.edit().remove(KEY_DECISIONS).apply()
    }

    private companion object {
        const val PREFS_NAME = "sigma_permissions"
        const val KEY_DECISIONS = "decisions"
        /** Enough for a person's daily sites, small enough to scan on every prompt. */
        const val MAX_DECISIONS = 200
    }
}
