package com.android.consumely.ui.inventory

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.android.consumely.data.local.AppDatabase
import com.android.consumely.data.local.entity.LocationEntity
import com.android.consumely.data.local.entity.getDisplayName
import com.android.consumely.data.local.model.ItemWithLocation
import com.android.consumely.data.local.preferences.SettingsManager
import com.android.consumely.data.remote.jsonbin.SyncRepository
import com.android.consumely.util.NotificationHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

enum class SortOrder {
    EXPIRY_DATE,
    DATE_ADDED,
    NAME,
    QUANTITY
}

data class InventoryUiState(
    val locations: List<LocationEntity> = emptyList(),
    val selectedLocationId: String? = null,
    val items: List<ItemWithLocation> = emptyList(),
    val searchQuery: String = "",
    val sortOrder: SortOrder = SortOrder.EXPIRY_DATE,
    val yellowThresholdMonths: Int = SettingsManager.DEFAULT_YELLOW_MONTHS,
    val redThresholdMonths: Int = SettingsManager.DEFAULT_RED_MONTHS
)

private data class FilterState(
    val selectedLocationId: String?,
    val searchQuery: String,
    val sortOrder: SortOrder
)

class InventoryViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val syncRepository = SyncRepository.getInstance(db)

    private val _selectedLocationId = MutableStateFlow<String?>(null)
    private val _searchQuery = MutableStateFlow("")
    private val _sortOrder = MutableStateFlow(SortOrder.EXPIRY_DATE)

    private val _uiState = MutableStateFlow(InventoryUiState())
    val uiState: StateFlow<InventoryUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            syncRepository.syncIfConfigured(getApplication())
            try {
                NotificationHelper.checkAndNotifyExpiringItems(getApplication())
            } catch (_: Exception) {
                // Ignore notification errors on startup
            }
        }

        val filterFlow = combine(_selectedLocationId, _searchQuery, _sortOrder, ::FilterState)

        viewModelScope.launch {
            combine(
                db.locationDao().getAllLocationsFlow(),
                db.itemDao().getAllItemsWithLocationFlow(),
                filterFlow
            ) { locations, allItemsWithLoc, filter ->
                val validSelectedLocId = filter.selectedLocationId?.takeIf { selectedId ->
                    locations.any { it.id == selectedId }
                }

                val filteredByLoc = if (validSelectedLocId == null) {
                    allItemsWithLoc
                } else {
                    allItemsWithLoc.filter { it.item.locationId == validSelectedLocId }
                }

                val query = filter.searchQuery
                val filteredByQuery = if (query.isBlank()) {
                    filteredByLoc
                } else {
                    val appContext = getApplication<Application>()
                    filteredByLoc.filter {
                        it.item.name.contains(query, ignoreCase = true) ||
                            it.location.name.contains(query, ignoreCase = true) ||
                            it.location.getDisplayName(appContext).contains(query, ignoreCase = true)
                    }
                }

                val yellowMonths = SettingsManager.DEFAULT_YELLOW_MONTHS
                val redMonths = SettingsManager.DEFAULT_RED_MONTHS

                val sorted = when (filter.sortOrder) {
                    SortOrder.EXPIRY_DATE -> filteredByQuery.sortedWith(
                        compareBy<ItemWithLocation> {
                            calculateItemStatusGroup(
                                expiryDate = it.item.expiryDate,
                                dateAdded = it.item.dateAdded,
                                locationType = it.location.type,
                                yellowMonths = yellowMonths,
                                redMonths = redMonths
                            ).priority
                        }.thenBy { it.item.name.lowercase() }
                    )
                    SortOrder.DATE_ADDED -> filteredByQuery.sortedByDescending { it.item.dateAdded }
                    SortOrder.NAME -> filteredByQuery.sortedBy { it.item.name.lowercase() }
                    SortOrder.QUANTITY -> filteredByQuery.sortedByDescending { it.item.quantity }
                }

                InventoryUiState(
                    locations = locations,
                    selectedLocationId = validSelectedLocId,
                    items = sorted,
                    searchQuery = query,
                    sortOrder = filter.sortOrder,
                    yellowThresholdMonths = yellowMonths,
                    redThresholdMonths = redMonths
                )
            }.collect { state ->
                _uiState.value = state
            }
        }
    }

    fun selectLocation(locationId: String?) {
        _selectedLocationId.value = locationId
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSortOrder(sortOrder: SortOrder) {
        _sortOrder.value = sortOrder
    }

    fun updateQuantity(itemId: String, currentQuantity: Int, delta: Int) {
        val newQuantity = (currentQuantity + delta).coerceAtLeast(0)
        viewModelScope.launch {
            if (newQuantity == 0) {
                db.itemDao().softDelete(itemId)
            } else {
                db.itemDao().updateQuantity(itemId, newQuantity)
            }
            syncRepository.syncIfConfigured(getApplication())
        }
    }

    fun deleteItem(itemId: String) {
        viewModelScope.launch {
            db.itemDao().softDelete(itemId)
            syncRepository.syncIfConfigured(getApplication())
        }
    }

    fun restoreItem(itemId: String, quantity: Int) {
        viewModelScope.launch {
            db.itemDao().restore(itemId, quantity.coerceAtLeast(1))
            syncRepository.syncIfConfigured(getApplication())
        }
    }
}
