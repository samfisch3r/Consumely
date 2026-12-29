package com.android.consumely.ui.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.android.consumely.data.local.AppDatabase
import com.android.consumely.data.local.preferences.SettingsManager
import com.android.consumely.data.remote.jsonbin.SyncRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface SyncStatus {
    data object Idle : SyncStatus
    data object Syncing : SyncStatus
    data object Success : SyncStatus
    data class Error(val detail: String?) : SyncStatus
}

data class SettingsUiState(
    val apiKey: String = "",
    val binId: String = "",
    val syncStatus: SyncStatus = SyncStatus.Idle,
    val lastSyncedTime: Long = 0L
)

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val settingsManager = SettingsManager.getInstance(application)
    private val syncRepository = SyncRepository.getInstance(db)

    private val _uiState = MutableStateFlow(
        SettingsUiState(
            apiKey = settingsManager.apiKey,
            binId = settingsManager.binId,
            lastSyncedTime = settingsManager.lastSyncedTimestamp
        )
    )
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            settingsManager.lastSyncedTimestampFlow.collect { timestamp ->
                _uiState.update { it.copy(lastSyncedTime = timestamp) }
            }
        }
    }

    fun onApiKeyChanged(key: String) {
        settingsManager.apiKey = key
        _uiState.update { it.copy(apiKey = key) }
    }

    fun onBinIdChanged(binId: String) {
        settingsManager.binId = binId
        _uiState.update { it.copy(binId = binId) }
    }

    fun triggerSync() {
        val currentState = _uiState.value
        _uiState.update { it.copy(syncStatus = SyncStatus.Syncing) }

        viewModelScope.launch {
            val result = syncRepository.performSync(
                apiKey = currentState.apiKey,
                binId = currentState.binId
            )
            result.onSuccess {
                val now = System.currentTimeMillis()
                settingsManager.lastSyncedTimestamp = now
                _uiState.update {
                    it.copy(
                        syncStatus = SyncStatus.Success,
                        lastSyncedTime = now
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(syncStatus = SyncStatus.Error(error.message))
                }
            }
        }
    }
}
