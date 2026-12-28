package com.eatsoon.app.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.eatsoon.app.data.local.AppDatabase
import com.eatsoon.app.data.local.InventoryItemWithProduct
import com.eatsoon.app.data.preferences.SettingsDataStore
import com.eatsoon.app.domain.expiry.ExpiryBucket
import com.eatsoon.app.domain.expiry.ExpiryCalculator
import java.time.LocalDate
import java.time.YearMonth

class ExpiryDigestWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val settingsStore = SettingsDataStore(applicationContext)
        val settings = settingsStore.getCurrent()
        val kind = inputData.getString(ScheduleManager.KEY_KIND) ?: ScheduleManager.KIND_WEEKLY

        val activeItems = AppDatabase.getInstance(applicationContext).inventoryDao().getActiveWithProduct()
        val today = LocalDate.now()
        val now = YearMonth.from(today)
        val next = now.plusMonths(1)

        when (kind) {
            ScheduleManager.KIND_DAILY_14D -> {
                if (settings.dailyAlertEnabled) {
                    val urgent = activeItems
                        .filter { ExpiryCalculator.isWithinNextTwoWeeks(it.expiryYear, it.expiryMonth, it.expiryDay, today) }
                        .sortedWith(
                            compareBy<InventoryItemWithProduct> {
                                ExpiryCalculator.daysUntil(it.expiryYear, it.expiryMonth, it.expiryDay, today)
                            }.thenBy { it.displayName }
                        )
                    if (urgent.isNotEmpty()) {
                        val labels = urgent.map { item ->
                            val badge = ExpiryCalculator.badgeLabel(item.expiryYear, item.expiryMonth, item.expiryDay, today)
                            "${item.displayName} ($badge)"
                        }.distinct()
                        val title = if (labels.size == 1) {
                            val firstDays = ExpiryCalculator.daysUntil(
                                urgent.first().expiryYear,
                                urgent.first().expiryMonth,
                                urgent.first().expiryDay,
                                today
                            )
                            when {
                                firstDays == 0L -> "1 item expires today"
                                firstDays == 1L -> "1 item expires tomorrow"
                                else -> "1 item expires in $firstDays days"
                            }
                        } else {
                            "${labels.size} items expire within 2 weeks"
                        }
                        val body = capList(labels, 5)
                        NotificationHelper.postDigest(applicationContext, title, body, ExpiryBucket.THIS_MONTH)
                    }
                }
            }
            ScheduleManager.KIND_MIDWEEK -> {
                val thisMonthNames = activeItems
                    .filter { ExpiryCalculator.classify(it.expiryYear, it.expiryMonth, it.expiryDay, today) == ExpiryBucket.THIS_MONTH }
                    .map { it.displayName }
                    .distinct()
                if (settings.sameMonthEscalationEnabled && thisMonthNames.isNotEmpty()) {
                    val label = ExpiryCalculator.formatShortMonthYear(now.year, now.monthValue)
                    val title = "${thisMonthNames.size} item${plural(thisMonthNames.size)} expire this month ($label)"
                    val body = "${capList(thisMonthNames)} — mark consumed once used"
                    NotificationHelper.postDigest(applicationContext, title, body, ExpiryBucket.THIS_MONTH)
                }
            }
            else -> {
                val thisMonthNames = activeItems
                    .filter { ExpiryCalculator.classify(it.expiryYear, it.expiryMonth, it.expiryDay, today) == ExpiryBucket.THIS_MONTH }
                    .map { it.displayName }
                    .distinct()
                val nextMonthNames = activeItems
                    .filter { ExpiryCalculator.classify(it.expiryYear, it.expiryMonth, it.expiryDay, today) == ExpiryBucket.NEXT_MONTH }
                    .map { it.displayName }
                    .distinct()

                val showThis = settings.sameMonthEscalationEnabled && thisMonthNames.isNotEmpty()
                val showNext = nextMonthNames.isNotEmpty()
                when {
                    showThis && showNext -> {
                        val title = "Pantry check: ${thisMonthNames.size} this month · ${nextMonthNames.size} next month"
                        val body = "This month: ${capList(thisMonthNames, 3)} · Next month: ${capList(nextMonthNames, 3)}"
                        NotificationHelper.postDigest(applicationContext, title, body, ExpiryBucket.THIS_MONTH)
                    }
                    showNext -> {
                        val label = ExpiryCalculator.formatShortMonthYear(next.year, next.monthValue)
                        val title = "${nextMonthNames.size} item${plural(nextMonthNames.size)} expire in $label"
                        val body = capList(nextMonthNames, 5)
                        NotificationHelper.postDigest(applicationContext, title, body, ExpiryBucket.NEXT_MONTH)
                    }
                    showThis -> {
                        val label = ExpiryCalculator.formatShortMonthYear(now.year, now.monthValue)
                        val title = "${thisMonthNames.size} item${plural(thisMonthNames.size)} expire this month ($label)"
                        val body = "${capList(thisMonthNames, 5)} — mark consumed once used"
                        NotificationHelper.postDigest(applicationContext, title, body, ExpiryBucket.THIS_MONTH)
                    }
                }
            }
        }

        // Reschedule all active jobs to keep exact local time across DST/calendar changes.
        ScheduleManager.rescheduleAll(applicationContext, settings)
        return Result.success()
    }

    private fun plural(count: Int): String = if (count == 1) "" else "s"

    private fun capList(items: List<String>, maxVisible: Int = 5): String {
        return if (items.size <= maxVisible) {
            items.joinToString(", ")
        } else {
            "${items.take(maxVisible).joinToString(", ")} + ${items.size - maxVisible} more"
        }
    }
}
