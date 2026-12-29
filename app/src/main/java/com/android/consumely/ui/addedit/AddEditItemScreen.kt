package com.android.consumely.ui.addedit

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.consumely.R
import com.android.consumely.data.local.entity.getDisplayName
import com.android.consumely.ui.inventory.formatExpiryDate

@Composable
fun AddEditItemScreen(
    viewModel: AddEditViewModel,
    itemId: String?,
    scannedBarcode: String?,
    onNavigateBack: () -> Unit,
    onScanBarcodeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var locationMenuExpanded by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    LaunchedEffect(itemId, scannedBarcode) {
        viewModel.initialize(itemId = itemId, initialScannedBarcode = scannedBarcode)
    }

    LaunchedEffect(uiState.isSaved) {
        if (uiState.isSaved) {
            onNavigateBack()
        }
    }

    val selectedLocation = uiState.locations.find { it.id == uiState.locationId }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (uiState.isEditMode) stringResource(R.string.nav_edit_item)
                        else stringResource(R.string.nav_add_item)
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.btn_cancel)
                        )
                    }
                }
            )
        },
        bottomBar = {
            Surface(tonalElevation = 2.dp) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(16.dp)
                ) {
                    Button(
                        onClick = { viewModel.saveItem() },
                        enabled = uiState.name.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.btn_save),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
        },
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Barcode Scan Button & Info
            OutlinedButton(
                onClick = onScanBarcodeClick,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.QrCodeScanner, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    if (uiState.barcode.isNullOrBlank()) stringResource(R.string.btn_scan_barcode)
                    else "${stringResource(R.string.label_barcode)}: ${uiState.barcode}"
                )
            }

            when (uiState.barcodeStatus) {
                BarcodeLookupStatus.Loading -> {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                BarcodeLookupStatus.NotFound -> {
                    Text(
                        text = stringResource(R.string.msg_product_not_found),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                BarcodeLookupStatus.Error -> {
                    Text(
                        text = stringResource(R.string.msg_barcode_lookup_failed),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                BarcodeLookupStatus.Idle -> Unit
            }

            // Item Name Field
            OutlinedTextField(
                value = uiState.name,
                onValueChange = { viewModel.onNameChanged(it) },
                label = { Text(stringResource(R.string.label_item_name)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            // Location Dropdown
            ExposedDropdownMenuBox(
                expanded = locationMenuExpanded,
                onExpandedChange = { locationMenuExpanded = !locationMenuExpanded }
            ) {
                OutlinedTextField(
                    value = selectedLocation?.getDisplayName() ?: "",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(stringResource(R.string.label_location)) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = locationMenuExpanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                    shape = RoundedCornerShape(12.dp)
                )

                ExposedDropdownMenu(
                    expanded = locationMenuExpanded,
                    onDismissRequest = { locationMenuExpanded = false }
                ) {
                    uiState.locations.forEach { location ->
                        DropdownMenuItem(
                            text = { Text(location.getDisplayName()) },
                            onClick = {
                                viewModel.onLocationChanged(location.id)
                                locationMenuExpanded = false
                            }
                        )
                    }
                }
            }

            // Quantity Stepper
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.label_quantity),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedIconButton(
                        onClick = { viewModel.onQuantityChanged(uiState.quantity - 1) },
                        enabled = uiState.quantity > 1
                    ) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = stringResource(R.string.btn_decrease_quantity)
                        )
                    }

                    Text(
                        text = uiState.quantity.toString(),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )

                    OutlinedIconButton(
                        onClick = { viewModel.onQuantityChanged(uiState.quantity + 1) }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = stringResource(R.string.btn_increase_quantity)
                        )
                    }
                }
            }

            // Optional Expiration Date Field (tap anywhere on field to open picker)
            val dateFieldInteractionSource = remember { MutableInteractionSource() }
            LaunchedEffect(dateFieldInteractionSource) {
                dateFieldInteractionSource.interactions.collect { interaction ->
                    if (interaction is PressInteraction.Release) {
                        showDatePicker = true
                    }
                }
            }

            OutlinedTextField(
                value = uiState.expiryDate?.let { formatExpiryDate(it) } ?: "",
                onValueChange = {},
                readOnly = true,
                interactionSource = dateFieldInteractionSource,
                label = { Text(stringResource(R.string.label_optional_expiry)) },
                trailingIcon = {
                    Row {
                        if (uiState.expiryDate != null) {
                            IconButton(onClick = { viewModel.onExpiryDateChanged(null) }) {
                                Icon(
                                    Icons.Default.Clear,
                                    contentDescription = stringResource(R.string.btn_clear_expiry)
                                )
                            }
                        }
                        IconButton(onClick = { showDatePicker = true }) {
                            Icon(
                                Icons.Default.CalendarToday,
                                contentDescription = stringResource(R.string.btn_select_expiry)
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            // Date Picker Dialog
            if (showDatePicker) {
                val datePickerState = rememberDatePickerState(
                    initialSelectedDateMillis = uiState.expiryDate ?: System.currentTimeMillis()
                )
                DatePickerDialog(
                    onDismissRequest = { showDatePicker = false },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                viewModel.onExpiryDateChanged(datePickerState.selectedDateMillis)
                                showDatePicker = false
                            }
                        ) {
                            Text(stringResource(R.string.btn_save))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDatePicker = false }) {
                            Text(stringResource(R.string.btn_cancel))
                        }
                    }
                ) {
                    DatePicker(state = datePickerState)
                }
            }
        }
    }
}
