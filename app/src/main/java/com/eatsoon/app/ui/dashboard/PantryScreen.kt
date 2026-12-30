package com.eatsoon.app.ui.dashboard

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import com.eatsoon.app.data.local.InventoryItemWithProduct
import com.eatsoon.app.data.local.PriceEntryWithProduct
import com.eatsoon.app.data.preferences.HeaderLayoutMode
import com.eatsoon.app.domain.expiry.ExpiryBucket
import com.eatsoon.app.domain.expiry.ExpiryCalculator
import com.eatsoon.app.domain.price.FeedbackTone
import com.eatsoon.app.domain.price.PriceAnalytics
import com.eatsoon.app.domain.price.TrendChip
import com.eatsoon.app.ui.components.HelpHint
import com.eatsoon.app.ui.components.iosPressableWithHelp
import com.eatsoon.app.ui.theme.EatSoonTheme
import com.eatsoon.app.ui.theme.iosPressable
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale

private fun bucketIcon(bucket: ExpiryBucket): ImageVector = when (bucket) {
    ExpiryBucket.EXPIRED -> Icons.Rounded.WarningAmber
    ExpiryBucket.THIS_MONTH -> Icons.Rounded.LocalFireDepartment
    ExpiryBucket.NEXT_MONTH -> Icons.Rounded.CalendarMonth
    ExpiryBucket.SAFE -> Icons.Rounded.Shield
}

