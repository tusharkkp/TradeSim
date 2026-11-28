package com.mit.tradesim.core.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.mit.tradesim.MainActivity
import com.mit.tradesim.R

class TradeSimFirebaseMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "New FCM Registration Token: $token")
        // Automatically subscribe device to universal price alert broadcast topic
        FirebaseMessaging.getInstance().subscribeToTopic("price_alerts")
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    Log.d(TAG, "Subscribed to FCM topic: price_alerts")
                }
            }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        Log.d(TAG, "FCM Message Received from: ${remoteMessage.from}")

        // Extract title & body from Notification or Data payload
        val title = remoteMessage.notification?.title
            ?: remoteMessage.data["title"]
            ?: "Price Alert"

        val body = remoteMessage.notification?.body
            ?: remoteMessage.data["body"]
            ?: "A stock has reached your target price alert threshold."

        val symbol = remoteMessage.data["symbol"] ?: ""

        showPriceAlertNotification(title, body, symbol)
    }

    private fun showPriceAlertNotification(title: String, body: String, symbol: String) {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Create High-Priority Notification Channel for Price Alerts (Android 8.0+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Real-time alerts when stock prices cross your target thresholds"
                enableLights(true)
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }

        // Tap action: open app MainActivity
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (symbol.isNotEmpty()) {
                putExtra("alert_symbol", symbol)
            }
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            System.currentTimeMillis().toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val notificationId = (System.currentTimeMillis() % 100000).toInt()
        notificationManager.notify(notificationId, notification)
    }

    companion object {
        private const val TAG = "TradeSimFCM"
        const val CHANNEL_ID = "price_alerts"
        const val CHANNEL_NAME = "Stock Price Alerts"

        /**
         * Utility to ensure the notification channel exists and device is subscribed to price alerts.
         */
        fun initialize(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Real-time alerts when stock prices cross your target thresholds"
                    enableLights(true)
                    enableVibration(true)
                }
                notificationManager.createNotificationChannel(channel)
            }

            // Ensure subscribed to price_alerts topic
            FirebaseMessaging.getInstance().subscribeToTopic("price_alerts")
        }
    }
}
