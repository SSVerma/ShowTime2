package com.ssverma.core.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import coil.imageLoader
import coil.request.ImageRequest
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.runBlocking
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ShowTimeNotificationManager @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    companion object {
        const val CHANNEL_ID_GENERAL = "general_notifications"
        const val CHANNEL_ID_REMINDERS = "airing_reminders"
        private val notificationIdCounter =
            AtomicInteger((System.currentTimeMillis() and 0x7FFFFFFF).toInt())
    }

    fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val generalChannel = NotificationChannel(
                CHANNEL_ID_GENERAL,
                "General",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "General notifications from ShowTime"
            }

            val remindersChannel = NotificationChannel(
                CHANNEL_ID_REMINDERS,
                "Releases & Airing Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Reminders for new TV episodes and movie releases"
                enableVibration(true)
            }

            notificationManager.createNotificationChannel(generalChannel)
            notificationManager.createNotificationChannel(remindersChannel)
        }
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showReminderNotification(
        title: String?,
        message: String?,
        imageUrl: String? = null,
        deepLink: String? = null
    ) {
        val builder = NotificationCompat.Builder(context, CHANNEL_ID_REMINDERS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)

        if (!imageUrl.isNullOrBlank()) {
            val bitmap = fetchBitmap(imageUrl)
            if (bitmap != null) {
                builder.setLargeIcon(bitmap)
                builder.setStyle(
                    NotificationCompat.BigPictureStyle()
                        .bigPicture(bitmap)
                        .bigLargeIcon(null as Bitmap?)
                )
            }
        }

        val notificationId = notificationIdCounter.incrementAndGet()
        builder.setContentIntent(
            createPendingIntent(
                deepLink = deepLink,
                requestCode = notificationId
            )
        )

        notificationManager.notify(notificationId, builder.build())
    }

    fun showNotification(
        title: String?,
        message: String?,
        imageUrl: String? = null,
        deepLink: String? = null
    ) {
        val builder = NotificationCompat.Builder(context, CHANNEL_ID_GENERAL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)

        if (!imageUrl.isNullOrBlank()) {
            val bitmap = fetchBitmap(imageUrl)
            if (bitmap != null) {
                builder.setLargeIcon(bitmap)
                builder.setStyle(
                    NotificationCompat.BigPictureStyle()
                        .bigPicture(bitmap)
                        .bigLargeIcon(null as Bitmap?)
                )
            }
        }

        val notificationId = notificationIdCounter.incrementAndGet()
        builder.setContentIntent(
            createPendingIntent(
                deepLink = deepLink,
                requestCode = notificationId
            )
        )

        notificationManager.notify(notificationId, builder.build())
    }

    private fun createPendingIntent(deepLink: String?, requestCode: Int): PendingIntent {
        if (!deepLink.isNullOrBlank()) {
            try {
                val intent = Intent(
                    Intent.ACTION_VIEW,
                    deepLink.toUri()
                ).apply {
                    setPackage(context.packageName)
                    addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }

                return PendingIntent.getActivity(
                    context,
                    requestCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            } catch (_: Exception) {
                // Fallback to default app launch intent
            }
        }

        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        return PendingIntent.getActivity(
            context,
            requestCode,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun fetchBitmap(url: String): Bitmap? {
        return try {
            runBlocking {
                val request = ImageRequest.Builder(context)
                    .data(url)
                    .build()
                val result = context.imageLoader.execute(request)
                (result.drawable as? BitmapDrawable)?.bitmap
            }
        } catch (e: Exception) {
            null
        }
    }
}