private fun bucketEmptyCopy(bucket: ExpiryBucket): String = when (bucket) {
    ExpiryBucket.EXPIRED -> "Nothing expired. Great job!"
    ExpiryBucket.THIS_MONTH -> "Nothing expiring this month."
    ExpiryBucket.NEXT_MONTH -> "No weekly reminder items yet."
    ExpiryBucket.SAFE -> "No long-term pantry items added."
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantryScreen(
    items: List<InventoryItemWithProduct>,
    priceEntries: List<PriceEntryWithProduct>,
    selectedBucket: ExpiryBucket,
    storageFilter: String,
    storageSections: List<String>,
    headerLayoutMode: HeaderLayoutMode,
    onSelectBucket: (ExpiryBucket) -> Unit,
    onSelectStorageFilter: (String) -> Unit,
    onConsumeOne: (InventoryItemWithProduct) -> Unit,
    onEditItem: (InventoryItemWithProduct) -> Unit,
    onShowHelp: (HelpHint) -> Unit,
    contentPadding: PaddingValues
) {
    val palette = EatSoonTheme.palette
    val today = LocalDate.now()
    val now = YearMonth.from(today)
    val nowLabel = remember(now) {
        "${now.month.getDisplayName(JavaTextStyle.SHORT, Locale.ENGLISH)} ${now.year}"
    }
    var searchQuery by remember { mutableStateOf("") }
    var pendingSwipeConsume by remember { mutableStateOf<InventoryItemWithProduct?>(null) }

    val entriesByProduct = remember(priceEntries) { priceEntries.groupBy { it.productId } }
    val entryByItemId = remember(priceEntries) {
        priceEntries.filter { it.inventoryItemId != null }.associateBy { it.inventoryItemId!! }
    }

    val counts = remember(items, today) {
        val map = mutableMapOf(
            ExpiryBucket.EXPIRED to 0,
            ExpiryBucket.THIS_MONTH to 0,
            ExpiryBucket.NEXT_MONTH to 0,
            ExpiryBucket.SAFE to 0
        )
        items.forEach {
            val b = ExpiryCalculator.classify(it.expiryYear, it.expiryMonth, it.expiryDay, today)
            map[b] = (map[b] ?: 0) + 1
        }
        map
    }

    val filtered = remember(items, selectedBucket, storageFilter, searchQuery, today) {
        val trimmed = searchQuery.trim().lowercase()
        items.filter { item ->
            val matchesBucket = if (trimmed.isNotEmpty()) {
                true // Global search across all buckets when typing
            } else {
                ExpiryCalculator.classify(item.expiryYear, item.expiryMonth, item.expiryDay, today) == selectedBucket
            }
            val matchesStorage = storageFilter == "All" ||
                (item.storageTag?.equals(storageFilter, ignoreCase = true) == true)
            val storeHit = entryByItemId[item.id]?.storeName?.lowercase()?.contains(trimmed) == true
            val matchesSearch = trimmed.isEmpty() ||
                item.displayName.lowercase().contains(trimmed) ||
                item.itemKey.lowercase().contains(trimmed) ||
                storeHit ||
                item.notes.lowercase().contains(trimmed)
            matchesBucket && matchesStorage && matchesSearch
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 96.dp
        )
    ) {
        // Large iOS Title + Month pill
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = "PantryPing",
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp,
                    color = palette.textPrimary
                )
                Text(
                    text = nowLabel,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textSecondary,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    modifier = Modifier
                        .padding(bottom = 5.dp)
                        .clip(CircleShape)
                        .background(palette.pill)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        // Apple Reminders 2x2 Summary Grid OR Segmented Control
        item {
            Spacer(modifier = Modifier.height(12.dp))
            if (headerLayoutMode == HeaderLayoutMode.GRID) {
                SummaryGrid(
                    counts = counts,
                    selectedBucket = selectedBucket,
                    onShowHelp = onShowHelp,
                    onSelectBucket = {
                        searchQuery = ""
                        onSelectBucket(it)
                    }
                )
            } else {
                SegmentedBucketBar(
                    counts = counts,
                    selectedBucket = selectedBucket,
                    onShowHelp = onShowHelp,
                    onSelectBucket = {
                        searchQuery = ""
                        onSelectBucket(it)
                    }
                )
            }
        }

        // Subtle Expired escalation pill when viewing another bucket
        if ((counts[ExpiryBucket.EXPIRED] ?: 0) > 0 && selectedBucket != ExpiryBucket.EXPIRED && searchQuery.isBlank()) {
            item {
                val expiredCount = counts[ExpiryBucket.EXPIRED] ?: 0
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.redBg)
                        .iosPressable { onSelectBucket(ExpiryBucket.EXPIRED) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$expiredCount expired item${if (expiredCount == 1) "" else "s"} need review",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.red
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "View",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.red
                        )
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = palette.red,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Compact iOS Search bar
        item {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.pill)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "Search by name, key, or note",
                            fontSize = 15.sp,
                            color = palette.textSecondary
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = palette.textPrimary,
                            fontSize = 15.sp
                        ),
                        cursorBrush = SolidColor(palette.blue),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    Text(
                        text = "Clear",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.blue,
                        modifier = Modifier.clickable { searchQuery = "" }
                    )
                }
            }
        }

        // Storage filter chips
        item {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                (listOf("All") + storageSections).forEach { tag ->
                    val active = storageFilter == tag
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) palette.blue else palette.pill)
                            .iosPressable { onSelectStorageFilter(tag) }
                            .padding(horizontal = 14.dp, vertical = 6.dp)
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

        // Section Header
        item {
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val heading = if (searchQuery.isNotBlank()) {
                    "RESULTS · ${filtered.size}"
                } else {
                    "${selectedBucket.label.uppercase()} · ${filtered.size}"
                }
                Text(
                    text = heading,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.5.sp,
                    color = palette.textSecondary
                )
                if (searchQuery.isBlank()) {
                    when (selectedBucket) {
                        ExpiryBucket.NEXT_MONTH -> Text(
                            text = "Weekly digest",
                            fontSize = 12.sp,
                            color = palette.textTertiary
                        )
                        ExpiryBucket.THIS_MONTH -> Text(
                            text = "2×/wk alert",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.orangeText
                        )
                        else -> Unit
                    }
                }
            }
        }

        // Inset-grouped card list
        if (filtered.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(palette.card)
                        .padding(vertical = 28.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(palette.badgeBgFor(selectedBucket)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = bucketIcon(selectedBucket),
                            contentDescription = null,
                            tint = palette.badgeTextFor(selectedBucket),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (searchQuery.isNotBlank()) "No matching items found." else bucketEmptyCopy(selectedBucket),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Tap + to log groceries in seconds.",
                        fontSize = 13.sp,
                        color = palette.textSecondary
                    )
                }
            }
        } else {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(palette.card)
                ) {
                    filtered.forEachIndexed { index, item ->
                        val itemBucket = ExpiryCalculator.classify(item.expiryYear, item.expiryMonth, item.expiryDay, today)
                        val linkedEntry = entryByItemId[item.id]
                        val trend = if (item.price != null && item.price > 0.0) {
                            PriceAnalytics.computeItemTrendChip(item.id, entriesByProduct[item.productId].orEmpty())
                        } else null
                        SwipeablePantryRow(
                            item = item,
                            bucket = itemBucket,
                            packSizeLabel = if (linkedEntry?.packSize != null && linkedEntry.packUnit != null) {
                                "${PriceAnalytics.formatSize(linkedEntry.packSize)}${linkedEntry.packUnit}"
                            } else null,
                            storeName = linkedEntry?.storeName,
                            trendChip = trend,
                            showDivider = index < filtered.lastIndex,
                            onConsumeOne = { onConsumeOne(item) },
                            onSwipeConsumeRequest = { pendingSwipeConsume = item },
                            onEdit = { onEditItem(item) },
                            onShowHelp = onShowHelp
                        )
                    }
                }
            }
        }
    }

    pendingSwipeConsume?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingSwipeConsume = null },
            containerColor = palette.card,
            title = {
                Text(
                    text = "Mark as Consumed?",
                    color = palette.textPrimary
                )
            },
            text = {
                Text(
                    text = if (item.quantity > 1) {
                        "Mark 1 ${item.displayName} (#${item.itemKey}) as consumed? (${item.quantity - 1} will remain.)"
                    } else {
                        "Mark ${item.displayName} (#${item.itemKey}) as consumed and move it to History?"
                    },
                    color = palette.textSecondary,
                    fontSize = 14.sp
                )
            },
            dismissButton = {
                TextButton(onClick = { pendingSwipeConsume = null }) {
                    Text("No", color = palette.textSecondary)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val confirmed = item
                    pendingSwipeConsume = null
                    onConsumeOne(confirmed)
                }) {
                    Text("Yes", color = palette.greenText, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}

private fun bucketHelpText(bucket: ExpiryBucket): String = when (bucket) {
    ExpiryBucket.EXPIRED -> "Items past their expiry date. Review and mark consumed or discard."
    ExpiryBucket.THIS_MONTH -> "Items expiring this month or within the next 14 days (matches your daily 8 AM alert)."
    ExpiryBucket.NEXT_MONTH -> "Items expiring next calendar month (matches your weekly Sunday digest)."
    ExpiryBucket.SAFE -> "Items expiring 2+ months from now — no action needed yet."
}

@Composable
private fun SummaryGrid(
    counts: Map<ExpiryBucket, Int>,
    selectedBucket: ExpiryBucket,
    onShowHelp: (HelpHint) -> Unit,
    onSelectBucket: (ExpiryBucket) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SummaryTile(
                bucket = ExpiryBucket.EXPIRED,
                count = counts[ExpiryBucket.EXPIRED] ?: 0,
                selected = selectedBucket == ExpiryBucket.EXPIRED,
                onShowHelp = onShowHelp,
                onClick = { onSelectBucket(ExpiryBucket.EXPIRED) },
                modifier = Modifier.weight(1f)
            )
            SummaryTile(
                bucket = ExpiryBucket.THIS_MONTH,
                count = counts[ExpiryBucket.THIS_MONTH] ?: 0,
                selected = selectedBucket == ExpiryBucket.THIS_MONTH,
                onShowHelp = onShowHelp,
                onClick = { onSelectBucket(ExpiryBucket.THIS_MONTH) },
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SummaryTile(
                bucket = ExpiryBucket.NEXT_MONTH,
                count = counts[ExpiryBucket.NEXT_MONTH] ?: 0,
                selected = selectedBucket == ExpiryBucket.NEXT_MONTH,
                onShowHelp = onShowHelp,
                onClick = { onSelectBucket(ExpiryBucket.NEXT_MONTH) },
                modifier = Modifier.weight(1f)
            )
            SummaryTile(
                bucket = ExpiryBucket.SAFE,
                count = counts[ExpiryBucket.SAFE] ?: 0,
                selected = selectedBucket == ExpiryBucket.SAFE,
                onShowHelp = onShowHelp,
                onClick = { onSelectBucket(ExpiryBucket.SAFE) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SummaryTile(
    bucket: ExpiryBucket,
    count: Int,
    selected: Boolean,
    onShowHelp: (HelpHint) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = EatSoonTheme.palette
    val bgColor by animateColorAsState(
        targetValue = if (selected) palette.accentFor(bucket) else palette.card,
        label = "tileBg"
    )
    val onSolid = palette.onSolidFor(bucket)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(bgColor)
            .iosPressableWithHelp(
                helpTitle = bucket.label,
                helpMessage = bucketHelpText(bucket),
                onShowHelp = onShowHelp,
                onClick = onClick
            )
            .padding(13.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(if (selected) Color.White.copy(alpha = 0.25f) else palette.badgeBgFor(bucket)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = bucketIcon(bucket),
                    contentDescription = null,
                    tint = if (selected) onSolid else palette.badgeTextFor(bucket),
                    modifier = Modifier.size(17.dp)
                )
            }
            Text(
                text = count.toString(),
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) onSolid else palette.textPrimary,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }
        Text(
            text = bucket.label,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) onSolid else palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SegmentedBucketBar(
    counts: Map<ExpiryBucket, Int>,
    selectedBucket: ExpiryBucket,
    onShowHelp: (HelpHint) -> Unit,
    onSelectBucket: (ExpiryBucket) -> Unit
) {
    val palette = EatSoonTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.pill)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        ExpiryBucket.entries.forEach { bucket ->
            val selected = selectedBucket == bucket
            Column(
                modifier = Modifier
                    .weight(1f)
                    .then(if (selected) Modifier.shadow(2.dp, RoundedCornerShape(9.dp)) else Modifier)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (selected) palette.segActive else Color.Transparent)
                    .iosPressableWithHelp(
                        helpTitle = bucket.label,
                        helpMessage = bucketHelpText(bucket),
                        onShowHelp = onShowHelp
                    ) { onSelectBucket(bucket) }
                    .padding(vertical = 7.dp, horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(palette.accentFor(bucket))
                    )
                    Text(
                        text = (counts[bucket] ?: 0).toString(),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selected) palette.textPrimary else palette.textSecondary,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }
                Text(
                    text = bucket.shortLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (selected) palette.textPrimary else palette.textSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeablePantryRow(
    item: InventoryItemWithProduct,
    bucket: ExpiryBucket,
    packSizeLabel: String?,
    storeName: String?,
    trendChip: TrendChip?,
    showDivider: Boolean,
    onConsumeOne: () -> Unit,
    onSwipeConsumeRequest: () -> Unit,
    onEdit: () -> Unit,
    onShowHelp: (HelpHint) -> Unit
) {
    val palette = EatSoonTheme.palette
    val haptics = LocalHapticFeedback.current
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.StartToEnd || value == SwipeToDismissBoxValue.EndToStart) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onSwipeConsumeRequest()
                false // Reset row visually while confirmation dialog is shown
            } else {
                false
            }
        },
        positionalThreshold = { it * 0.35f }
    )

    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            val isSwiping = dismissState.targetValue != SwipeToDismissBoxValue.Settled
            val bgColor by animateColorAsState(
                targetValue = if (isSwiping) palette.green else palette.cardSecondary,
                label = "swipeBg"
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bgColor)
                    .padding(horizontal = 20.dp),
                contentAlignment = if (dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                    Alignment.CenterEnd
                } else {
                    Alignment.CenterStart
                }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = if (isSwiping) Color.White else palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (item.quantity > 1) "Consumed (-1)" else "Consumed",
                        color = if (isSwiping) Color.White else palette.textSecondary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        content = {
            Column(modifier = Modifier.background(palette.card)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onEdit() }
                        .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Circular iOS consume button (48dp touch area via outer Box)
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .iosPressableWithHelp(
                                scaleDown = 0.88f,
                                helpTitle = "Quick Consume",
                                helpMessage = "Instantly marks 1 pack of ${item.displayName} as consumed (with a 5s Undo pill).",
                                onShowHelp = onShowHelp
                            ) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onConsumeOne()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .border(
                                    width = 1.8.dp,
                                    color = palette.accentFor(bucket),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (item.quantity > 1) {
                                Text(
                                    text = "-1",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.badgeTextFor(bucket),
                                    style = TextStyle(fontFeatureSettings = "tnum")
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = item.displayName,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (item.quantity > 1) {
                                Text(
                                    text = "×${item.quantity}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textSecondary,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(palette.pill)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            trendChip?.let { chip ->
                                val bg = when (chip.tone) {
                                    FeedbackTone.RED -> palette.redBg
                                    FeedbackTone.ORANGE -> palette.orangeBg
                                    FeedbackTone.GREEN -> palette.greenBg
                                    FeedbackTone.NEUTRAL -> palette.pill
                                }
                                val fg = when (chip.tone) {
                                    FeedbackTone.RED -> palette.red
                                    FeedbackTone.ORANGE -> palette.orangeText
                                    FeedbackTone.GREEN -> palette.greenText
                                    FeedbackTone.NEUTRAL -> palette.textSecondary
                                }
                                Text(
                                    text = chip.label,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = fg,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(bg)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        val meta = buildString {
                            append("#")
                            append(item.itemKey)
                            append(" · ")
                            append(item.storageTag ?: "None")
                            if (item.price != null) {
                                append(" · ")
                                append(ExpiryCalculator.formatPrice(item.price))
                            }
                            if (!packSizeLabel.isNullOrBlank()) {
                                append(" · ")
                                append(packSizeLabel)
                            }
                            if (!storeName.isNullOrBlank()) {
                                append(" · ")
                                append(storeName)
                            }
                            if (item.notes.isNotBlank()) {
                                append(" · ")
                                append(item.notes)
                            }
                        }
                        Text(
                            text = meta,
                            fontSize = 12.sp,
                            color = palette.textSecondary,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    val badgeText = ExpiryCalculator.badgeLabel(item.expiryYear, item.expiryMonth, item.expiryDay)
                    val isDueToday = badgeText == "Today"
                    Text(
                        text = badgeText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isDueToday) palette.red else palette.badgeTextFor(bucket),
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (isDueToday) palette.redBg else palette.badgeBgFor(bucket))
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }

                if (showDivider) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = palette.divider,
                        modifier = Modifier.padding(start = 56.dp)
                    )
                }
            }
        }
    )
}
