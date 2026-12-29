package com.android.consumely

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.android.consumely.ui.addedit.AddEditItemScreen
import com.android.consumely.ui.addedit.AddEditViewModel
import com.android.consumely.ui.inventory.InventoryScreen
import com.android.consumely.ui.inventory.InventoryViewModel
import com.android.consumely.ui.scanner.BarcodeScannerScreen
import com.android.consumely.ui.settings.SettingsScreen
import com.android.consumely.ui.settings.SettingsViewModel
import com.android.consumely.ui.theme.ConsumelyTheme
import com.android.consumely.util.NotificationHelper
import kotlinx.coroutines.launch

private const val KEY_SCANNED_BARCODE = "scanned_barcode"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ConsumelyTheme {
                RequestNotificationPermissionEffect()
                MainAppScreen()
            }
        }
    }
}

@Composable
fun RequestNotificationPermissionEffect() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val launcher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission(),
            onResult = { isGranted ->
                if (isGranted) {
                    scope.launch {
                        NotificationHelper.checkAndNotifyExpiringItems(context)
                    }
                }
            }
        )

        LaunchedEffect(Unit) {
            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}

@Composable
fun MainAppScreen() {
    val navController = rememberNavController()
    val inventoryViewModel: InventoryViewModel = viewModel()

    NavHost(
        navController = navController,
        startDestination = "inventory",
        modifier = Modifier.fillMaxSize()
    ) {
        composable("inventory") {
            InventoryScreen(
                viewModel = inventoryViewModel,
                onEditItemClick = { id ->
                    navController.navigate("add_edit?itemId=${Uri.encode(id)}")
                },
                onAddItemClick = {
                    navController.navigate("add_edit")
                },
                onScanBarcodeClick = {
                    navController.navigate("scanner?returnToAddEdit=false")
                },
                onSettingsClick = {
                    navController.navigate("settings")
                }
            )
        }

        composable(
            route = "add_edit?itemId={itemId}&scannedBarcode={scannedBarcode}",
            arguments = listOf(
                navArgument("itemId") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument("scannedBarcode") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) { backStackEntry ->
            val itemId = backStackEntry.arguments?.getString("itemId")
            val initialScannedBarcode = backStackEntry.arguments?.getString("scannedBarcode")
            val addEditViewModel: AddEditViewModel = viewModel(backStackEntry)

            val returnedBarcode by backStackEntry.savedStateHandle
                .getStateFlow<String?>(KEY_SCANNED_BARCODE, null)
                .collectAsStateWithLifecycle()

            LaunchedEffect(returnedBarcode) {
                val barcode = returnedBarcode
                if (!barcode.isNullOrBlank()) {
                    addEditViewModel.onBarcodeScanned(barcode)
                    backStackEntry.savedStateHandle[KEY_SCANNED_BARCODE] = null
                }
            }

            AddEditItemScreen(
                viewModel = addEditViewModel,
                itemId = itemId,
                scannedBarcode = initialScannedBarcode,
                onNavigateBack = { navController.popBackStack() },
                onScanBarcodeClick = {
                    navController.navigate("scanner?returnToAddEdit=true")
                }
            )
        }

        composable(
            route = "scanner?returnToAddEdit={returnToAddEdit}",
            arguments = listOf(
                navArgument("returnToAddEdit") {
                    type = NavType.BoolType
                    defaultValue = false
                }
            )
        ) { backStackEntry ->
            val returnToAddEdit = backStackEntry.arguments?.getBoolean("returnToAddEdit") ?: false
            BarcodeScannerScreen(
                onBarcodeScanned = { barcode ->
                    if (returnToAddEdit) {
                        navController.previousBackStackEntry
                            ?.savedStateHandle
                            ?.set(KEY_SCANNED_BARCODE, barcode)
                        navController.popBackStack()
                    } else {
                        navController.navigate("add_edit?scannedBarcode=${Uri.encode(barcode)}") {
                            popUpTo("inventory") { inclusive = false }
                        }
                    }
                },
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable("settings") { backStackEntry ->
            val settingsViewModel: SettingsViewModel = viewModel(backStackEntry)
            SettingsScreen(
                viewModel = settingsViewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
