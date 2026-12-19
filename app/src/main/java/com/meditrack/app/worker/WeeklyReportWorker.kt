package com.meditrack.app.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.meditrack.app.di.ReceiverEntryPoint
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.first

class WeeklyReportWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val entryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            ReceiverEntryPoint::class.java
        )
        val prefs = entryPoint.appPreferences()
        val prefsState = prefs.state.first()
        if (!prefsState.notificationsEnabled) return Result.success()

        val user = entryPoint.userDao().getUserSync()
        val recipient = prefsState.loggedInEmail ?: user?.email
        if (recipient.isNullOrBlank()) return Result.success()

        val now = System.currentTimeMillis()
        val weekAgo = now - 7L * 24L * 60L * 60L * 1000L
        val allowedIds = entryPoint.medicineDao().getAllMedicines().first()
            .filter { it.ownerEmail == null || it.ownerEmail.equals(recipient, ignoreCase = true) }
            .map { it.id }
            .toSet()
        val logs = entryPoint.doseLogDao().getDoseLogsBetweenList(weekAgo, now)
            .filter { it.medicineId in allowedIds }
        val completed = logs.filter { it.status == "TAKEN" || it.status == "MISSED" }
        val taken = completed.count { it.status == "TAKEN" }
        val missed = completed.count { it.status == "MISSED" }
        val pct = if (taken + missed > 0) (taken.toFloat() / (taken + missed)) * 100f else 0f

        val perMedicine = completed
            .groupBy { it.medicineName }
            .map { (name, medLogs) ->
                val medTaken = medLogs.count { it.status == "TAKEN" }
                val medTotal = medLogs.size
                val medPct = if (medTotal > 0) (medTaken * 100) / medTotal else 0
                "$name: $medTaken/$medTotal taken ($medPct%)"
            }

        val sendResult = entryPoint.emailService().sendWeeklyReportEmail(
            toEmail = recipient,
            displayName = user?.displayName ?: "User",
            takenCount = taken,
            missedCount = missed,
            adherencePercent = pct,
            medicineLines = perMedicine
        )

        return if (sendResult.isSuccess) {
            prefs.setLastWeeklyReportSentAt(now)
            Result.success()
        } else {
            Result.retry()
        }
    }
}
