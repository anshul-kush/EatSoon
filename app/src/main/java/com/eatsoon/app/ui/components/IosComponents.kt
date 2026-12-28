package com.eatsoon.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eatsoon.app.ui.theme.EatSoonTheme
import kotlinx.coroutines.launch

@Composable
fun IosSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = EatSoonTheme.palette
    val haptics = LocalHapticFeedback.current
    val trackColor by animateColorAsState(
        targetValue = if (checked) palette.green else palette.switchOff,
        label = "switchTrack"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 500f),
        label = "switchThumb"
    )

    Box(
        modifier = modifier
            .size(width = 50.dp, height = 30.dp)
            .clip(CircleShape)
            .background(trackColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(!checked)
            }
            .padding(2.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(26.dp)
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

/**
 * Cupertino-style two-column wheel picker for Month (January..December) and Year (dynamic range).
 */
@Composable
fun CupertinoMonthYearPicker(
    selectedMonth: Int,
    selectedYear: Int,
    years: List<Int>,
    onSelectionChanged: (year: Int, month: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val months = remember {
        listOf(
            "January", "February", "March", "April", "May", "June",
            "July", "August", "September", "October", "November", "December"
        )
    }
    val palette = EatSoonTheme.palette
    val itemHeight = 36.dp
    val pickerHeight = itemHeight * 3

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(pickerHeight)
            .padding(horizontal = 12.dp)
    ) {
        // Center selection highlight band
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .height(itemHeight)
                .clip(RoundedCornerShape(10.dp))
                .background(palette.wheelBand)
        )

        Row(modifier = Modifier.fillMaxSize()) {
            WheelColumn(
                items = months,
                selectedIndex = (selectedMonth - 1).coerceIn(0, 11),
                onIndexSelected = { idx -> onSelectionChanged(selectedYear, idx + 1) },
                modifier = Modifier.weight(1.3f)
            )
            WheelColumn(
                items = years.map { it.toString() },
                selectedIndex = years.indexOf(selectedYear).coerceAtLeast(0),
                onIndexSelected = { idx -> onSelectionChanged(years[idx], selectedMonth) },
                modifier = Modifier.weight(1f),
                useTabularNumbers = true
            )
        }

        // Top and bottom soft fade masks matching iOS UIPickerView
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(itemHeight)
                .background(
                    Brush.verticalGradient(
                        listOf(palette.card, palette.card.copy(alpha = 0f))
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(itemHeight)
                .background(
                    Brush.verticalGradient(
                        listOf(palette.card.copy(alpha = 0f), palette.card)
                    )
                )
        )
    }
}

/**
 * Cupertino-style three-column scroll wheel picker for Use By dates (Day / Month / Year).
 */
@Composable
fun CupertinoDayMonthYearPicker(
    selectedDay: Int,
    selectedMonth: Int,
    selectedYear: Int,
    years: List<Int>,
    onSelectionChanged: (year: Int, month: Int, day: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val monthsShort = remember {
        listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    }
    val maxDay = com.eatsoon.app.domain.expiry.ExpiryCalculator.daysInMonth(selectedYear, selectedMonth)
    val days = remember(maxDay) { (1..maxDay).toList() }
    val safeDay = selectedDay.coerceIn(1, maxDay)
    val palette = EatSoonTheme.palette
    val itemHeight = 36.dp
    val pickerHeight = itemHeight * 3

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(pickerHeight)
            .padding(horizontal = 12.dp)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .height(itemHeight)
                .clip(RoundedCornerShape(10.dp))
                .background(palette.wheelBand)
        )

        Row(modifier = Modifier.fillMaxSize()) {
            WheelColumn(
                items = days.map { it.toString() },
                selectedIndex = (safeDay - 1).coerceIn(0, days.lastIndex),
                onIndexSelected = { idx -> onSelectionChanged(selectedYear, selectedMonth, days[idx]) },
                modifier = Modifier.weight(0.8f),
                useTabularNumbers = true
            )
            WheelColumn(
                items = monthsShort,
                selectedIndex = (selectedMonth - 1).coerceIn(0, 11),
                onIndexSelected = { idx ->
                    val newMonth = idx + 1
                    val clampedDay = safeDay.coerceAtMost(
                        com.eatsoon.app.domain.expiry.ExpiryCalculator.daysInMonth(selectedYear, newMonth)
                    )
                    onSelectionChanged(selectedYear, newMonth, clampedDay)
                },
                modifier = Modifier.weight(1f)
            )
            WheelColumn(
                items = years.map { it.toString() },
                selectedIndex = years.indexOf(selectedYear).coerceAtLeast(0),
                onIndexSelected = { idx ->
                    val newYear = years[idx]
                    val clampedDay = safeDay.coerceAtMost(
                        com.eatsoon.app.domain.expiry.ExpiryCalculator.daysInMonth(newYear, selectedMonth)
                    )
                    onSelectionChanged(newYear, selectedMonth, clampedDay)
                },
                modifier = Modifier.weight(1.1f),
                useTabularNumbers = true
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(itemHeight)
                .background(
                    Brush.verticalGradient(
                        listOf(palette.card, palette.card.copy(alpha = 0f))
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(itemHeight)
                .background(
                    Brush.verticalGradient(
                        listOf(palette.card.copy(alpha = 0f), palette.card)
                    )
                )
        )
    }
}

@Composable
private fun WheelColumn(
    items: List<String>,
    selectedIndex: Int,
    onIndexSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    useTabularNumbers: Boolean = false
) {
    val palette = EatSoonTheme.palette
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val itemHeight = 36.dp
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex)
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)
    var lastNotified by remember { mutableIntStateOf(selectedIndex) }

    LaunchedEffect(selectedIndex) {
        if (!listState.isScrollInProgress && listState.firstVisibleItemIndex != selectedIndex) {
            listState.scrollToItem(selectedIndex)
            lastNotified = selectedIndex
        }
    }

    val centeredIndex by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val visible = layoutInfo.visibleItemsInfo
            if (visible.isEmpty()) selectedIndex
            else {
                val center = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
                visible.minByOrNull { kotlin.math.abs((it.offset + it.size / 2) - center) }?.index ?: selectedIndex
            }
        }
    }

    LaunchedEffect(listState.isScrollInProgress, centeredIndex) {
        if (!listState.isScrollInProgress && centeredIndex in items.indices && centeredIndex != lastNotified) {
            lastNotified = centeredIndex
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onIndexSelected(centeredIndex)
        }
    }

    LazyColumn(
        state = listState,
        flingBehavior = flingBehavior,
        contentPadding = PaddingValues(vertical = itemHeight),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.fillMaxSize()
    ) {
        itemsIndexed(items) { index, label ->
            val isSelected = index == centeredIndex
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(itemHeight)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        scope.launch {
                            listState.animateScrollToItem(index)
                            lastNotified = index
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onIndexSelected(index)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontSize = 17.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) palette.textPrimary else palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = if (useTabularNumbers) {
                        androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
                    } else {
                        androidx.compose.ui.text.TextStyle.Default
                    }
                )
            }
        }
    }
}

@Composable
fun FloatingUndoPill(
    message: String,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = EatSoonTheme.palette
    Row(
        modifier = modifier
            .shadow(10.dp, CircleShape)
            .clip(CircleShape)
            .background(palette.toastBg)
            .padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = message,
            color = palette.toastText,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(14.dp)
                .background(Color.White.copy(alpha = 0.25f))
        )
        Text(
            text = "Undo",
            color = Color(0xFF64D2FF),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clickable { onUndo() }
        )
    }
}
