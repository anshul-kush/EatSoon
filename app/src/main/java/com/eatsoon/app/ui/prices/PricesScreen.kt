package com.eatsoon.app.ui.prices

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ShowChart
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eatsoon.app.data.local.PriceEntryWithProduct
import com.eatsoon.app.domain.expiry.ExpiryCalculator
import com.eatsoon.app.domain.price.EnrichedPriceEntry
import com.eatsoon.app.domain.price.MonthlySpendBucket
import com.eatsoon.app.domain.price.PriceAnalytics
import com.eatsoon.app.domain.price.PriceMoverSort
import com.eatsoon.app.domain.price.PricePeriod
import com.eatsoon.app.domain.price.ProductPriceStat
import com.eatsoon.app.ui.components.HelpHint
import com.eatsoon.app.ui.components.iosPressableWithHelp
import com.eatsoon.app.ui.theme.EatSoonTheme
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlin.math.abs

@Composable
fun PricesScreen(
    priceEntries: List<PriceEntryWithProduct>,
    period: PricePeriod,
    sort: PriceMoverSort,
    onSelectPeriod: (PricePeriod) -> Unit,
    onSelectSort: (PriceMoverSort) -> Unit,
    onShowHelp: (HelpHint) -> Unit,
    contentPadding: PaddingValues
) {
    val palette = EatSoonTheme.palette
    val today = LocalDate.now()
    val summary = remember(priceEntries, period, sort, today) {
        PriceAnalytics.computeDashboardSummary(priceEntries, period, sort, today)
    }

    var selectedMonth by remember(summary.monthlyBars) {
        mutableStateOf<YearMonth?>(summary.monthlyBars.lastOrNull()?.yearMonth)
    }
    var detailProductId by remember { mutableStateOf<String?>(null) }

    val selectedBar: MonthlySpendBucket? = summary.monthlyBars.find { it.yearMonth == selectedMonth }
        ?: summary.monthlyBars.lastOrNull()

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
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = "Prices",
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp,
                    color = palette.textPrimary
                )
                Text(
                    text = "Insights",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textSecondary,
                    modifier = Modifier
                        .padding(bottom = 5.dp)
                        .clip(CircleShape)
                        .background(palette.pill)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        // Period Segmented Control: 3M | 6M | 1Y | All
        item {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.pill)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                PricePeriod.entries.forEach { p ->
                    val active = p == period
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .then(if (active) Modifier.shadow(2.dp, RoundedCornerShape(9.dp)) else Modifier)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (active) palette.segActive else Color.Transparent)
                            .iosPressableWithHelp(
                                helpTitle = "${p.label} Period",
                                helpMessage = "Filters spending totals, inflation, monthly bars, and price movers to ${if (p == PricePeriod.ALL) "all logged history." else "the last ${p.label}."}",
                                onShowHelp = onShowHelp
                            ) { onSelectPeriod(p) }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = p.label,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (active) palette.textPrimary else palette.textSecondary
                        )
                    }
                }
            }
        }

        // 2x2 Summary Grid
        item {
            Spacer(modifier = Modifier.height(14.dp))
            val infl = summary.weightedInflationPercent
            val inflColor = when {
                infl > 0.5 -> palette.red
                infl < -0.5 -> palette.greenText
                else -> palette.textSecondary
            }
            val inflLabel = if (infl >= 0) "▲ +${"%.1f".format(Locale.US, infl)}%" else "▼ ${"%.1f".format(Locale.US, infl)}%"

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard(
                        title = "Total Spent",
                        value = ExpiryCalculator.formatPrice(summary.totalSpent),
                        subtitle = if (period == PricePeriod.ALL) "All logged" else "Last ${period.label}",
                        subtitleColor = palette.blue,
                        helpTitle = "Total Spent",
                        helpMessage = "Sum of all priced purchases (unit price × quantity) inside the selected period.",
                        onShowHelp = onShowHelp,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        title = "Personal Inflation",
                        value = inflLabel,
                        valueColor = inflColor,
                        subtitle = "Spend-weighted",
                        subtitleColor = palette.textTertiary,
                        helpTitle = "Personal Inflation",
                        helpMessage = "Spend-weighted unit-price change of repeat items, so staples like milk and dal drive the headline.",
                        onShowHelp = onShowHelp,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val riser = summary.topRiser
                    StatCard(
                        title = "Top Riser",
                        value = riser?.displayName ?: "—",
                        valueSize = 17,
                        subtitle = riser?.changePercent?.let { "▲ +${"%.1f".format(Locale.US, it)}%" } ?: "Need repeat buys",
                        subtitleColor = if (riser != null) palette.red else palette.textTertiary,
                        helpTitle = "Top Riser",
                        helpMessage = "Repeat product with the biggest percentage unit-price jump. Tap to inspect its chart and store prices.",
                        onShowHelp = onShowHelp,
                        onClick = riser?.let { { detailProductId = it.productId } },
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        title = "Tracked Items",
                        value = summary.trackedCount.toString(),
                        subtitle = "${summary.droppingCount} dropping",
                        subtitleColor = palette.greenText,
                        helpTitle = "Tracked Items",
                        helpMessage = "Count of products with at least 2 priced purchases in compatible units inside this period.",
                        onShowHelp = onShowHelp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Empty state when no prices logged yet
        if (priceEntries.isEmpty()) {
            item {
                Spacer(modifier = Modifier.height(18.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(palette.card)
                        .padding(vertical = 32.dp, horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(palette.blueBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ShowChart,
                            contentDescription = null,
                            tint = palette.blue,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "No price history yet",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Add a price when logging items on the Pantry tab to unlock inflation trends, shrinkflation alerts, and store comparisons.",
                        fontSize = 13.sp,
                        color = palette.textSecondary,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )
                }
            }
        } else {
            // Monthly Spend Bar Chart
            if (summary.monthlyBars.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(18.dp))
                    Text(
                        text = "MONTHLY SPEND",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.5.sp,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                    )
                    val maxBar = summary.monthlyBars.maxOfOrNull { it.totalSpend }?.coerceAtLeast(1.0) ?: 1.0
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(palette.card)
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(126.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            summary.monthlyBars.forEach { bar ->
                                val isSelected = bar.yearMonth == selectedBar?.yearMonth
                                val fraction = (bar.totalSpend / maxBar).toFloat().coerceIn(0.14f, 1f)
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .iosPressableWithHelp(
                                            helpTitle = "${bar.label} '${bar.yearMonth.year % 100} Spend",
                                            helpMessage = "Total spend was ${ExpiryCalculator.formatPrice(bar.totalSpend)}. Tap to view the storage section breakdown.",
                                            onShowHelp = onShowHelp
                                        ) { selectedMonth = bar.yearMonth },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom
                                ) {
                                    Text(
                                        text = PriceAnalytics.formatCompactCurrency(bar.totalSpend),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isSelected) palette.blue else palette.textTertiary,
                                        maxLines = 1,
                                        style = TextStyle(fontFeatureSettings = "tnum")
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .width(34.dp)
                                            .fillMaxHeight(fraction * 0.72f)
                                            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
                                            .background(if (isSelected) palette.blue else palette.pillStrong)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = bar.label,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (isSelected) palette.textPrimary else palette.textSecondary
                                    )
                                }
                            }
                        }

                        if (selectedBar != null) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = palette.divider,
                                modifier = Modifier.padding(vertical = 10.dp)
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${selectedBar.label} '${"%02d".format(Locale.US, selectedBar.yearMonth.year % 100)}:",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textSecondary
                                )
                                selectedBar.bySection.forEach { (sec, amount) ->
                                    Text(
                                        text = "$sec ${ExpiryCalculator.formatPrice(amount)}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = palette.textPrimary,
                                        style = TextStyle(fontFeatureSettings = "tnum"),
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(palette.pill)
                                            .padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Price Movers Header + Sort Pills
            item {
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "PRICE MOVERS",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.5.sp,
                        color = palette.textSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        PriceMoverSort.entries.forEach { s ->
                            val active = s == sort
                            val helpMsg = when (s) {
                                PriceMoverSort.RISING -> "Sorts by largest percentage price increase first."
                                PriceMoverSort.DROPS -> "Sorts by biggest price drops first."
                                PriceMoverSort.FREQUENT -> "Sorts by most frequently purchased items."
                            }
                            Text(
                                text = s.label,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (active) palette.blue else palette.textSecondary,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (active) palette.blueBg else Color.Transparent)
                                    .iosPressableWithHelp(
                                        helpTitle = "Sort: ${s.label}",
                                        helpMessage = helpMsg,
                                        onShowHelp = onShowHelp
                                    ) { onSelectSort(s) }
                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // Movers List
            item {
                if (summary.movers.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(palette.card)
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Add prices for repeat purchases to see trend sparklines.",
                            fontSize = 13.sp,
                            color = palette.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(palette.card)
                    ) {
                        summary.movers.forEachIndexed { idx, stat ->
                            val pct = stat.changePercent ?: 0.0
                            val up = pct > 0.1
                            val down = pct < -0.1
                            val toneColor = when {
                                up -> palette.red
                                down -> palette.greenText
                                else -> palette.textSecondary
                            }
                            val toneBg = when {
                                up -> palette.redBg
                                down -> palette.greenBg
                                else -> palette.pill
                            }
                            val sparkColor = when {
                                up -> palette.red
                                down -> palette.green
                                else -> palette.textTertiary
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .iosPressableWithHelp(
                                        helpTitle = "${stat.displayName} Trend",
                                        helpMessage = "Tap to open the full unit-price line chart, Lowest/Avg/Highest stats, store comparison, and purchase history.",
                                        onShowHelp = onShowHelp
                                    ) { detailProductId = stat.productId }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = stat.displayName,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (stat.shrinkflationNote != null) {
                                            Text(
                                                text = "Shrink",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = palette.orangeText,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(5.dp))
                                                    .background(palette.orangeBg)
                                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${ExpiryCalculator.formatPrice(stat.first.normalized.pricePerBaseUnit)} → ${ExpiryCalculator.formatPrice(stat.last.normalized.pricePerBaseUnit)}/${stat.baseUnit}",
                                        fontSize = 11.sp,
                                        color = palette.textSecondary,
                                        style = TextStyle(fontFeatureSettings = "tnum"),
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }

                                SparklineCanvas(
                                    entries = stat.compatibleEntries,
                                    color = sparkColor,
                                    modifier = Modifier.size(width = 50.dp, height = 24.dp)
                                )

                                Box(
                                    modifier = Modifier
                                        .widthIn(min = 64.dp)
                                        .clip(CircleShape)
                                        .background(toneBg)
                                        .padding(horizontal = 8.dp, vertical = 5.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val prefix = when {
                                        up -> "▲ +"
                                        down -> "▼ "
                                        else -> "= "
                                    }
                                    Text(
                                        text = "$prefix${"%.1f".format(Locale.US, pct)}%",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = toneColor,
                                        style = TextStyle(fontFeatureSettings = "tnum")
                                    )
                                }
                            }
                            if (idx < summary.movers.lastIndex) {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = palette.divider,
                                    modifier = Modifier.padding(start = 14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Product Price Detail Sheet
    detailProductId?.let { prodId ->
        val prodEntries = remember(priceEntries, prodId) { priceEntries.filter { it.productId == prodId } }
        val stat = remember(prodEntries, period, today) {
            PriceAnalytics.computeProductStat(prodEntries, period, today)
                ?: PriceAnalytics.computeProductStat(prodEntries, PricePeriod.ALL, today)?.copy(fellBackToAll = true)
        }
        if (stat != null) {
            ProductPriceDetailSheet(
                stat = stat,
                periodLabel = period.label,
                onDismiss = { detailProductId = null }
            )
        }
    }
}

@Composable
private fun StatCard(
    title: String,
    value: String,
    subtitle: String,
    subtitleColor: Color,
    helpTitle: String,
    helpMessage: String,
    onShowHelp: (HelpHint) -> Unit,
    modifier: Modifier = Modifier,
    valueColor: Color? = null,
    valueSize: Int = 22,
    onClick: (() -> Unit)? = null
) {
    val palette = EatSoonTheme.palette
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(palette.card)
            .iosPressableWithHelp(
                enabled = true,
                helpTitle = helpTitle,
                helpMessage = helpMessage,
                onShowHelp = onShowHelp,
                onClick = { onClick?.invoke() }
            )
            .padding(13.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = title,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = palette.textSecondary
        )
        Text(
            text = value,
            fontSize = valueSize.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor ?: palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFeatureSettings = "tnum"),
            modifier = Modifier.padding(top = 2.dp)
        )
        Text(
            text = subtitle,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = subtitleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
    }
}

@Composable
private fun SparklineCanvas(
    entries: List<EnrichedPriceEntry>,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (entries.size < 2) return@Canvas
        val vals = entries.map { it.normalized.pricePerBaseUnit }
        val min = vals.minOrNull() ?: 0.0
        val max = vals.maxOrNull() ?: 1.0
        val span = (max - min).takeIf { it > 0.0001 } ?: 1.0
        val pad = 3.dp.toPx()
        val w = size.width - pad * 2
        val h = size.height - pad * 2

        val path = Path()
        vals.forEachIndexed { i, v ->
            val x = pad + (i.toFloat() / (vals.size - 1)) * w
            val y = pad + (1f - ((v - min) / span).toFloat()) * h
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductPriceDetailSheet(
    stat: ProductPriceStat,
    periodLabel: String,
    onDismiss: () -> Unit
) {
    val palette = EatSoonTheme.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val compat = stat.compatibleEntries
    var selectedIdx by remember(compat) { mutableStateOf(compat.lastIndex.coerceAtLeast(0)) }
    val selected = compat[selectedIdx.coerceIn(0, compat.lastIndex)]
    val stores = remember(compat) { PriceAnalytics.computeStoreComparison(compat) }

    val pctVal = stat.changePercent ?: 0.0
    val strokeColor = when {
        pctVal > 0.1 -> palette.red
        pctVal < -0.1 -> palette.green
        else -> palette.blue
    }
    val pctBg = when {
        pctVal > 0.1 -> palette.redBg
        pctVal < -0.1 -> palette.greenBg
        else -> palette.pill
    }
    val pctTextColor = when {
        pctVal > 0.1 -> palette.red
        pctVal < -0.1 -> palette.greenText
        else -> palette.textSecondary
    }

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
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(modifier = Modifier.width(42.dp))
                Text(
                    text = stat.displayName,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Done",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.blue,
                    modifier = Modifier
                        .width(42.dp)
                        .iosPressableWithHelp(onClick = onDismiss),
                    textAlign = TextAlign.End
                )
            }
            HorizontalDivider(thickness = 0.5.dp, color = palette.divider)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (stat.fellBackToAll) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.pill)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "No buys in $periodLabel — showing all logged history instead.",
                            fontSize = 12.sp,
                            color = palette.textSecondary
                        )
                    }
                }

                if (stat.shrinkflationNote != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.orangeBg)
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "Shrinkflation Detected: ${stat.shrinkflationNote}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.orangeText,
                            lineHeight = 16.sp
                        )
                    }
                }

                // Interactive Line Chart Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(palette.card)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${ExpiryCalculator.formatPrice(selected.normalized.pricePerBaseUnit)}/${selected.normalized.baseUnit}",
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                            val detailMeta = buildString {
                                append(PriceAnalytics.formatShortIsoDate(selected.raw.purchasedAt))
                                selected.raw.storeName?.let { append(" · $it") }
                                if (selected.raw.packSize != null && selected.raw.packUnit != null) {
                                    append(" · ${PriceAnalytics.formatSize(selected.raw.packSize)}${selected.raw.packUnit}")
                                }
                            }
                            Text(
                                text = detailMeta,
                                fontSize = 12.sp,
                                color = palette.textSecondary
                            )
                        }
                        if (stat.changePercent != null) {
                            val prefix = if (pctVal >= 0) "▲ +" else "▼ "
                            Text(
                                text = "$prefix${"%.1f".format(Locale.US, pctVal)}%",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = pctTextColor,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(pctBg)
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    val cardColor = palette.card
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(132.dp)
                            .pointerInput(compat) {
                                detectTapGestures { tap ->
                                    if (compat.size == 1) {
                                        selectedIdx = 0
                                    } else {
                                        val padX = 16.dp.toPx()
                                        val usableW = (size.width - padX * 2).coerceAtLeast(1f)
                                        val ratio = ((tap.x - padX) / usableW).coerceIn(0f, 1f)
                                        selectedIdx = Math.round(ratio * (compat.size - 1))
                                            .coerceIn(0, compat.lastIndex)
                                    }
                                }
                            }
                    ) {
                        val vals = compat.map { it.normalized.pricePerBaseUnit }
                        val minV = (vals.minOrNull() ?: 0.0) * 0.96
                        val maxV = (vals.maxOrNull() ?: 1.0) * 1.04
                        val span = (maxV - minV).takeIf { it > 0.0001 } ?: 1.0
                        val padX = 16.dp.toPx()
                        val padY = 18.dp.toPx()
                        val usableW = size.width - padX * 2
                        val usableH = size.height - padY * 2

                        val points = vals.mapIndexed { i, v ->
                            val x = if (vals.size == 1) size.width / 2f else padX + (i.toFloat() / (vals.size - 1)) * usableW
                            val y = padY + (1f - ((v - minV) / span).toFloat()) * usableH
                            Offset(x, y)
                        }

                        if (points.size >= 2) {
                            val path = Path()
                            points.forEachIndexed { i, pt ->
                                if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                            }
                            drawPath(
                                path = path,
                                color = strokeColor,
                                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }

                        points.forEachIndexed { i, pt ->
                            val isSel = i == selectedIdx
                            val radius = if (isSel) 6.5.dp.toPx() else 4.5.dp.toPx()
                            drawCircle(
                                color = if (isSel) strokeColor else cardColor,
                                radius = radius,
                                center = pt
                            )
                            drawCircle(
                                color = strokeColor,
                                radius = radius,
                                center = pt,
                                style = Stroke(width = 2.4.dp.toPx())
                            )
                        }
                    }

                    Text(
                        text = "Tap along the chart to inspect any purchase",
                        fontSize = 11.sp,
                        color = palette.textTertiary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // 4-Stat Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "Lowest" to ExpiryCalculator.formatPrice(stat.lowest),
                        "Average" to ExpiryCalculator.formatPrice(stat.weightedAverage),
                        "Highest" to ExpiryCalculator.formatPrice(stat.highest),
                        "Last" to ExpiryCalculator.formatPrice(stat.last.normalized.pricePerBaseUnit)
                    ).forEach { (label, value) ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.card)
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(label, fontSize = 11.sp, color = palette.textSecondary)
                            Text(
                                text = value,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary,
                                maxLines = 1,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                    }
                }

                // Store Comparison
                if (stores.size >= 2) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "STORE COMPARISON (AVG/${stat.baseUnit.uppercase()})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.5.sp,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(palette.card)
                        ) {
                            stores.forEachIndexed { idx, storeAvg ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 11.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = storeAvg.storeName,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = palette.textPrimary
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = ExpiryCalculator.formatPrice(storeAvg.averageUnitPrice),
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.textPrimary,
                                            style = TextStyle(fontFeatureSettings = "tnum")
                                        )
                                        val isCheapest = idx == 0
                                        Text(
                                            text = if (isCheapest) "Cheapest" else "+${Math.round(storeAvg.diffPercentFromCheapest)}%",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isCheapest) palette.greenText else palette.textSecondary,
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(if (isCheapest) palette.greenBg else palette.pill)
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                if (idx < stores.lastIndex) {
                                    HorizontalDivider(
                                        thickness = 0.5.dp,
                                        color = palette.divider,
                                        modifier = Modifier.padding(start = 16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Purchase History Log
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "PURCHASE HISTORY",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.5.sp,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.card)
                    ) {
                        val reversed = stat.allEntries.asReversed()
                        reversed.forEachIndexed { idx, entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 11.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    val titleLine = buildString {
                                        append(PriceAnalytics.formatShortIsoDate(entry.raw.purchasedAt))
                                        entry.raw.storeName?.let { append(" · $it") }
                                    }
                                    Text(
                                        text = titleLine,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = palette.textPrimary
                                    )
                                    val subLine = buildString {
                                        if (entry.raw.packSize != null && entry.raw.packUnit != null) {
                                            append("${PriceAnalytics.formatSize(entry.raw.packSize)}${entry.raw.packUnit} · ")
                                        }
                                        append("×${entry.raw.quantity} · Total ${ExpiryCalculator.formatPrice(entry.raw.totalPaid)}")
                                    }
                                    Text(
                                        text = subLine,
                                        fontSize = 11.sp,
                                        color = palette.textSecondary,
                                        style = TextStyle(fontFeatureSettings = "tnum")
                                    )
                                }
                                Text(
                                    text = "${ExpiryCalculator.formatPrice(entry.normalized.pricePerBaseUnit)}/${entry.normalized.baseUnit}",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textPrimary,
                                    style = TextStyle(fontFeatureSettings = "tnum")
                                )
                            }
                            if (idx < reversed.lastIndex) {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = palette.divider,
                                    modifier = Modifier.padding(start = 16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
