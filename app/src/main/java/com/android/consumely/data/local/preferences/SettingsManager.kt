package com.android.consumely.data.local.preferences

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SettingsManager private constructor(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _lastSyncedTimestampFlow = MutableStateFlow(prefs.getLong(KEY_LAST_SYNCED_TIME, 0L))
    val lastSyncedTimestampFlow: StateFlow<Long> = _lastSyncedTimestampFlow.asStateFlow()

    var apiKey: String
        get() = prefs.getString(KEY_API_KEY, "") ?: ""
        set(value) = prefs.edit { putString(KEY_API_KEY, value) }

    var binId: String
        get() = prefs.getString(KEY_BIN_ID, "") ?: ""
        set(value) = prefs.edit { putString(KEY_BIN_ID, value) }

    var lastSyncedTimestamp: Long
        get() = _lastSyncedTimestampFlow.value
        set(value) {
            prefs.edit { putLong(KEY_LAST_SYNCED_TIME, value) }
            _lastSyncedTimestampFlow.value = value
        }

    companion object {
        private const val PREFS_NAME = "consumely_prefs"
        private const val KEY_API_KEY = "jsonbin_api_key"
        private const val KEY_BIN_ID = "jsonbin_bin_id"
        private const val KEY_LAST_SYNCED_TIME = "last_synced_time"

        const val DEFAULT_YELLOW_MONTHS = 6
        const val DEFAULT_RED_MONTHS = 9

        @Volatile
        private var INSTANCE: SettingsManager? = null

        fun getInstance(context: Context): SettingsManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: SettingsManager(context).also { INSTANCE = it }
            }
        }
    }
}
