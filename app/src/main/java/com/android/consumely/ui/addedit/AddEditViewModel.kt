package com.android.consumely.ui.addedit

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.android.consumely.data.local.AppDatabase
import com.android.consumely.data.local.entity.ItemEntity
import com.android.consumely.data.local.entity.LocationEntity
import com.android.consumely.data.remote.jsonbin.SyncRepository
import com.android.consumely.data.remote.openfoodfacts.ProductRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface BarcodeLookupStatus {
    data object Idle : BarcodeLookupStatus
    data object Loading : BarcodeLookupStatus
    data object NotFound : BarcodeLookupStatus
    data object Error : BarcodeLookupStatus
}

data class AddEditUiState(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val locationId: String = AppDatabase.PANTRY_ID,
    val quantity: Int = 1,
    val unit: String? = null,
    val dateAdded: Long = System.currentTimeMillis(),
    val expiryDate: Long? = null,
    val barcode: String? = null,
    val locations: List<LocationEntity> = emptyList(),
    val isEditMode: Boolean = false,
    val barcodeStatus: BarcodeLookupStatus = BarcodeLookupStatus.Idle,
    val isSaved: Boolean = false
)

class AddEditViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val syncRepository = SyncRepository.getInstance(db)

    private val _uiState = MutableStateFlow(AddEditUiState())
    val uiState: StateFlow<AddEditUiState> = _uiState.asStateFlow()

    private var hasInitialized = false
    private var initialBarcodeConsumed: String? = null

    private var originalImagePath: String? = null
    private var originalHasNotifiedExpiry: Boolean = false
    private var originalExpiryDate: Long? = null
    private var originalLocationId: String? = null

    init {
        viewModelScope.launch {
            db.locationDao().getAllLocationsFlow().collect { locations ->
                _uiState.update { state ->
                    val resolvedLocationId = when {
                        locations.isEmpty() -> state.locationId
                        locations.any { it.id == state.locationId } -> state.locationId
                        else -> locations.first().id
                    }
                    state.copy(
                        locations = locations,
                        locationId = resolvedLocationId
                    )
                }
            }
        }
    }

    fun initialize(itemId: String?, initialScannedBarcode: String?) {
        if (!hasInitialized) {
            hasInitialized = true
            if (!itemId.isNullOrBlank()) {
                viewModelScope.launch {
                    val item = db.itemDao().getItemById(itemId)
                    if (item != null) {
                        originalImagePath = item.imagePath
                        originalHasNotifiedExpiry = item.hasNotifiedExpiry
                        originalExpiryDate = item.expiryDate
                        originalLocationId = item.locationId
                        _uiState.update { state ->
                            state.copy(
                                id = item.id,
                                name = item.name,
                                locationId = item.locationId,
                                quantity = item.quantity,
                                unit = item.unit,
                                dateAdded = item.dateAdded,
                                expiryDate = item.expiryDate,
                                barcode = item.barcode,
                                isEditMode = true,
                                isSaved = false
                            )
                        }
                    }
                }
            }
        }

        if (!initialScannedBarcode.isNullOrBlank() && initialBarcodeConsumed != initialScannedBarcode) {
            initialBarcodeConsumed = initialScannedBarcode
            onBarcodeScanned(initialScannedBarcode)
        }
    }

    fun onNameChanged(name: String) {
        _uiState.update { it.copy(name = name) }
    }

    fun onLocationChanged(locationId: String) {
        _uiState.update { it.copy(locationId = locationId) }
    }

    fun onQuantityChanged(quantity: Int) {
        _uiState.update { it.copy(quantity = quantity.coerceAtLeast(1)) }
    }

    fun onExpiryDateChanged(expiryDate: Long?) {
        _uiState.update { it.copy(expiryDate = expiryDate) }
    }

    fun onBarcodeScanned(barcode: String) {
        _uiState.update {
            it.copy(
                barcode = barcode,
                barcodeStatus = BarcodeLookupStatus.Loading
            )
        }
        viewModelScope.launch {
            val result = ProductRepository.fetchProductName(barcode)
            result.onSuccess { productName ->
                if (!productName.isNullOrBlank()) {
                    _uiState.update { state ->
                        state.copy(
                            name = state.name.ifBlank { productName },
                            barcodeStatus = BarcodeLookupStatus.Idle
                        )
                    }
                } else {
                    _uiState.update { it.copy(barcodeStatus = BarcodeLookupStatus.NotFound) }
                }
            }.onFailure {
                _uiState.update { it.copy(barcodeStatus = BarcodeLookupStatus.Error) }
            }
        }
    }

    fun saveItem() {
        val currentState = _uiState.value
        if (currentState.name.isBlank()) return

        val expiryOrLocationChanged = currentState.isEditMode && (
            currentState.expiryDate != originalExpiryDate ||
                currentState.locationId != originalLocationId
            )

        viewModelScope.launch {
            val item = ItemEntity(
                id = currentState.id,
                name = currentState.name.trim(),
                locationId = currentState.locationId,
                quantity = currentState.quantity,
                unit = currentState.unit,
                dateAdded = currentState.dateAdded,
                expiryDate = currentState.expiryDate,
                imagePath = originalImagePath,
                barcode = currentState.barcode,
                lastUpdated = System.currentTimeMillis(),
                isDeleted = false,
                hasNotifiedExpiry = currentState.isEditMode &&
                    !expiryOrLocationChanged &&
                    originalHasNotifiedExpiry
            )
            db.itemDao().insertOrUpdate(item)
            _uiState.update { it.copy(isSaved = true) }
            syncRepository.syncIfConfigured(getApplication())
        }
    }
}
