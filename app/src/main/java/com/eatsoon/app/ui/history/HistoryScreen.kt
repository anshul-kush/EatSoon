package com.eatsoon.app.ui.history

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eatsoon.app.data.local.InventoryItemWithProduct
import com.eatsoon.app.domain.expiry.ExpiryCalculator
import com.eatsoon.app.ui.theme.EatSoonTheme
import com.eatsoon.app.ui.theme.iosPressable
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val shortDateFmt = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH)

@Composable
fun HistoryScreen(
    items: List<InventoryItemWithProduct>,
    onAddAgain: (InventoryItemWithProduct) -> Unit,
    contentPadding: PaddingValues
) {
    val palette = EatSoonTheme.palette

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
        item {
            Text(
                text = "History",
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.6).sp,
                color = palette.textPrimary
            )
            Text(
                text = "Consumed items · tap Add Again after grocery trips",
                fontSize = 13.sp,
                color = palette.textSecondary,
                modifier = Modifier.padding(top = 2.dp, bottom = 16.dp)
            )
        }

        if (items.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(palette.card)
                        .padding(vertical = 32.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "No consumed items yet.",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Items you finish will appear here for one-tap restocking.",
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
                    items.forEachIndexed { index, item ->
                        val dateLabel = item.archivedAt?.let {
                            runCatching {
                                Instant.parse(it).atZone(ZoneId.systemDefault()).format(shortDateFmt)
                            }.getOrNull()
                        } ?: "Recently"

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(
                                    text = item.displayName,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val meta = buildString {
                                    append("#${item.itemKey} · ${item.storageTag ?: "None"}")
                                    if (item.price != null) {
                                        append(" · ${ExpiryCalculator.formatPrice(item.price)}")
                                    }
                                    append(" · Used $dateLabel")
                                }
                                Text(
                                    text = meta,
                                    fontSize = 12.sp,
                                    color = palette.textSecondary,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(palette.blueBg)
                                    .iosPressable { onAddAgain(item) }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = "Add Again",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.blue
                                )
                            }
                        }
                        if (index < items.lastIndex) {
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
