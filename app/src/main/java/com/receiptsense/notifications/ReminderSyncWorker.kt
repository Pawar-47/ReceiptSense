package com.receiptsense.notifications

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.receiptsense.data.repository.DeadlineRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

/**
 * Reconciles every reminder with the database. WorkManager is only the safety net: exact
 * timing comes from AlarmManager, this just repairs whatever drifted.
 */
@HiltWorker
class ReminderSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val deadlineRepository: DeadlineRepository,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        deadlineRepository.rescheduleAll()
        deadlineRepository.pruneStaleReminders()
        return Result.success()
    }
}

object ReminderWork {

    private const val PERIODIC_NAME = "reminder-reconcile-periodic"
    private const val ONESHOT_NAME = "reminder-reconcile-now"

    fun schedulePeriodic(context: Context) {
        val request = PeriodicWorkRequestBuilder<ReminderSyncWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(6, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    fun rescheduleNow(context: Context) {
        val request = OneTimeWorkRequestBuilder<ReminderSyncWorker>().build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            ONESHOT_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }
}
