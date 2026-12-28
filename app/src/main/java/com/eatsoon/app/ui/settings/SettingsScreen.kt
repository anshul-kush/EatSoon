package com.eatsoon.app.ui.settings

import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eatsoon.app.BuildConfig
import com.eatsoon.app.data.local.ProductEntity
import com.eatsoon.app.data.preferences.ExpiryInputMode
import com.eatsoon.app.data.preferences.HeaderLayoutMode
import com.eatsoon.app.data.preferences.ThemeMode
import com.eatsoon.app.data.preferences.UserSettings
import com.eatsoon.app.data.updater.UpdateInfo
import com.eatsoon.app.ui.UpdateDialogState
import com.eatsoon.app.ui.components.IosSwitch
import com.eatsoon.app.ui.theme.EatSoonTheme
import com.eatsoon.app.ui.theme.iosPressable
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val dayNames = DayOfWeek.entries.map {
    it.value to it.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
}
private val backupDateFmt = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH)

private fun formatTime12h(hour: Int, minute: Int): String {
    val suffix = if (hour >= 12) "PM" else "AM"
    val h12 = when {
        hour == 0 -> 12
        hour > 12 -> hour - 12
        else -> hour
    }
    return "%d:%02d %s".format(Locale.US, h12, minute, suffix)
}

