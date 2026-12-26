package com.example.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class MovieBoxMessagingService : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val title = message.notification?.title
            ?: message.data["title"]
            ?: "New MovieBox Release"
        val body = message.notification?.body
            ?: message.data["body"]
            ?: "A new title is now available."
        showReleaseNotification(title, body, message.data)
    }

    private fun showReleaseNotification(
        title: String,
        body: String,
        data: Map<String, String>,
    ) {
        val channelId = "moviebox_new_releases"
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    channelId,
                    "New Releases",
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = "Notifications for newly released movies, series and anime"
                },
            )
        }

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            data["contentId"]?.let { putExtra("contentId", it) }
            data["contentType"]?.let { putExtra("contentType", it) }
            data["title"]?.let { putExtra("notificationTitle", it) }
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            (data["contentId"] ?: title).hashCode(),
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(this)
                .notify((data["contentId"] ?: System.currentTimeMillis().toString()).hashCode(), notification)
        } catch (_: SecurityException) {
            // Android 13+ may block display until the user grants notification permission.
        }
    }
}
