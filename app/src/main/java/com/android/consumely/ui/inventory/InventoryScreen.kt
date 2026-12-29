package com.android.consumely.ui.inventory

import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.consumely.R
import com.android.consumely.data.local.entity.getDisplayName
import com.android.consumely.data.local.model.ItemWithLocation
import kotlinx.coroutines.launch

@Composable
fun InventoryScreen(
    viewModel: InventoryViewModel,
    onEditItemClick: (String) -> Unit,
    onAddItemClick: () -> Unit,
    onScanBarcodeClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val resources = LocalResources.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var sortMenuExpanded by remember { mutableStateOf(false) }

    fun showUndoDeleteSnackbar(itemId: String, itemName: String, previousQuantity: Int) {
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = resources.getString(R.string.msg_item_deleted, itemName),
                actionLabel = resources.getString(R.string.btn_undo),
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.restoreItem(itemId, previousQuantity)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.app_name),
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    IconButton(onClick = onSettingsClick) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = stringResource(R.string.nav_settings)
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SmallFloatingActionButton(
                    onClick = onScanBarcodeClick,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Icon(
                        imageVector = Icons.Default.QrCodeScanner,
                        contentDescription = stringResource(R.string.nav_scanner)
                    )
                }

                FloatingActionButton(
                    onClick = onAddItemClick
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = stringResource(R.string.nav_add_item)
                    )
                }
            }
        },
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            // Search & Sort Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = { viewModel.setSearchQuery(it) },
                    placeholder = { Text(stringResource(R.string.hint_search)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = stringResource(R.string.btn_clear)
                                )
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp)
                )

                Box {
                    IconButton(onClick = { sortMenuExpanded = true }) {
                        Icon(
                            Icons.AutoMirrored.Filled.Sort,
                            contentDescription = stringResource(R.string.sort_by)
                        )
                    }
                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false }
                    ) {
                        SortOptionMenuItem(
                            label = stringResource(R.string.sort_expiry_date),
                            selected = uiState.sortOrder == SortOrder.EXPIRY_DATE,
                            onClick = {
                                viewModel.setSortOrder(SortOrder.EXPIRY_DATE)
                                sortMenuExpanded = false
                            }
                        )
                        SortOptionMenuItem(
                            label = stringResource(R.string.sort_date_added),
                            selected = uiState.sortOrder == SortOrder.DATE_ADDED,
                            onClick = {
                                viewModel.setSortOrder(SortOrder.DATE_ADDED)
                                sortMenuExpanded = false
                            }
                        )
                        SortOptionMenuItem(
                            label = stringResource(R.string.sort_name),
                            selected = uiState.sortOrder == SortOrder.NAME,
                            onClick = {
                                viewModel.setSortOrder(SortOrder.NAME)
                                sortMenuExpanded = false
                            }
                        )
                        SortOptionMenuItem(
                            label = stringResource(R.string.sort_quantity),
                            selected = uiState.sortOrder == SortOrder.QUANTITY,
                            onClick = {
                                viewModel.setSortOrder(SortOrder.QUANTITY)
                                sortMenuExpanded = false
                            }
                        )
                    }
                }
            }

            // Location Filter Chips
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(vertical = 8.dp)
            ) {
                item {
                    FilterChip(
                        selected = uiState.selectedLocationId == null,
                        onClick = { viewModel.selectLocation(null) },
                        label = { Text(stringResource(R.string.location_all)) }
                    )
                }
                items(uiState.locations, key = { it.id }) { location ->
                    FilterChip(
                        selected = uiState.selectedLocationId == location.id,
                        onClick = { viewModel.selectLocation(location.id) },
                        label = { Text(location.getDisplayName()) }
                    )
                }
            }

            // Item List or Empty State
            if (uiState.items.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.msg_no_items),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .imePadding(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    items(uiState.items, key = { it.item.id }) { itemWithLoc ->
                        ItemCard(
                            itemWithLoc = itemWithLoc,
                            yellowThresholdMonths = uiState.yellowThresholdMonths,
                            redThresholdMonths = uiState.redThresholdMonths,
                            onCardClick = { onEditItemClick(itemWithLoc.item.id) },
                            onIncrement = {
                                viewModel.updateQuantity(
                                    itemWithLoc.item.id,
                                    itemWithLoc.item.quantity,
                                    1
                                )
                            },
                            onDecrement = {
                                val currentQty = itemWithLoc.item.quantity
                                viewModel.updateQuantity(itemWithLoc.item.id, currentQty, -1)
                                if (currentQty <= 1) {
                                    showUndoDeleteSnackbar(
                                        itemId = itemWithLoc.item.id,
                                        itemName = itemWithLoc.item.name,
                                        previousQuantity = currentQty
                                    )
                                }
                            },
                            onDelete = {
                                val currentQty = itemWithLoc.item.quantity
                                viewModel.deleteItem(itemWithLoc.item.id)
                                showUndoDeleteSnackbar(
                                    itemId = itemWithLoc.item.id,
                                    itemName = itemWithLoc.item.name,
                                    previousQuantity = currentQty
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SortOptionMenuItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = { Text(label) },
        trailingIcon = if (selected) {
            { Icon(imageVector = Icons.Default.Check, contentDescription = null) }
        } else {
            null
        },
        onClick = onClick
    )
}

@Composable
fun ItemCard(
    itemWithLoc: ItemWithLocation,
    yellowThresholdMonths: Int,
    redThresholdMonths: Int,
    onCardClick: () -> Unit,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onDelete: () -> Unit
) {
    val item = itemWithLoc.item
    val location = itemWithLoc.location

    val statusGroup = remember(item, location, yellowThresholdMonths, redThresholdMonths) {
        calculateItemStatusGroup(
            expiryDate = item.expiryDate,
            dateAdded = item.dateAdded,
            locationType = location.type,
            yellowMonths = yellowThresholdMonths,
            redMonths = redThresholdMonths
        )
    }

    val isDark = isSystemInDarkTheme()
    val cardBgColor = if (isDark) statusGroup.containerColorDark else statusGroup.containerColorLight

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCardClick() },
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = cardBgColor),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Left Column: Item Name, Location & Dates
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = "${location.getDisplayName()} • ${stringResource(R.string.label_date_added)}: ${formatDateAdded(item.dateAdded)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                item.expiryDate?.let { exp ->
                    Text(
                        text = "${stringResource(R.string.label_expiry_date)}: ${formatExpiryDate(exp)}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isExpiryDateExpired(exp)) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Right Row: Quantity Stepper & Delete Button (full M3 48dp touch targets)
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedIconButton(
                    onClick = onDecrement
                ) {
                    Icon(
                        imageVector = Icons.Default.Remove,
                        contentDescription = stringResource(R.string.btn_decrease_quantity),
                        modifier = Modifier.size(18.dp)
                    )
                }

                Text(
                    text = item.quantity.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                OutlinedIconButton(
                    onClick = onIncrement
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = stringResource(R.string.btn_increase_quantity),
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = onDelete
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = stringResource(R.string.btn_delete),
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                    )
                }
            }
        }
    }
}
