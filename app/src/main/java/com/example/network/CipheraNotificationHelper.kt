package com.example.network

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
import com.example.MainActivity
import com.example.R

/**
 * 100% Google-free local notification dispatcher for incoming encrypted messages and calls.
 */
class CipheraNotificationHelper(private val context: Context) {

    companion object {
        private const val CHANNEL_MESSAGES = "ciphera_messages"
        private const val CHANNEL_CALLS = "ciphera_calls"
    }

    init {
        ensureChannels()
    }

    private fun ensureChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val msgChannel = NotificationChannel(
                CHANNEL_MESSAGES,
                "Encrypted Messages",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Incoming end-to-end encrypted messages"
            }
            val callChannel = NotificationChannel(
                CHANNEL_CALLS,
                "Encrypted Calls",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Incoming end-to-end encrypted voice and video calls"
            }
            nm.createNotificationChannel(msgChannel)
            nm.createNotificationChannel(callChannel)
        }
    }

    fun notifyIncomingMessage(roomTitle: String, senderHandle: String, preview: String) {
        if (!canPostNotifications()) return
        val pendingIntent = buildLaunchIntent()
        val notification = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(roomTitle)
            .setContentText("@$senderHandle: $preview")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(roomTitle.hashCode(), notification)
        } catch (_: SecurityException) {
        }
    }

    fun notifyIncomingCall(roomTitle: String, callerHandle: String, isVideo: Boolean) {
        if (!canPostNotifications()) return
        val pendingIntent = buildLaunchIntent()
        val label = if (isVideo) "Incoming encrypted video call" else "Incoming encrypted voice call"
        val notification = NotificationCompat.Builder(context, CHANNEL_CALLS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("$label • $roomTitle")
            .setContentText("From @$callerHandle — tap to answer")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(9901, notification)
        } catch (_: SecurityException) {
        }
    }

    private fun buildLaunchIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun canPostNotifications(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        }
        return true
    }
}
