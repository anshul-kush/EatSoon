package com.eatsoon.app.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.eatsoon.app.data.local.AppDatabase
import com.eatsoon.app.data.preferences.SettingsDataStore
import com.eatsoon.app.domain.expiry.ExpiryBucket
import com.eatsoon.app.domain.expiry.ExpiryCalculator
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
        val now = YearMonth.now()
        val next = now.plusMonths(1)

        val thisMonthNames = activeItems
            .filter { ExpiryCalculator.deltaMonths(it.expiryYear, it.expiryMonth, now) == 0 }
            .map { it.displayName }
            .distinct()

        val nextMonthNames = activeItems
            .filter { ExpiryCalculator.deltaMonths(it.expiryYear, it.expiryMonth, now) == 1 }
            .map { it.displayName }
            .distinct()

        val includeThisMonth = settings.sameMonthEscalationEnabled
        when (kind) {
            ScheduleManager.KIND_MIDWEEK -> {
                if (includeThisMonth && thisMonthNames.isNotEmpty()) {
                    val label = ExpiryCalculator.formatShortMonthYear(now.year, now.monthValue)
                    val title = "${thisMonthNames.size} item${plural(thisMonthNames.size)} expire this month ($label)"
                    val body = "${capList(thisMonthNames)} — mark consumed once used"
                    NotificationHelper.postDigest(applicationContext, title, body, ExpiryBucket.THIS_MONTH)
                }
            }
            else -> {
                val showThis = includeThisMonth && thisMonthNames.isNotEmpty()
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

        // Always re-schedule the next occurrence to avoid DST/calendar drift.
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
