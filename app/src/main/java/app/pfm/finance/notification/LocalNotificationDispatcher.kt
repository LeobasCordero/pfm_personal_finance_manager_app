package app.pfm.finance.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import app.pfm.finance.MainActivity
import app.pfm.finance.R
import app.pfm.finance.domain.model.ReminderDigest
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalNotificationDispatcher @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun dispatchReminderDigest(digest: ReminderDigest) {
        if (!digest.hasAnyReminder || !hasNotificationPermission()) return

        val notificationManager = context.getSystemService(NotificationManager::class.java)
        val parts = buildBodyParts(digest)
        if (notificationManager != null && parts.isNotEmpty()) {
            ensureChannel(notificationManager)
            val title = context.getString(R.string.notification_reminders_title)
            val body = parts.joinToString(separator = "\n")
            val contentIntent = createMainActivityPendingIntent()

            val notification = NotificationCompat.Builder(context, REMINDERS_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setContentTitle(title)
                .setContentText(parts.first())
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .build()

            notificationManager.notify(REMINDER_NOTIFICATION_ID, notification)
        }
    }

    private fun hasNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun ensureChannel(notificationManager: NotificationManager) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            REMINDERS_CHANNEL_ID,
            context.getString(R.string.notification_channel_reminders_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.notification_channel_reminders_description)
        }
        notificationManager.createNotificationChannel(channel)
    }

    private fun buildBodyParts(digest: ReminderDigest): List<String> = buildList {
        if (digest.duePayments.isNotEmpty()) {
            add(context.getString(R.string.notification_reminders_payments, digest.duePayments.size))
        }
        if (digest.goalsNeedingContributionCount > 0) {
            add(
                context.getString(
                    R.string.notification_reminders_goals,
                    digest.goalsNeedingContributionCount,
                ),
            )
        }
        if (digest.monthRolloverPending) {
            add(context.getString(R.string.notification_reminders_rollover))
        }
    }

    private fun createMainActivityPendingIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            REMINDER_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val REMINDERS_CHANNEL_ID: String = "pfm_reminders"
        private const val REMINDER_NOTIFICATION_ID: Int = 1001
        private const val REMINDER_REQUEST_CODE: Int = 1001
    }
}
