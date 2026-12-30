package com.eatsoon.app

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.eatsoon.app.data.backup.ImportMode
import com.eatsoon.app.data.preferences.ThemeMode
import com.eatsoon.app.notifications.NotificationHelper
import com.eatsoon.app.ui.MainNavDestination
import com.eatsoon.app.ui.MainViewModel
import com.eatsoon.app.ui.components.FloatingHelpCard
import com.eatsoon.app.ui.components.FloatingUndoPill
import com.eatsoon.app.ui.components.HelpHint
import com.eatsoon.app.ui.components.iosPressableWithHelp
import com.eatsoon.app.ui.dashboard.PantryScreen
import com.eatsoon.app.ui.entry.EntrySheet
import com.eatsoon.app.ui.history.HistoryScreen
import com.eatsoon.app.ui.prices.PricesScreen
import com.eatsoon.app.ui.scanner.ScannerOverlay
import com.eatsoon.app.ui.settings.SettingsScreen
import com.eatsoon.app.ui.theme.EatSoonTheme
import com.eatsoon.app.ui.theme.iosPressable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleNotificationIntent(intent)

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val useDark = when (settings.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            LaunchedEffect(useDark) {
                val barStyle = if (useDark) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }
            EatSoonTheme(darkTheme = useDark) {
                EatSoonRoot(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshUpdatePermissionState()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        val target = intent?.getStringExtra(NotificationHelper.EXTRA_TARGET_BUCKET)
        if (target != null) {
            viewModel.openFromNotification(target)
        }
    }
}

@Composable
private fun EatSoonRoot(viewModel: MainViewModel) {
    val palette = EatSoonTheme.palette
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val activeItems by viewModel.activeItems.collectAsStateWithLifecycle()
    val historyItems by viewModel.historyItems.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val priceEntries by viewModel.priceEntries.collectAsStateWithLifecycle()
    val knownStores by viewModel.knownStores.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val currentNav by viewModel.currentNav.collectAsStateWithLifecycle()
    val pricePeriod by viewModel.pricePeriod.collectAsStateWithLifecycle()
    val priceSort by viewModel.priceSort.collectAsStateWithLifecycle()
    val helpHint by viewModel.helpHint.collectAsStateWithLifecycle()
    val selectedBucket by viewModel.selectedBucket.collectAsStateWithLifecycle()
    val storageFilter by viewModel.storageFilter.collectAsStateWithLifecycle()
    val entrySheet by viewModel.entrySheet.collectAsStateWithLifecycle()
    val isScannerOpen by viewModel.isScannerOpen.collectAsStateWithLifecycle()
    val undoAction by viewModel.undoAction.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()

    var pendingImportJson by remember { mutableStateOf<String?>(null) }

    // Android 13+ notification permission request when user has reminders enabled
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationHelper.hasNotificationPermission(context)
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // SAF JSON Export
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = viewModel.exportBackupJson()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(json.toByteArray(Charsets.UTF_8))
                        }
                    }
                }.onSuccess {
                    viewModel.showBanner("Backup exported successfully")
                }.onFailure {
                    viewModel.showBanner("Export failed: ${it.message}")
                }
            }
        }
    }

    // SAF JSON Import
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val raw = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    }.getOrNull()
                }
                if (raw.isNullOrBlank()) {
                    viewModel.showBanner("Could not read selected file")
                } else {
                    pendingImportJson = raw
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = palette.background,
            contentWindowInsets = WindowInsets.systemBars
        ) { innerPadding ->
            when (currentNav) {
                MainNavDestination.PANTRY -> PantryScreen(
                    items = activeItems,
                    priceEntries = priceEntries,
                    selectedBucket = selectedBucket,
                    storageFilter = storageFilter,
                    storageSections = settings.storageSections,
                    headerLayoutMode = settings.headerLayoutMode,
                    onSelectBucket = viewModel::selectBucket,
                    onSelectStorageFilter = viewModel::selectStorageFilter,
                    onConsumeOne = viewModel::consumeOne,
                    onEditItem = viewModel::openEditSheet,
                    onShowHelp = viewModel::showHelp,
                    contentPadding = innerPadding
                )
                MainNavDestination.PRICES -> PricesScreen(
                    priceEntries = priceEntries,
                    period = pricePeriod,
                    sort = priceSort,
                    onSelectPeriod = viewModel::selectPricePeriod,
                    onSelectSort = viewModel::selectPriceSort,
                    onShowHelp = viewModel::showHelp,
                    contentPadding = innerPadding
                )
                MainNavDestination.HISTORY -> HistoryScreen(
                    items = historyItems,
                    onAddAgain = { item ->
                        viewModel.openAddSheet(
                            prefillName = item.displayName,
                            prefillStorage = item.storageTag
                        )
                    },
                    contentPadding = innerPadding
                )
                MainNavDestination.SETTINGS -> SettingsScreen(
                    settings = settings,
                    products = products,
                    updateState = updateState,
                    onToggleDailyAlert = viewModel::toggleDailyAlert,
                    onUpdateDailyAlertTime = viewModel::updateDailyAlertTime,
                    onToggleWeeklyDigest = viewModel::toggleWeeklyDigest,
                    onUpdateDigestSchedule = viewModel::updateWeeklyDigestSchedule,
                    onToggleSameMonthEscalation = viewModel::toggleSameMonthEscalation,
                    onUpdateEscalationDay = viewModel::updateEscalationDay,
                    onSetExpiryInputMode = viewModel::setPreferredExpiryInputMode,
                    onSetHeaderLayoutMode = viewModel::setHeaderLayoutMode,
                    onSetThemeMode = viewModel::setThemeMode,
                    onToggleCameraScanner = viewModel::setCameraScannerEnabled,
                    onAddStorageSection = viewModel::addStorageSection,
                    onRemoveStorageSection = viewModel::removeStorageSection,
                    onResetStorageSections = viewModel::resetStorageSections,
                    onExportBackup = {
                        exportLauncher.launch("pantryping_backup_${LocalDate.now()}.json")
                    },
                    onImportBackup = {
                        importLauncher.launch(arrayOf("application/json", "text/plain"))
                    },
                    onCheckForUpdates = viewModel::checkForUpdates,
                    onStartUpdateDownload = viewModel::startUpdateDownload,
                    onInstallDownloadedUpdate = viewModel::installDownloadedUpdate,
                    onDismissUpdateDialog = viewModel::dismissUpdateDialog,
                    onRenameProduct = viewModel::renameProduct,
                    onDeleteProduct = viewModel::deleteProduct,
                    contentPadding = innerPadding
                )
            }
        }

        // Floating Undo / Status Pill
        AnimatedVisibility(
            visible = undoAction != null,
            enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 84.dp, start = 16.dp, end = 16.dp)
        ) {
            undoAction?.let { action ->
                FloatingUndoPill(
                    message = action.message,
                    onUndo = viewModel::undoLastAction
                )
            }
        }

        AnimatedVisibility(
            visible = undoAction == null && bannerMessage != null,
            enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 84.dp, start = 16.dp, end = 16.dp)
        ) {
            bannerMessage?.let { msg ->
                Box(
                    modifier = Modifier
                        .shadow(8.dp, CircleShape)
                        .clip(CircleShape)
                        .background(palette.toastBg)
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    Text(text = msg, color = palette.toastText, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
        }

        // Floating Long-Press Help Popover
        AnimatedVisibility(
            visible = helpHint != null,
            enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 84.dp, start = 16.dp, end = 16.dp)
        ) {
            helpHint?.let { hint ->
                Box(modifier = Modifier.iosPressable { viewModel.dismissHelp() }) {
                    FloatingHelpCard(hint = hint)
                }
            }
        }

        // Translucent iOS-style 4-Tab Bottom Bar (+ Add button visible ONLY on Pantry)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(palette.barSurface)
                .navigationBarsPadding()
        ) {
            HorizontalDivider(thickness = 0.5.dp, color = palette.divider)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BottomTabItem(
                    label = "Pantry",
                    icon = Icons.Rounded.Kitchen,
                    selected = currentNav == MainNavDestination.PANTRY,
                    helpMessage = "Active items grouped into Expired, This Month, Next Month, and Safe.",
                    onShowHelp = viewModel::showHelp,
                    onClick = { viewModel.selectNav(MainNavDestination.PANTRY) },
                    modifier = Modifier.weight(1f)
                )
                BottomTabItem(
                    label = "Prices",
                    icon = Icons.Rounded.ShowChart,
                    selected = currentNav == MainNavDestination.PRICES,
                    helpMessage = "Tracks grocery spend, personal inflation, shrinkflation, and cheapest store per item.",
                    onShowHelp = viewModel::showHelp,
                    onClick = { viewModel.selectNav(MainNavDestination.PRICES) },
                    modifier = Modifier.weight(1f)
                )
                BottomTabItem(
                    label = "History",
                    icon = Icons.Rounded.History,
                    selected = currentNav == MainNavDestination.HISTORY,
                    helpMessage = "Consumed items for one-tap restocking. Price history stays saved.",
                    onShowHelp = viewModel::showHelp,
                    onClick = { viewModel.selectNav(MainNavDestination.HISTORY) },
                    modifier = Modifier.weight(1f)
                )
                BottomTabItem(
                    label = "Settings",
                    icon = Icons.Rounded.Settings,
                    selected = currentNav == MainNavDestination.SETTINGS,
                    helpMessage = "Customize reminders, Light/Dark theme, Camera OCR, Storage Sections, and JSON backups.",
                    onShowHelp = viewModel::showHelp,
                    onClick = { viewModel.selectNav(MainNavDestination.SETTINGS) },
                    modifier = Modifier.weight(1f)
                )
                if (currentNav == MainNavDestination.PANTRY) {
                    Box(
                        modifier = Modifier
                            .padding(start = 4.dp, end = 4.dp)
                            .size(44.dp)
                            .shadow(6.dp, CircleShape)
                            .clip(CircleShape)
                            .background(palette.blue)
                            .iosPressableWithHelp(
                                scaleDown = 0.92f,
                                helpTitle = "Add Item (+)",
                                helpMessage = "Opens Add Item to log expiry date, storage, quantity, and optional price. Visible only on Pantry.",
                                onShowHelp = viewModel::showHelp
                            ) { viewModel.openAddSheet() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add Item",
                            tint = Color.White,
                            modifier = Modifier.size(25.dp)
                        )
                    }
                }
            }
        }

        // Add / Edit Modal Sheet
        if (entrySheet.isOpen) {
            EntrySheet(
                state = entrySheet,
                expiryInputMode = settings.expiryInputMode,
                cameraScannerEnabled = settings.cameraScannerEnabled,
                storageSections = settings.storageSections,
                knownStores = knownStores,
                priceEntries = priceEntries,
                onDismiss = viewModel::closeEntrySheet,
                onKeyChange = viewModel::updateEntryKey,
                onNameChange = viewModel::updateEntryName,
                onSelectSuggestion = viewModel::applySuggestion,
                onDateEntryKindChange = viewModel::updateDateEntryKind,
                onShelfLifeChange = viewModel::updateShelfLifeMonths,
                onMmYyChange = viewModel::updateEntryMmYy,
                onPickerChange = viewModel::updateEntryPicker,
                onDayPickerChange = viewModel::updateEntryDayPicker,
                onSetExpiryOffsetDays = viewModel::setExpiryOffsetDays,
                onToggleExpiryMode = viewModel::toggleExpiryInputMode,
                onOpenScanner = viewModel::openScanner,
                onStorageChange = viewModel::updateEntryStorage,
                onPriceChange = viewModel::updateEntryPrice,
                onPriceModeChange = viewModel::updatePriceMode,
                onPackSizeChange = viewModel::updatePackSize,
                onPackUnitChange = viewModel::updatePackUnit,
                onStoreNameChange = viewModel::updateStoreName,
                onPurchasedDateChange = viewModel::updatePurchasedDate,
                onQtyDecrement = viewModel::decrementEntryQty,
                onQtyIncrement = viewModel::incrementEntryQty,
                onNotesChange = viewModel::updateEntryNotes,
                onSave = viewModel::saveEntry,
                onConsumeAll = {
                    entrySheet.editId?.let { viewModel.consumeAll(it, entrySheet.name) }
                },
                onDelete = {
                    entrySheet.editId?.let { viewModel.deleteItem(it) }
                }
            )
        }

        // On-Device CameraX + ML Kit OCR Overlay
        if (isScannerOpen) {
            ScannerOverlay(
                onDateSelected = viewModel::applyScannedDate,
                onClose = viewModel::closeScanner
            )
        }

        // Import Merge vs Replace dialog
        pendingImportJson?.let { rawJson ->
            AlertDialog(
                onDismissRequest = { pendingImportJson = null },
                containerColor = palette.card,
                title = { Text("Import Backup", color = palette.textPrimary) },
                text = {
                    Text(
                        "Choose whether to merge this backup with your current pantry or replace everything.",
                        color = palette.textSecondary,
                        fontSize = 14.sp
                    )
                },
                dismissButton = {
                    TextButton(onClick = {
                        viewModel.importBackupJson(rawJson, ImportMode.REPLACE)
                        pendingImportJson = null
                    }) {
                        Text("Replace All", color = palette.red)
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        viewModel.importBackupJson(rawJson, ImportMode.MERGE)
                        pendingImportJson = null
                    }) {
                        Text("Merge", color = palette.blue, fontWeight = FontWeight.SemiBold)
                    }
                }
            )
        }
    }
}

@Composable
private fun BottomTabItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    helpMessage: String,
    onShowHelp: (HelpHint) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = EatSoonTheme.palette
    val tint = if (selected) palette.blue else palette.textSecondary
    Column(
        modifier = modifier
            .iosPressableWithHelp(
                scaleDown = 0.94f,
                helpTitle = label,
                helpMessage = helpMessage,
                onShowHelp = onShowHelp,
                onClick = onClick
            )
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            color = tint
        )
    }
}
