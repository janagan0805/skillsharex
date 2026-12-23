package com.example.skillsharex.utils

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
import com.example.skillsharex.MainActivity
import com.example.skillsharex.R
import com.example.skillsharex.model.NotificationItem
import com.example.skillsharex.network.AuthApiClient

/**
 * Reuses the existing SkillShareX PHP notification backend (api/notifications/get_notifications.php)
 * to display new unread notifications in the Android status bar while the app is active.
 *
 * NOTE: Background/app-closed push delivery requires Firebase Cloud Messaging (google-services.json
 * + server-side HTTP v1 credentials), which is not yet provisioned in this workspace.
 */
object NotificationDisplayHelper {

    private const val CHANNEL_ID = "skillsharex_updates"
    private const val CHANNEL_NAME = "SkillShareX Updates"
    private const val CHANNEL_DESC = "Course, learning approval, session, and community notifications"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = CHANNEL_DESC
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    suspend fun syncAndShowNewNotifications(context: Context) {
        val session = SessionManager(context)
        val userId = session.getUserId()
        if (userId <= 0 || !session.isNotificationsEnabled()) return
        if (!hasNotificationPermission(context)) return

        ensureChannel(context)

        try {
            val res = AuthApiClient.api.getNotifications(userId)
            val body = res.body()
            if (!res.isSuccessful || body == null || !body.success) return

            val unread = body.data.orEmpty()
                .filter { !it.is_read }
                .sortedBy { it.id }

            if (unread.isEmpty()) return

            val lastSeenId = session.getLastSeenNotificationId(userId)
            // First sync on a fresh login records the watermark without spamming old history
            if (lastSeenId == 0) {
                session.saveLastSeenNotificationId(unread.maxOf { it.id }, userId)
                return
            }

            val freshItems = unread.filter { it.id > lastSeenId }
            if (freshItems.isEmpty()) return

            freshItems.takeLast(3).forEach { item ->
                showLocalNotification(context, userId, item)
            }
            session.saveLastSeenNotificationId(freshItems.maxOf { it.id }, userId)
        } catch (_: Exception) {
            // Silent fail on transient network error
        }
    }

    private fun showLocalNotification(
        context: Context,
        userId: Int,
        item: NotificationItem
    ) {
        if (!hasNotificationPermission(context)) return

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("notif_user_id", userId)
            putExtra("notif_target_type", item.target_type ?: "")
            putExtra("notif_target_id", item.target_id ?: 0)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            item.id,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.logo)
            .setContentTitle(item.title)
            .setContentText(item.message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(item.message))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        try {
            NotificationManagerCompat.from(context).notify(item.id, builder.build())
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }
}
