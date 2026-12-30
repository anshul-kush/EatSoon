package com.eatsoon.app.ui.entry

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CenterFocusWeak
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eatsoon.app.data.local.PriceEntryWithProduct
import com.eatsoon.app.data.local.ProductEntity
import com.eatsoon.app.data.preferences.ExpiryInputMode
import com.eatsoon.app.domain.expiry.ExpiryCalculator
import com.eatsoon.app.domain.normalize.ProductNameNormalizer
import com.eatsoon.app.domain.price.FeedbackTone
import com.eatsoon.app.domain.price.PriceAnalytics
import com.eatsoon.app.domain.price.PriceMode
import com.eatsoon.app.ui.DateEntryKind
import com.eatsoon.app.ui.EntrySheetState
import com.eatsoon.app.ui.components.CupertinoDayMonthYearPicker
import com.eatsoon.app.ui.components.CupertinoMonthYearPicker
import com.eatsoon.app.ui.components.FloatingHelpCard
import com.eatsoon.app.ui.components.HelpHint
import com.eatsoon.app.ui.components.iosPressableWithHelp
import com.eatsoon.app.ui.theme.EatSoonTheme
import com.eatsoon.app.ui.theme.iosPressable
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntrySheet(
    state: EntrySheetState,
    expiryInputMode: ExpiryInputMode,
    cameraScannerEnabled: Boolean,
    storageSections: List<String>,
    knownStores: List<String>,
    priceEntries: List<PriceEntryWithProduct>,
    onDismiss: () -> Unit,
    onKeyChange: (String) -> Unit,
    onNameChange: (String) -> Unit,
    onSelectSuggestion: (ProductEntity) -> Unit,
    onDateEntryKindChange: (DateEntryKind) -> Unit,
    onShelfLifeChange: (String) -> Unit,
    onMmYyChange: (String) -> Unit,
    onPickerChange: (year: Int, month: Int) -> Unit,
    onDayPickerChange: (year: Int, month: Int, day: Int) -> Unit,
    onSetExpiryOffsetDays: (Long) -> Unit,
    onToggleExpiryMode: () -> Unit,
    onOpenScanner: () -> Unit,
    onStorageChange: (String) -> Unit,
    onPriceChange: (String) -> Unit,
    onPriceModeChange: (PriceMode) -> Unit,
    onPackSizeChange: (String) -> Unit,
    onPackUnitChange: (String) -> Unit,
    onStoreNameChange: (String) -> Unit,
    onPurchasedDateChange: (String) -> Unit,
    onQtyDecrement: () -> Unit,
    onQtyIncrement: () -> Unit,
    onNotesChange: (String) -> Unit,
    onSave: (addAnother: Boolean) -> Unit,
    onConsumeAll: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = EatSoonTheme.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var localHelpHint by remember { mutableStateOf<HelpHint?>(null) }
    var unitMenuExpanded by remember { mutableStateOf(false) }
    var storeFieldFocused by remember { mutableStateOf(false) }
    val showHelp: (HelpHint) -> Unit = { localHelpHint = it }
    val currentYear = YearMonth.now().year
    val isMfgMode = state.dateEntryKind == DateEntryKind.MFG_PLUS_LIFE
    val activeMmYyText = if (isMfgMode) state.mfgMmYyText else state.mmYyText
    val activePickerYear = if (isMfgMode) state.mfgPickerYear else state.pickerYear
    val activePickerMonth = if (isMfgMode) state.mfgPickerMonth else state.pickerMonth
    val years = remember(currentYear, activePickerYear) {
        val minY = minOf(currentYear - 2, activePickerYear)
        val maxY = maxOf(currentYear + 12, activePickerYear)
        (minY..maxY).toList()
    }

    val computedMfgExpiry: Pair<Int, Int>? = if (isMfgMode) {
        val mfg = if (expiryInputMode == ExpiryInputMode.KEYBOARD) {
            ExpiryCalculator.parseMMYY(state.mfgMmYyText)
        } else {
            state.mfgPickerYear to state.mfgPickerMonth
        }
        val life = state.shelfLifeMonthsText.toIntOrNull()?.takeIf { it > 0 }
        if (mfg != null && life != null) {
            ExpiryCalculator.addMonths(mfg.first, mfg.second, life)
        } else {
            null
        }
    } else {
        null
    }

    val expiryResolvedDate: LocalDate? = if (isMfgMode) {
        computedMfgExpiry?.let { LocalDate.of(it.first, it.second, 1) }
    } else if (expiryInputMode == ExpiryInputMode.KEYBOARD) {
        ExpiryCalculator.parseDDMMYY(state.mmYyText)
    } else {
        ExpiryCalculator.toLocalDate(state.pickerYear, state.pickerMonth, state.pickerDay)
    }
    val isPastDate = expiryResolvedDate != null && expiryResolvedDate.isBefore(LocalDate.now())

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.background,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .size(width = 36.dp, height = 5.dp)
                    .clip(CircleShape)
                    .background(palette.pillStrong)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // iOS sheet header: Cancel / Title / Bold Save
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Cancel",
                    fontSize = 16.sp,
                    color = palette.blue,
                    modifier = Modifier.iosPressable { onDismiss() }
                )
                Text(
                    text = if (state.editId == null) "Add Item" else "Edit Item",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
                Text(
                    text = "Save",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (state.isSaving) palette.textTertiary else palette.blue,
                    modifier = Modifier.iosPressable(enabled = !state.isSaving) { onSave(false) }
                )
            }
            HorizontalDivider(thickness = 0.5.dp, color = palette.divider)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (localHelpHint != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .iosPressable { localHelpHint = null }
                    ) {
                        FloatingHelpCard(hint = localHelpHint!!)
                    }
                }

                if (state.savedFlash != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.greenBg)
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = state.savedFlash,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.greenText
                        )
                    }
                }

                // Product Name + Normalized Autocomplete
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "PRODUCT",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.5.sp,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(start = 6.dp)
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.card)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            if (state.name.isEmpty()) {
                                Text(
                                    text = "e.g. Soybeans, Oats, Whole Milk",
                                    fontSize = 16.sp,
                                    color = palette.textTertiary
                                )
                            }
                            BasicTextField(
                                value = state.name,
                                onValueChange = onNameChange,
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Words
                                ),
                                textStyle = TextStyle(color = palette.textPrimary, fontSize = 16.sp),
                                cursorBrush = SolidColor(palette.blue),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (state.nameError != null) {
                            Text(
                                text = state.nameError,
                                fontSize = 12.sp,
                                color = palette.red,
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
                            )
                        }
                        if (state.suggestions.isNotEmpty()) {
                            state.suggestions.forEach { product ->
                                HorizontalDivider(thickness = 0.5.dp, color = palette.divider)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSelectSuggestion(product) }
                                        .padding(horizontal = 16.dp, vertical = 11.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = product.displayName,
                                        fontSize = 15.sp,
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = "Added ${product.usageCount}×",
                                        fontSize = 12.sp,
                                        color = palette.textSecondary,
                                        style = TextStyle(fontFeatureSettings = "tnum")
                                    )
                                }
                            }
                        }
                    }
                }

                // Editable Unique Key (auto-assigned if left blank; editable for batch/shop references)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "UNIQUE KEY / REFERENCE",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.5.sp,
                            color = palette.textSecondary
                        )
                        Text(
                            text = if (state.editId == null) "Auto if blank" else "Editable",
                            fontSize = 12.sp,
                            color = palette.textTertiary
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.card)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "#",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.blue,
                                modifier = Modifier.padding(end = 6.dp)
                            )
                            Box(modifier = Modifier.weight(1f)) {
                                if (state.itemKey.isEmpty()) {
                                    Text(
                                        text = if (state.suggestedKey.isNotBlank()) {
                                            "Auto: ${state.suggestedKey} (or batch ref)"
                                        } else {
                                            "Auto or batch / shop ref"
                                        },
                                        fontSize = 15.sp,
                                        maxLines = 1,
                                        color = palette.textTertiary
                                    )
                                }
                                BasicTextField(
                                    value = state.itemKey,
                                    onValueChange = onKeyChange,
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        color = palette.textPrimary,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Medium,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    cursorBrush = SolidColor(palette.blue),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        if (state.itemKeyError != null) {
                            Text(
                                text = state.itemKeyError,
                                fontSize = 12.sp,
                                color = palette.red,
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
                            )
                        }
                    }
                }

                // Dual-Mode Expiry Date Input (+ MFG + Shelf Life calculator) & Optional Camera OCR Button
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isMfgMode) "MFG + SHELF LIFE" else "EXPIRY DATE",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.5.sp,
                            color = palette.textSecondary
                        )
                        Text(
                            text = if (isMfgMode) "Stored as 1st of month (DD/MM/YY)" else "Format: DD/MM/YY",
                            fontSize = 12.sp,
                            color = palette.textTertiary
                        )
                    }

                    // Compact iOS segmented switcher: Expiry Date vs MFG + Best Before
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(11.dp))
                            .background(palette.pill)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        listOf(
                            DateEntryKind.EXPIRY to "Expiry Date",
                            DateEntryKind.MFG_PLUS_LIFE to "MFG + Shelf Life"
                        ).forEach { (kind, label) ->
                            val active = state.dateEntryKind == kind
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) palette.card else Color.Transparent)
                                    .iosPressable { onDateEntryKindChange(kind) }
                                    .padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    color = if (active) palette.textPrimary else palette.textSecondary
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.card)
                    ) {
                        if (expiryInputMode == ExpiryInputMode.KEYBOARD) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val tfv = TextFieldValue(
                                    text = activeMmYyText,
                                    selection = TextRange(activeMmYyText.length)
                                )
                                Box(modifier = Modifier.weight(1f)) {
                                    if (activeMmYyText.isEmpty()) {
                                        Text(
                                            text = if (isMfgMode) "MFG MM/YY (e.g. 0127)" else "DD/MM/YY (e.g. 301226)",
                                            fontSize = 16.sp,
                                            color = palette.textTertiary
                                        )
                                    }
                                    BasicTextField(
                                        value = tfv,
                                        onValueChange = { onMmYyChange(it.text) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        textStyle = TextStyle(
                                            color = palette.textPrimary,
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.Medium,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        cursorBrush = SolidColor(palette.blue),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                DateInlineActions(
                                    isKeyboardMode = true,
                                    showScanner = cameraScannerEnabled,
                                    onScan = onOpenScanner,
                                    onToggleMode = onToggleExpiryMode
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isMfgMode) {
                                        "MFG: ${ExpiryCalculator.formatFullMonthShortYear(activePickerYear, activePickerMonth)}"
                                    } else {
                                        "${ExpiryCalculator.formatDayMonthShort(state.pickerYear, state.pickerMonth, state.pickerDay)} ${state.pickerYear}"
                                    },
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.blue,
                                    style = TextStyle(fontFeatureSettings = "tnum")
                                )
                                DateInlineActions(
                                    isKeyboardMode = false,
                                    showScanner = cameraScannerEnabled,
                                    onScan = onOpenScanner,
                                    onToggleMode = onToggleExpiryMode
                                )
                            }
                            if (isMfgMode) {
                                CupertinoMonthYearPicker(
                                    selectedMonth = activePickerMonth,
                                    selectedYear = activePickerYear,
                                    years = years,
                                    onSelectionChanged = onPickerChange,
                                    modifier = Modifier.padding(bottom = 8.dp)
                                )
                            } else {
                                CupertinoDayMonthYearPicker(
                                    selectedDay = state.pickerDay,
                                    selectedMonth = state.pickerMonth,
                                    selectedYear = state.pickerYear,
                                    years = years,
                                    onSelectionChanged = onDayPickerChange,
                                    modifier = Modifier.padding(bottom = 8.dp)
                                )
                            }
                        }

                        if (!isMfgMode) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = palette.divider,
                                modifier = Modifier.padding(start = 16.dp)
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    0L to "Today",
                                    1L to "Tomorrow",
                                    7L to "+7 days",
                                    14L to "+14 days"
                                ).forEach { (offset, label) ->
                                    val target = LocalDate.now().plusDays(offset)
                                    val active = expiryResolvedDate == target
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(if (active) palette.orangeBg else palette.pill)
                                            .iosPressable { onSetExpiryOffsetDays(offset) }
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            softWrap = false,
                                            color = if (active) palette.orangeText else palette.textSecondary
                                        )
                                    }
                                }
                            }
                        }

                        if (isMfgMode) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = palette.divider,
                                modifier = Modifier.padding(start = 16.dp)
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Best before (months)",
                                        fontSize = 15.sp,
                                        color = palette.textPrimary
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(74.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(palette.pill)
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (state.shelfLifeMonthsText.isEmpty()) {
                                            Text("36", fontSize = 15.sp, color = palette.textTertiary)
                                        }
                                        BasicTextField(
                                            value = state.shelfLifeMonthsText,
                                            onValueChange = onShelfLifeChange,
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            textStyle = TextStyle(
                                                color = palette.textPrimary,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                textAlign = TextAlign.Center,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            cursorBrush = SolidColor(palette.blue),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf("6", "12", "18", "24", "36", "60").forEach { preset ->
                                        val selected = state.shelfLifeMonthsText == preset
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(CircleShape)
                                                .background(if (selected) palette.blue else palette.pill)
                                                .iosPressable { onShelfLifeChange(preset) }
                                                .padding(vertical = 6.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "${preset}m",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                softWrap = false,
                                                style = TextStyle(fontFeatureSettings = "tnum"),
                                                color = if (selected) Color.White else palette.textSecondary
                                            )
                                        }
                                    }
                                }

                                if (computedMfgExpiry != null) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(palette.blueBg)
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Calculated expiry",
                                            fontSize = 13.sp,
                                            color = palette.textSecondary
                                        )
                                        Text(
                                            text = "${ExpiryCalculator.formatDDMMYY(computedMfgExpiry.first, computedMfgExpiry.second, 1)} (${ExpiryCalculator.formatFullMonthShortYear(computedMfgExpiry.first, computedMfgExpiry.second)})",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.blue,
                                            style = TextStyle(fontFeatureSettings = "tnum")
                                        )
                                    }
                                }
                            }
                        }

                        if (state.mmYyError != null) {
                            Text(
                                text = state.mmYyError,
                                fontSize = 12.sp,
                                color = palette.red,
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
                            )
                        } else if (isPastDate) {
                            Text(
                                text = "This date is in the past — will appear under Expired.",
                                fontSize = 12.sp,
                                color = palette.orangeText,
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
                            )
                        }
                    }
                }

                // Storage tag & Quantity stepper
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.card)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(text = "Storage", fontSize = 15.sp, color = palette.textPrimary)
                        val options = buildList {
                            add("None")
                            addAll(storageSections)
                            if (state.storageTag.isNotBlank() &&
                                state.storageTag != "None" &&
                                storageSections.none { it.equals(state.storageTag, ignoreCase = true) }
                            ) {
                                add(state.storageTag)
                            }
                        }
                        if (options.size <= 4) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.pill)
                                    .padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                options.forEach { tag ->
                                    val active = state.storageTag == tag
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(if (active) palette.blue else Color.Transparent)
                                            .iosPressable { onStorageChange(tag) }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = tag,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            softWrap = false,
                                            color = if (active) Color.White else palette.textSecondary
                                        )
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                options.forEach { tag ->
                                    val active = state.storageTag == tag
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(if (active) palette.blue else palette.pill)
                                            .iosPressable { onStorageChange(tag) }
                                            .padding(horizontal = 14.dp, vertical = 7.dp)
                                    ) {
                                        Text(
                                            text = tag,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            softWrap = false,
                                            color = if (active) Color.White else palette.textSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = palette.divider,
                        modifier = Modifier.padding(start = 16.dp)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "Quantity", fontSize = 15.sp, color = palette.textPrimary)
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(palette.pill)
                                .padding(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(palette.card)
                                    .iosPressableWithHelp(
                                        enabled = state.quantity > 1,
                                        helpTitle = "Decrease Quantity",
                                        helpMessage = "Subtracts 1 pack (minimum 1).",
                                        onShowHelp = showHelp
                                    ) { onQtyDecrement() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Remove,
                                    contentDescription = "Decrease quantity",
                                    tint = if (state.quantity > 1) palette.textPrimary else palette.textTertiary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = state.quantity.toString(),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary,
                                textAlign = TextAlign.Center,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                modifier = Modifier.width(22.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(palette.card)
                                    .iosPressableWithHelp(
                                        helpTitle = "Increase Quantity",
                                        helpMessage = "Adds 1 identical pack. Used with Per Pack / Total for accurate unit price.",
                                        onShowHelp = showHelp
                                    ) { onQtyIncrement() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Increase quantity",
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // Price & Purchase Details Card
                val normQueryName = ProductNameNormalizer.normalize(state.name)
                val productPriceHistory = remember(priceEntries, normQueryName) {
                    if (normQueryName.isEmpty()) emptyList()
                    else priceEntries.filter { it.normalizedName == normQueryName }
                }
                val liveFeedback = remember(
                    state.priceText, state.priceMode, state.quantity,
                    state.packSizeText, state.packUnit, productPriceHistory, state.editId
                ) {
                    PriceAnalytics.computeLiveFeedback(
                        rawPriceText = state.priceText,
                        priceMode = state.priceMode,
                        quantity = state.quantity,
                        rawPackSizeText = state.packSizeText,
                        packUnit = state.packUnit,
                        previousEntries = productPriceHistory,
                        excludeInventoryItemId = state.editId
                    )
                }
                val currencySymbol = remember { PriceAnalytics.currencySymbol() }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "PRICE & PURCHASE DETAILS",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.5.sp,
                            color = palette.textSecondary
                        )
                        Text(
                            text = "Optional",
                            fontSize = 12.sp,
                            color = palette.textTertiary
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.card)
                    ) {
                        // Price input + Per Pack | Total toggle
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(palette.pill)
                                        .padding(horizontal = 12.dp, vertical = 9.dp)
                                ) {
                                    Text(
                                        text = currencySymbol,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.textSecondary,
                                        modifier = Modifier.padding(end = 5.dp)
                                    )
                                    Box(modifier = Modifier.weight(1f)) {
                                        if (state.priceText.isEmpty()) {
                                            Text("0.00", fontSize = 16.sp, color = palette.textTertiary)
                                        }
                                        BasicTextField(
                                            value = state.priceText,
                                            onValueChange = onPriceChange,
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            textStyle = TextStyle(
                                                color = palette.textPrimary,
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            cursorBrush = SolidColor(palette.blue),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(palette.pill)
                                        .padding(2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    PriceMode.entries.forEach { pm ->
                                        val active = state.priceMode == pm
                                        val helpMsg = if (pm == PriceMode.PER_PACK) {
                                            "Price you entered is for ONE packet. Example: Qty 2 and ₹68 stores ₹68/pack and ₹136 total."
                                        } else {
                                            "Price you entered is for ALL packets combined. Example: Qty 2 and ₹136 divides by 2 and stores ₹68/pack."
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(7.dp))
                                                .background(if (active) palette.segActive else Color.Transparent)
                                                .iosPressableWithHelp(
                                                    helpTitle = pm.label,
                                                    helpMessage = helpMsg,
                                                    onShowHelp = showHelp
                                                ) { onPriceModeChange(pm) }
                                                .padding(horizontal = 9.dp, vertical = 7.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = pm.label,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                softWrap = false,
                                                color = if (active) palette.textPrimary else palette.textSecondary
                                            )
                                        }
                                    }
                                }
                            }

                            if (liveFeedback != null) {
                                if (state.quantity > 1 && liveFeedback.perPackPrice > 0.0) {
                                    Text(
                                        text = "Stores ${ExpiryCalculator.formatPrice(liveFeedback.perPackPrice)}/pack · Total paid ${ExpiryCalculator.formatPrice(liveFeedback.totalPaid)}",
                                        fontSize = 11.sp,
                                        color = palette.textSecondary,
                                        style = TextStyle(fontFeatureSettings = "tnum")
                                    )
                                }
                                val fbBg = when (liveFeedback.tone) {
                                    FeedbackTone.RED -> palette.redBg
                                    FeedbackTone.ORANGE -> palette.orangeBg
                                    FeedbackTone.GREEN -> palette.greenBg
                                    FeedbackTone.NEUTRAL -> palette.pill
                                }
                                val fbFg = when (liveFeedback.tone) {
                                    FeedbackTone.RED -> palette.red
                                    FeedbackTone.ORANGE -> palette.orangeText
                                    FeedbackTone.GREEN -> palette.greenText
                                    FeedbackTone.NEUTRAL -> palette.textSecondary
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(fbBg)
                                        .padding(horizontal = 10.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = liveFeedback.text,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = fbFg,
                                        lineHeight = 16.sp,
                                        style = TextStyle(fontFeatureSettings = "tnum")
                                    )
                                }
                            }
                            if (state.priceError != null) {
                                Text(text = state.priceError, fontSize = 12.sp, color = palette.red)
                            }
                        }

                        HorizontalDivider(thickness = 0.5.dp, color = palette.divider, modifier = Modifier.padding(start = 16.dp))

                        // Pack Size (amount + unit dropdown)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .iosPressableWithHelp(
                                    helpTitle = "Pack Size",
                                    helpMessage = "Weight, volume, or count inside ONE packet (e.g. 500 g, 1 L). Keeps comparisons fair and catches shrinkflation.",
                                    onShowHelp = showHelp
                                ) {}
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = "Pack Size", fontSize = 15.sp, color = palette.textPrimary)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(78.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(palette.pill)
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (state.packSizeText.isEmpty()) {
                                        Text("e.g. 500", fontSize = 13.sp, color = palette.textTertiary)
                                    }
                                    BasicTextField(
                                        value = state.packSizeText,
                                        onValueChange = onPackSizeChange,
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        textStyle = TextStyle(
                                            color = palette.textPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            textAlign = TextAlign.Center,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        cursorBrush = SolidColor(palette.blue),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                Box {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(palette.pill)
                                            .iosPressable { unitMenuExpanded = true }
                                            .padding(horizontal = 11.dp, vertical = 7.dp)
                                    ) {
                                        Text(
                                            text = "${state.packUnit} ▾",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.textPrimary
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = unitMenuExpanded,
                                        onDismissRequest = { unitMenuExpanded = false }
                                    ) {
                                        PriceAnalytics.PACK_UNITS.forEach { u ->
                                            DropdownMenuItem(
                                                text = { Text(u) },
                                                onClick = {
                                                    onPackUnitChange(u)
                                                    unitMenuExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(thickness = 0.5.dp, color = palette.divider, modifier = Modifier.padding(start = 16.dp))

                        // Store Name (text input with live autofill suggestions)
                        val trimmedStore = state.storeName.trim()
                        val storeMatches = remember(knownStores, trimmedStore) {
                            if (trimmedStore.isEmpty()) knownStores.take(5)
                            else knownStores.filter { it.contains(trimmedStore, ignoreCase = true) }.take(5)
                        }
                        val exactStoreMatch = storeMatches.any { it.equals(trimmedStore, ignoreCase = true) }

                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Store",
                                    fontSize = 15.sp,
                                    color = palette.textPrimary,
                                    modifier = Modifier.iosPressableWithHelp(
                                        helpTitle = "Store",
                                        helpMessage = "Type a shop name to filter past stores, or enter a new one. Powers cheapest-store comparison in Prices.",
                                        onShowHelp = showHelp
                                    ) {}
                                )
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(palette.pill)
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        if (state.storeName.isEmpty()) {
                                            Text("Type store name...", fontSize = 14.sp, color = palette.textTertiary)
                                        }
                                        BasicTextField(
                                            value = state.storeName,
                                            onValueChange = onStoreNameChange,
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                            textStyle = TextStyle(
                                                color = palette.textPrimary,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            cursorBrush = SolidColor(palette.blue),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .onFocusChanged { storeFieldFocused = it.isFocused }
                                        )
                                    }
                                    if (state.storeName.isNotEmpty()) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Clear store",
                                            tint = palette.textSecondary,
                                            modifier = Modifier
                                                .size(16.dp)
                                                .iosPressable { onStoreNameChange("") }
                                        )
                                    }
                                }
                            }
                            if (storeFieldFocused && (storeMatches.isNotEmpty() || trimmedStore.isNotEmpty())) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(palette.background.copy(alpha = 0.7f))
                                ) {
                                    storeMatches.forEach { suggestion ->
                                        HorizontalDivider(thickness = 0.5.dp, color = palette.divider)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    onStoreNameChange(suggestion)
                                                    storeFieldFocused = false
                                                }
                                                .padding(horizontal = 16.dp, vertical = 9.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(suggestion, fontSize = 13.sp, color = palette.textPrimary, fontWeight = FontWeight.Medium)
                                            Text("Previous", fontSize = 11.sp, color = palette.textTertiary)
                                        }
                                    }
                                    if (trimmedStore.isNotEmpty() && !exactStoreMatch) {
                                        HorizontalDivider(thickness = 0.5.dp, color = palette.divider)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    onStoreNameChange(trimmedStore)
                                                    storeFieldFocused = false
                                                }
                                                .padding(horizontal = 16.dp, vertical = 9.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("Use \"$trimmedStore\"", fontSize = 13.sp, color = palette.blue, fontWeight = FontWeight.Medium)
                                            Text("New store", fontSize = 11.sp, color = palette.blue)
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(thickness = 0.5.dp, color = palette.divider, modifier = Modifier.padding(start = 16.dp))

                        // Editable Purchased Date (DD/MM/YY)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 11.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Purchased",
                                    fontSize = 15.sp,
                                    color = palette.textPrimary,
                                    modifier = Modifier.iosPressableWithHelp(
                                        helpTitle = "Purchased Date",
                                        helpMessage = "Date you bought this item (DD/MM/YY). Defaults to today so Monthly Spend bars stay accurate.",
                                        onShowHelp = showHelp
                                    ) {}
                                )
                                val pTfv = TextFieldValue(
                                    text = state.purchasedDateText,
                                    selection = TextRange(state.purchasedDateText.length)
                                )
                                BasicTextField(
                                    value = pTfv,
                                    onValueChange = { onPurchasedDateChange(it.text) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    textStyle = TextStyle(
                                        color = palette.blue,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.End,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    cursorBrush = SolidColor(palette.blue),
                                    modifier = Modifier.width(96.dp)
                                )
                            }
                            if (state.purchasedDateError != null) {
                                Text(
                                    text = state.purchasedDateError,
                                    fontSize = 12.sp,
                                    color = palette.red,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }
                    }
                }

                // Optional Notes
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.card)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    if (state.notes.isEmpty()) {
                        Text(
                            text = "Optional note (e.g. Opened, brand)",
                            fontSize = 15.sp,
                            color = palette.textTertiary
                        )
                    }
                    BasicTextField(
                        value = state.notes,
                        onValueChange = onNotesChange,
                        singleLine = true,
                        textStyle = TextStyle(color = palette.textPrimary, fontSize = 15.sp),
                        cursorBrush = SolidColor(palette.blue),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Bottom Primary / Secondary Action
                if (state.editId == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.blueBg)
                        .iosPressableWithHelp(
                            enabled = !state.isSaving,
                            helpTitle = "Save & Add Another",
                            helpMessage = "Saves this item and clears the form (keeping your Store) for fast back-to-back grocery entry.",
                            onShowHelp = showHelp
                        ) { onSave(true) }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                        Text(
                            text = "Save & Add Another",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.blue
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(palette.greenBg)
                                .iosPressable { onConsumeAll() }
                                .padding(vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Consume All & Archive",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.greenText
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(palette.redBg)
                                .iosPressable { onDelete() }
                                .padding(vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Delete Item",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.red
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DateInlineActions(
    isKeyboardMode: Boolean,
    showScanner: Boolean,
    onScan: () -> Unit,
    onToggleMode: () -> Unit
) {
    val palette = EatSoonTheme.palette
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (showScanner) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.pill)
                    .iosPressable { onScan() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.CenterFocusWeak,
                    contentDescription = "Scan expiry date",
                    tint = palette.blue,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(palette.blueBg)
                .iosPressable { onToggleMode() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isKeyboardMode) Icons.Rounded.CalendarMonth else Icons.Rounded.Keyboard,
                contentDescription = "Switch expiry input mode",
                tint = palette.blue,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
