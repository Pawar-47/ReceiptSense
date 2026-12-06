package com.receiptsense

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.receiptsense.notifications.NotificationChannels
import com.receiptsense.notifications.ReminderWork
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/**
 * Application entry point. ReceiptSense is local-first: the app boots and works
 * with no account and no network access.
 */
@HiltAndroidApp
class ReceiptSenseApp : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        NotificationChannels.ensure(this)
        ReminderWork.schedulePeriodic(this)
    }
}
