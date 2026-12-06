package com.receiptsense.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Fires when an alarm is due and posts the deadline notification. */
@AndroidEntryPoint
class ReminderReceiver : BroadcastReceiver() {

    @Inject
    lateinit var notificationHelper: NotificationHelper

    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
        val deadlineId = intent.getLongExtra(EXTRA_DEADLINE_ID, -1L)
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Deadline approaching"
        val body = intent.getStringExtra(EXTRA_BODY) ?: ""
        if (reminderId <= 0) return
        notificationHelper.showReminder(reminderId, deadlineId, title, body)
    }

    companion object {
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        const val EXTRA_DEADLINE_ID = "extra_deadline_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_BODY = "extra_body"
    }
}

/** Handles the notification actions: mark handled, or come back tomorrow. */
@AndroidEntryPoint
class ReminderActionReceiver : BroadcastReceiver() {

    @Inject
    lateinit var deadlineRepository: com.receiptsense.data.repository.DeadlineRepository

    @Inject
    lateinit var notificationHelper: NotificationHelper

    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getLongExtra(ReminderReceiver.EXTRA_REMINDER_ID, -1L)
        val deadlineId = intent.getLongExtra(ReminderReceiver.EXTRA_DEADLINE_ID, -1L)
        val action = intent.action
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                if (deadlineId > 0) {
                    when (action) {
                        ACTION_MARK_HANDLED -> deadlineRepository.markHandled(deadlineId)
                        ACTION_SNOOZE -> deadlineRepository.snooze(deadlineId, days = 1)
                    }
                }
            } finally {
                if (reminderId > 0) notificationHelper.cancel(reminderId)
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_MARK_HANDLED = "com.receiptsense.action.MARK_HANDLED"
        const val ACTION_SNOOZE = "com.receiptsense.action.SNOOZE"
    }
}
