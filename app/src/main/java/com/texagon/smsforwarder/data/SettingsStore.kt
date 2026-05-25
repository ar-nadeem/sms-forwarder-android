package com.texagon.smsforwarder.data

import android.content.Context
import android.content.SharedPreferences

class SettingsStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    init { migrateLegacySingleNumber() }

    private fun migrateLegacySingleNumber() {
        val legacy = prefs.getString(KEY_LEGACY_DEST_NUMBER, null)
        if (!legacy.isNullOrBlank() && !prefs.contains(KEY_DEST_NUMBERS)) {
            prefs.edit()
                .putStringSet(KEY_DEST_NUMBERS, setOf(legacy.trim()))
                .remove(KEY_LEGACY_DEST_NUMBER)
                .apply()
        }
    }

    var enabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, false)
        set(v) = prefs.edit().putBoolean(KEY_ENABLED, v).apply()

    var forwardSmsEnabled: Boolean
        get() = prefs.getBoolean(KEY_FWD_SMS, false)
        set(v) = prefs.edit().putBoolean(KEY_FWD_SMS, v).apply()

    var forwardNtfyEnabled: Boolean
        get() = prefs.getBoolean(KEY_FWD_NTFY, true)
        set(v) = prefs.edit().putBoolean(KEY_FWD_NTFY, v).apply()

    /**
     * One or more E.164-style numbers. Stored as a StringSet but exposed as a List
     * so callers can iterate deterministically. The UI accepts comma- or newline-
     * separated entries; whitespace is trimmed and blanks dropped.
     */
    var destinationNumbers: List<String>
        get() = prefs.getStringSet(KEY_DEST_NUMBERS, emptySet())
            ?.filter { it.isNotBlank() }
            ?.sorted()
            ?: emptyList()
        set(v) {
            val cleaned = v.map { it.trim() }.filter { it.isNotBlank() }.toSet()
            prefs.edit().putStringSet(KEY_DEST_NUMBERS, cleaned).apply()
        }

    /** Convenience for displaying / editing in a single text field. */
    var destinationNumbersText: String
        get() = destinationNumbers.joinToString("\n")
        set(v) {
            destinationNumbers = v.split('\n', ',', ';').map { it.trim() }
        }

    /** Full ntfy URL, e.g. https://ntfy.sh/my-secret-topic */
    var ntfyUrl: String
        get() = prefs.getString(KEY_NTFY_URL, "") ?: ""
        set(v) = prefs.edit().putString(KEY_NTFY_URL, v).apply()

    /** Optional bearer/access token for self-hosted ntfy. */
    var ntfyToken: String
        get() = prefs.getString(KEY_NTFY_TOKEN, "") ?: ""
        set(v) = prefs.edit().putString(KEY_NTFY_TOKEN, v).apply()

    companion object {
        private const val PREFS = "sms_forwarder_prefs"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_FWD_SMS = "fwd_sms"
        private const val KEY_FWD_NTFY = "fwd_ntfy"
        private const val KEY_DEST_NUMBERS = "dest_numbers"
        private const val KEY_LEGACY_DEST_NUMBER = "dest_number"
        private const val KEY_NTFY_URL = "ntfy_url"
        private const val KEY_NTFY_TOKEN = "ntfy_token"
    }
}
