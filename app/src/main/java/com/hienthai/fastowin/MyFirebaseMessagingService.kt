package com.hienthai.fastowin

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.hienthai.fastowin.platform.normalizePushToken

internal const val PUSH_DESTINATION = "destination"
internal const val PUSH_INBOX_PATH = "/notifications"
internal const val PUSH_CARD_EVENT_PATH = "/card-event"
/** Push destinations the app opens directly when tapped; others just open the app. */
internal val PUSH_ROUTED_PATHS = listOf(PUSH_INBOX_PATH, PUSH_CARD_EVENT_PATH)

class MyFirebaseMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        normalizePushToken(token)?.let { freshToken ->
            getSharedPreferences(FCM_PREFERENCES, Context.MODE_PRIVATE)
                .edit().putString(FCM_TOKEN, freshToken).apply()
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        val notification = remoteMessage.notification ?: return
        
        if (!NotificationManagerCompat.from(this).areNotificationsEnabled()) return

        val channelId = "fast_to_win_channel"
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(channelId, "Fast To Win Notifications", NotificationManager.IMPORTANCE_DEFAULT)
        notificationManager.createNotificationChannel(channel)

        val destination = remoteMessage.data[PUSH_DESTINATION]?.takeIf { it in PUSH_ROUTED_PATHS }
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            destination?.let { putExtra(PUSH_DESTINATION, it) }
        }
        val pendingIntent = PendingIntent.getActivity(
            this, PUSH_ROUTED_PATHS.indexOf(destination) + 1, intent, PendingIntent.FLAG_IMMUTABLE
        )
        
        val builder = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(notification.title)
            .setContentText(notification.body)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            
        notificationManager.notify(System.currentTimeMillis().toInt(), builder.build())
    }
}
