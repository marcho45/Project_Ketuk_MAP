package com.chat.ketukprojectmap.data.nativehelper

import android.Manifest
import android.annotation.SuppressLint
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
import com.chat.ketukprojectmap.MainActivity
import com.chat.ketukprojectmap.R

/**
 * Pengelola Local Notifications Android dengan 2 channel:
 * - [CHANNEL_ALERTS] (IMPORTANCE_HIGH) untuk peringatan darurat L2/L3.
 * - [CHANNEL_CHECKIN] (IMPORTANCE_DEFAULT) untuk sapaan/konfirmasi harian L1.
 * Aman terhadap runtime permission `POST_NOTIFICATIONS` di Android 13+.
 */
object KetukNotificationHelper {

    const val CHANNEL_ALERTS = "ketuk_alerts"
    const val CHANNEL_CHECKIN = "ketuk_checkin"

    fun ensureChannels(context: Context) {
        val manager = context.applicationContext
            .getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        val alertsChannel = NotificationChannel(
            CHANNEL_ALERTS,
            "Peringatan Darurat Ketuk (L2/L3)",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Peringatan mendesak ketika Oma/Opa membutuhkan bantuan atau pengecekan Penjaga."
            enableVibration(true)
        }

        val checkinChannel = NotificationChannel(
            CHANNEL_CHECKIN,
            "Sapaan & Kabar Harian (L1)",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Kabar aktivitas harian dan sapaan mandiri dari perangkat Oma/Opa."
        }

        manager.createNotificationChannel(alertsChannel)
        manager.createNotificationChannel(checkinChannel)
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

    @SuppressLint("MissingPermission")
    fun showAlertNotification(
        context: Context,
        title: String,
        body: String,
        isUrgent: Boolean,
        notificationId: Int = (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
    ) {
        val appContext = context.applicationContext
        ensureChannels(appContext)
        if (!hasNotificationPermission(appContext)) return

        val channelId = if (isUrgent) CHANNEL_ALERTS else CHANNEL_CHECKIN
        val openAppIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            notificationId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(appContext, channelId)
            .setSmallIcon(R.drawable.logo_ketuk)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(
                if (isUrgent) NotificationCompat.PRIORITY_HIGH
                else NotificationCompat.PRIORITY_DEFAULT
            )
            .setCategory(
                if (isUrgent) NotificationCompat.CATEGORY_ALARM
                else NotificationCompat.CATEGORY_MESSAGE
            )
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(appContext).notify(notificationId, notification)
        }
    }
}
