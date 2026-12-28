package com.eatsoon.app.notifications

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.eatsoon.app.data.preferences.UserSettings
import java.time.DayOfWeek
import java.time.Duration
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters
import java.util.concurrent.TimeUnit

object ScheduleManager {
    const val WORK_WEEKLY_DIGEST = "eatsoon_weekly_digest"
    const val WORK_MIDWEEK_ESCALATION = "eatsoon_midweek_escalation"
    const val KEY_KIND = "digest_kind"
    const val KIND_WEEKLY = "weekly"
    const val KIND_MIDWEEK = "midweek"

    fun rescheduleAll(context: Context, settings: UserSettings) {
        val wm = WorkManager.getInstance(context)

        if (settings.weeklyDigestEnabled) {
            scheduleOneShot(
                wm = wm,
                uniqueName = WORK_WEEKLY_DIGEST,
                kind = KIND_WEEKLY,
                dayOfWeekIso = settings.weeklyDigestDay,
                hour = settings.weeklyDigestHour,
                minute = settings.weeklyDigestMinute
            )
        } else {
            wm.cancelUniqueWork(WORK_WEEKLY_DIGEST)
        }

        // Only schedule a separate mid-week escalation when enabled and on a different day from the weekly digest.
        if (settings.sameMonthEscalationEnabled && settings.escalationDay != settings.weeklyDigestDay) {
            scheduleOneShot(
                wm = wm,
                uniqueName = WORK_MIDWEEK_ESCALATION,
                kind = KIND_MIDWEEK,
                dayOfWeekIso = settings.escalationDay,
                hour = settings.weeklyDigestHour,
                minute = settings.weeklyDigestMinute
            )
        } else {
            wm.cancelUniqueWork(WORK_MIDWEEK_ESCALATION)
        }
    }

    fun computeInitialDelayMillis(
        dayOfWeekIso: Int,
        hour: Int,
        minute: Int,
        now: ZonedDateTime = ZonedDateTime.now()
    ): Long {
        val targetDay = DayOfWeek.of(dayOfWeekIso.coerceIn(1, 7))
        var next = now
            .with(TemporalAdjusters.nextOrSame(targetDay))
            .withHour(hour.coerceIn(0, 23))
            .withMinute(minute.coerceIn(0, 59))
            .withSecond(0)
            .withNano(0)
        if (!next.isAfter(now.plusSeconds(30))) {
            next = next.plusWeeks(1)
        }
        return Duration.between(now, next).toMillis().coerceAtLeast(1_000L)
    }

    private fun scheduleOneShot(
        wm: WorkManager,
        uniqueName: String,
        kind: String,
        dayOfWeekIso: Int,
        hour: Int,
        minute: Int
    ) {
        val delayMs = computeInitialDelayMillis(dayOfWeekIso, hour, minute)
        val input = Data.Builder().putString(KEY_KIND, kind).build()
        val request = OneTimeWorkRequestBuilder<ExpiryDigestWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(input)
            .build()
        wm.enqueueUniqueWork(uniqueName, ExistingWorkPolicy.REPLACE, request)
    }
}
