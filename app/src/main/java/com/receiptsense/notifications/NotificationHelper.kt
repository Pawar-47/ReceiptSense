package com.receiptsense.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.receiptsense.MainActivity
import com.receiptsense.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

object NotificationChannels {
    const val REMINDERS = "deadline_reminders"

    fun ensure(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            REMINDERS,
            "Deadline reminders",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Return windows, warranties and other purchase deadlines"
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }
}

@Singleton
class NotificationHelper @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    fun canPost(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun showReminder(reminderId: Long, deadlineId: Long, title: String, body: String) {
        if (!canPost()) return
        NotificationChannels.ensure(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_DEADLINE_ID, deadlineId)
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            reminderId.toInt(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val handled = PendingIntent.getBroadcast(
            context,
            (reminderId * 10 + 1).toInt(),
            actionIntent(ReminderActionReceiver.ACTION_MARK_HANDLED, reminderId, deadlineId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val snooze = PendingIntent.getBroadcast(
            context,
            (reminderId * 10 + 2).toInt(),
            actionIntent(ReminderActionReceiver.ACTION_SNOOZE, reminderId, deadlineId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, NotificationChannels.REMINDERS)
            .setSmallIcon(R.drawable.ic_stat_receipt)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .addAction(0, "Mark handled", handled)
            .addAction(0, "Remind tomorrow", snooze)
            .build()

        NotificationManagerCompat.from(context).notify(reminderId.toInt(), notification)
    }

    fun cancel(notificationId: Long) {
        NotificationManagerCompat.from(context).cancel(notificationId.toInt())
    }

    private fun actionIntent(action: String, reminderId: Long, deadlineId: Long): Intent =
        Intent(context, ReminderActionReceiver::class.java).apply {
            this.action = action
            putExtra(ReminderReceiver.EXTRA_REMINDER_ID, reminderId)
            putExtra(ReminderReceiver.EXTRA_DEADLINE_ID, deadlineId)
        }

    companion object {
        const val EXTRA_DEADLINE_ID = "extra_deadline_id"
    }
}