@Composable
fun SettingsScreen(
    settings: UserSettings,
    products: List<ProductEntity>,
    updateState: UpdateDialogState,
    onToggleDailyAlert: (Boolean) -> Unit,
    onUpdateDailyAlertTime: (hour: Int, minute: Int) -> Unit,
    onToggleWeeklyDigest: (Boolean) -> Unit,
    onUpdateDigestSchedule: (dayOfWeek: Int, hour: Int, minute: Int) -> Unit,
    onToggleSameMonthEscalation: (Boolean) -> Unit,
    onUpdateEscalationDay: (Int) -> Unit,
    onSetExpiryInputMode: (ExpiryInputMode) -> Unit,
    onSetHeaderLayoutMode: (HeaderLayoutMode) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onToggleCameraScanner: (Boolean) -> Unit,
    onAddStorageSection: (String) -> String?,
    onRemoveStorageSection: (String) -> Unit,
    onResetStorageSections: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onStartUpdateDownload: (UpdateInfo) -> Unit,
    onInstallDownloadedUpdate: () -> Unit,
    onDismissUpdateDialog: () -> Unit,
    onRenameProduct: (id: String, newName: String, onResult: (String?) -> Unit) -> Unit,
    onDeleteProduct: (id: String) -> Unit,
    contentPadding: PaddingValues
) {
    val palette = EatSoonTheme.palette
    val context = LocalContext.current

    var showDigestDayDialog by remember { mutableStateOf(false) }
    var showEscalationDayDialog by remember { mutableStateOf(false) }
    var showStorageDialog by remember { mutableStateOf(false) }
    var newSectionName by remember { mutableStateOf("") }
    var sectionError by remember { mutableStateOf<String?>(null) }
    var showCatalogDialog by remember { mutableStateOf(false) }
    var renamingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var deletingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var renameText by remember { mutableStateOf("") }
    var renameError by remember { mutableStateOf<String?>(null) }

    val digestDayName = DayOfWeek.of(settings.weeklyDigestDay).getDisplayName(TextStyle.FULL, Locale.ENGLISH)
    val escalationDayName = DayOfWeek.of(settings.escalationDay).getDisplayName(TextStyle.FULL, Locale.ENGLISH)
    val lastBackupLabel = settings.lastBackupAt?.let {
        runCatching {
            "Last backup: ${Instant.parse(it).atZone(ZoneId.systemDefault()).format(backupDateFmt)}"
        }.getOrNull()
    } ?: "Saved locally via Android Files"

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.background),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 96.dp
        )
    ) {
        item {
            Text(
                text = "Settings",
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.6).sp,
                color = palette.textPrimary,
                modifier = Modifier.padding(bottom = 16.dp)
            )
        }

        // Reminders section
        item {
            SectionHeader("REMINDERS")
            GroupedCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text("Daily 2-Week Alert", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = palette.textPrimary)
                        Text("Morning check for items due in ≤14 days", fontSize = 12.sp, color = palette.textSecondary)
                    }
                    IosSwitch(checked = settings.dailyAlertEnabled, onCheckedChange = onToggleDailyAlert)
                }
                if (settings.dailyAlertEnabled) {
                    InsetDivider()
                    SettingsRow(
                        title = "Daily Alert Time",
                        trailingValue = formatTime12h(settings.dailyAlertHour, settings.dailyAlertMinute),
                        onClick = {
                            TimePickerDialog(
                                context,
                                { _, hourOfDay, minute ->
                                    onUpdateDailyAlertTime(hourOfDay, minute)
                                },
                                settings.dailyAlertHour,
                                settings.dailyAlertMinute,
                                false
                            ).show()
                        }
                    )
                }
                InsetDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text("Weekly Digest", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = palette.textPrimary)
                        Text("Next month items in one alert", fontSize = 12.sp, color = palette.textSecondary)
                    }
                    IosSwitch(checked = settings.weeklyDigestEnabled, onCheckedChange = onToggleWeeklyDigest)
                }
                InsetDivider()
                SettingsRow(
                    title = "Digest Day",
                    trailingValue = digestDayName,
                    onClick = { showDigestDayDialog = true }
                )
                InsetDivider()
                SettingsRow(
                    title = "Reminder Time",
                    trailingValue = formatTime12h(settings.weeklyDigestHour, settings.weeklyDigestMinute),
                    onClick = {
                        TimePickerDialog(
                            context,
                            { _, hourOfDay, minute ->
                                onUpdateDigestSchedule(settings.weeklyDigestDay, hourOfDay, minute)
                            },
                            settings.weeklyDigestHour,
                            settings.weeklyDigestMinute,
                            false
                        ).show()
                    }
                )
                InsetDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text("Same-Month Escalation", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = palette.textPrimary)
                        Text("Second reminder each week until consumed", fontSize = 12.sp, color = palette.textSecondary)
                    }
                    IosSwitch(checked = settings.sameMonthEscalationEnabled, onCheckedChange = onToggleSameMonthEscalation)
                }
                if (settings.sameMonthEscalationEnabled) {
                    InsetDivider()
                    SettingsRow(
                        title = "Escalation Day",
                        trailingValue = escalationDayName,
                        onClick = { showEscalationDayDialog = true }
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }

        // Interface & Input preferences
        item {
            SectionHeader("DISPLAY & INPUT")
            GroupedCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Appearance", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = palette.textPrimary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.pill)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            val selected = settings.themeMode == mode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (selected) palette.segActive else Color.Transparent)
                                    .iosPressable { onSetThemeMode(mode) }
                                    .padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = mode.label,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    color = if (selected) palette.textPrimary else palette.textSecondary
                                )
                            }
                        }
                    }
                }
                InsetDivider()
                SettingsRow(
                    title = "Dashboard Header",
                    trailingValue = if (settings.headerLayoutMode == HeaderLayoutMode.GRID) "2×2 Grid" else "Segmented",
                    onClick = {
                        val next = if (settings.headerLayoutMode == HeaderLayoutMode.GRID) {
                            HeaderLayoutMode.SEGMENTED
                        } else {
                            HeaderLayoutMode.GRID
                        }
                        onSetHeaderLayoutMode(next)
                    }
                )
                InsetDivider()
                SettingsRow(
                    title = "Expiry Entry Mode",
                    trailingValue = if (settings.expiryInputMode == ExpiryInputMode.KEYBOARD) "DD/MM/YY Keys" else "Wheel Picker",
                    onClick = {
                        val next = if (settings.expiryInputMode == ExpiryInputMode.KEYBOARD) {
                            ExpiryInputMode.PICKER
                        } else {
                            ExpiryInputMode.KEYBOARD
                        }
                        onSetExpiryInputMode(next)
                    }
                )
                InsetDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text("Camera Date Scanner", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = palette.textPrimary)
                        Text("Show OCR scan button when adding items", fontSize = 12.sp, color = palette.textSecondary)
                    }
                    IosSwitch(checked = settings.cameraScannerEnabled, onCheckedChange = onToggleCameraScanner)
                }
                InsetDivider()
                SettingsRow(
                    title = "Storage Sections",
                    trailingValue = "${settings.storageSections.size} sections",
                    onClick = {
                        newSectionName = ""
                        sectionError = null
                        showStorageDialog = true
                    }
                )
                InsetDivider()
                SettingsRow(
                    title = "Product Catalog",
                    trailingValue = "${products.size} saved",
                    onClick = { showCatalogDialog = true }
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
        }

        // Backup section
        item {
            SectionHeader("DATA & BACKUP")
            GroupedCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onExportBackup() }
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Export Backup (.json)", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = palette.blue)
                        Text(lastBackupLabel, fontSize = 12.sp, color = palette.textSecondary)
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = palette.textTertiary)
                }
                InsetDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onImportBackup() }
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Import Backup (.json)", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = palette.textPrimary)
                        Text("Merge or Replace existing pantry", fontSize = 12.sp, color = palette.textSecondary)
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = palette.textTertiary)
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }

        // Updates section (GitHub Releases in-place update preserving local data)
        item {
            SectionHeader("APP UPDATES")
            GroupedCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onCheckForUpdates() }
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Check for Updates", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = palette.blue)
                        Text("Current: v${BuildConfig.VERSION_NAME} · Preserves local data", fontSize = 12.sp, color = palette.textSecondary)
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = palette.textTertiary)
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }

        // Privacy info footer
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.card)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("Local-First & Private", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                Text(
                    "All pantry data stays locally on your device with zero accounts or cloud sync. Camera OCR runs on-device via bundled Google ML Kit. Network access is only used when you tap Check for Updates.",
                    fontSize = 12.sp,
                    color = palette.textSecondary,
                    lineHeight = 17.sp
                )
            }
        }
    }

    if (showDigestDayDialog) {
        DayPickerDialog(
            title = "Weekly Digest Day",
            selectedDay = settings.weeklyDigestDay,
            onSelect = {
                onUpdateDigestSchedule(it, settings.weeklyDigestHour, settings.weeklyDigestMinute)
                showDigestDayDialog = false
            },
            onDismiss = { showDigestDayDialog = false }
        )
    }

    if (showEscalationDayDialog) {
        DayPickerDialog(
            title = "Same-Month Escalation Day",
            selectedDay = settings.escalationDay,
            onSelect = {
                onUpdateEscalationDay(it)
                showEscalationDayDialog = false
            },
            onDismiss = { showEscalationDayDialog = false }
        )
    }

    when (val u = updateState) {
        UpdateDialogState.Hidden -> Unit
        UpdateDialogState.Checking -> {
            AlertDialog(
                onDismissRequest = onDismissUpdateDialog,
                containerColor = palette.card,
                title = { Text("Checking GitHub...", color = palette.textPrimary) },
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = palette.blue, modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                        Text("Looking for the latest PantryPing release.", color = palette.textSecondary, fontSize = 14.sp)
                    }
                },
                confirmButton = {
                    TextButton(onClick = onDismissUpdateDialog) { Text("Cancel", color = palette.textSecondary) }
                }
            )
        }
        is UpdateDialogState.UpToDate -> {
            AlertDialog(
                onDismissRequest = onDismissUpdateDialog,
                containerColor = palette.card,
                title = { Text("You're up to date", color = palette.textPrimary) },
                text = { Text("PantryPing v${u.currentVersion} is the latest release on GitHub.", color = palette.textSecondary, fontSize = 14.sp) },
                confirmButton = {
                    TextButton(onClick = onDismissUpdateDialog) { Text("OK", color = palette.blue) }
                }
            )
        }
        is UpdateDialogState.Available -> {
            val sizeMb = "%.1f MB".format(Locale.US, u.info.apkSizeBytes / (1024.0 * 1024.0))
            AlertDialog(
                onDismissRequest = onDismissUpdateDialog,
                containerColor = palette.card,
                title = { Text("Update Available: ${u.info.tagName}", color = palette.textPrimary) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "${u.info.title} ($sizeMb)",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        if (u.info.releaseNotes.isNotBlank()) {
                            Text(
                                u.info.releaseNotes.take(360),
                                fontSize = 12.sp,
                                color = palette.textSecondary,
                                lineHeight = 16.sp
                            )
                        }
                        Text(
                            "Installs in-place and preserves all pantry items, keys, and settings.",
                            fontSize = 12.sp,
                            color = palette.greenText
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismissUpdateDialog) { Text("Later", color = palette.textSecondary) }
                },
                confirmButton = {
                    TextButton(onClick = { onStartUpdateDownload(u.info) }) {
                        Text("Download & Update", color = palette.blue, fontWeight = FontWeight.SemiBold)
                    }
                }
            )
        }
        is UpdateDialogState.Downloading -> {
            val pct = (u.progress * 100).toInt()
            AlertDialog(
                onDismissRequest = {},
                containerColor = palette.card,
                title = { Text("Downloading ${u.info.tagName}…", color = palette.textPrimary) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        LinearProgressIndicator(
                            progress = { u.progress },
                            color = palette.blue,
                            trackColor = palette.pill,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("$pct% complete", fontSize = 13.sp, color = palette.textSecondary)
                    }
                },
                confirmButton = {}
            )
        }
        is UpdateDialogState.ReadyToInstall -> {
            AlertDialog(
                onDismissRequest = onDismissUpdateDialog,
                containerColor = palette.card,
                title = { Text("Ready to Install", color = palette.textPrimary) },
                text = {
                    Text(
                        if (u.needsPermission) {
                            "Allow PantryPing to install unknown apps in Android settings, then tap Install to upgrade while keeping all your data."
                        } else {
                            "Tap Install to launch the Android updater. Your existing pantry data and keys will be preserved."
                        },
                        color = palette.textSecondary,
                        fontSize = 14.sp
                    )
                },
                dismissButton = {
                    TextButton(onClick = onDismissUpdateDialog) { Text("Close", color = palette.textSecondary) }
                },
                confirmButton = {
                    TextButton(onClick = onInstallDownloadedUpdate) {
                        Text(if (u.needsPermission) "Grant & Install" else "Install", color = palette.blue, fontWeight = FontWeight.SemiBold)
                    }
                }
            )
        }
        is UpdateDialogState.Error -> {
            AlertDialog(
                onDismissRequest = onDismissUpdateDialog,
                containerColor = palette.card,
                title = { Text("Update Check Failed", color = palette.textPrimary) },
                text = { Text(u.message, color = palette.textSecondary, fontSize = 14.sp) },
                confirmButton = {
                    TextButton(onClick = onDismissUpdateDialog) { Text("OK", color = palette.blue) }
                }
            )
        }
    }

    if (showStorageDialog) {
        AlertDialog(
            onDismissRequest = { showStorageDialog = false },
            containerColor = palette.card,
            title = { Text("Storage Sections", color = palette.textPrimary) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        "Add custom sections like Toiletries, Medicine, or Cleaning.",
                        fontSize = 12.sp,
                        color = palette.textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newSectionName,
                            onValueChange = {
                                newSectionName = it
                                sectionError = null
                            },
                            singleLine = true,
                            placeholder = { Text("e.g. Toiletries") },
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.blue)
                                .iosPressable {
                                    val err = onAddStorageSection(newSectionName)
                                    if (err != null) {
                                        sectionError = err
                                    } else {
                                        newSectionName = ""
                                        sectionError = null
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Add", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (sectionError != null) {
                        Text(sectionError!!, color = palette.red, fontSize = 12.sp)
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = palette.divider)
                    settings.storageSections.forEach { sec ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(sec, fontSize = 15.sp, color = palette.textPrimary)
                            if (settings.storageSections.size > 1) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .iosPressable { onRemoveStorageSection(sec) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Remove $sec",
                                        tint = palette.red,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        "Removing a section hides its pill and updates existing items to None.",
                        fontSize = 11.sp,
                        color = palette.textTertiary
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { onResetStorageSections() }) {
                    Text("Reset Defaults", color = palette.textSecondary)
                }
            },
            confirmButton = {
                TextButton(onClick = { showStorageDialog = false }) {
                    Text("Done", color = palette.blue, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    if (showCatalogDialog) {
        AlertDialog(
            onDismissRequest = { showCatalogDialog = false },
            containerColor = palette.card,
            title = { Text("Product Catalog", color = palette.textPrimary) },
            text = {
                if (products.isEmpty()) {
                    Text("No saved product names yet.", color = palette.textSecondary)
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        products.forEach { p ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(p.displayName, fontSize = 15.sp, color = palette.textPrimary)
                                    Text("Added ${p.usageCount}×", fontSize = 12.sp, color = palette.textSecondary)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .iosPressable {
                                                renamingProduct = p
                                                renameText = p.displayName
                                                renameError = null
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Rename", tint = palette.blue, modifier = Modifier.size(18.dp))
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .iosPressable { deletingProduct = p },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = palette.red, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCatalogDialog = false }) {
                    Text("Done", color = palette.blue)
                }
            }
        )
    }

    renamingProduct?.let { product ->
        AlertDialog(
            onDismissRequest = { renamingProduct = null },
            containerColor = palette.card,
            title = { Text("Rename Product", color = palette.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = renameText,
                        onValueChange = {
                            renameText = it
                            renameError = null
                        },
                        singleLine = true,
                        label = { Text("Name") }
                    )
                    if (renameError != null) {
                        Text(renameError!!, color = palette.red, fontSize = 12.sp)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingProduct = null }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onRenameProduct(product.id, renameText) { err ->
                        if (err != null) {
                            renameError = err
                        } else {
                            renamingProduct = null
                        }
                    }
                }) {
                    Text("Save", color = palette.blue)
                }
            }
        )
    }

    deletingProduct?.let { product ->
        AlertDialog(
            onDismissRequest = { deletingProduct = null },
            containerColor = palette.card,
            title = { Text("Delete \"${product.displayName}\"?", color = palette.textPrimary) },
            text = {
                Text(
                    "Deleting this product from the catalog will also permanently delete all active items and history entries linked to it.",
                    color = palette.textSecondary,
                    fontSize = 14.sp
                )
            },
            dismissButton = {
                TextButton(onClick = { deletingProduct = null }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteProduct(product.id)
                    deletingProduct = null
                }) {
                    Text("Delete", color = palette.red, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.5.sp,
        color = EatSoonTheme.palette.textSecondary,
        modifier = Modifier.padding(start = 6.dp, bottom = 6.dp)
    )
}

@Composable
private fun GroupedCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(EatSoonTheme.palette.card)
    ) {
        content()
    }
}

@Composable
private fun InsetDivider() {
    HorizontalDivider(
        thickness = 0.5.dp,
        color = EatSoonTheme.palette.divider,
        modifier = Modifier.padding(start = 16.dp)
    )
}

@Composable
private fun SettingsRow(
    title: String,
    trailingValue: String,
    onClick: () -> Unit
) {
    val palette = EatSoonTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = title, fontSize = 15.sp, color = palette.textPrimary)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = trailingValue, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = palette.blue)
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = palette.textTertiary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun DayPickerDialog(
    title: String,
    selectedDay: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = EatSoonTheme.palette
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.card,
        title = { Text(title, color = palette.textPrimary) },
        text = {
            Column {
                dayNames.forEach { (iso, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelect(iso) }
                            .padding(vertical = 10.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(label, fontSize = 15.sp, color = palette.textPrimary)
                        if (iso == selectedDay) {
                            Text("Selected", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = palette.blue)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.blue)
            }
        }
    )
}
