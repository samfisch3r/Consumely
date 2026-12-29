package com.android.consumely.util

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
import com.android.consumely.MainActivity
import com.android.consumely.R
import com.android.consumely.data.local.AppDatabase
import com.android.consumely.data.local.model.LocationType
import com.android.consumely.data.local.preferences.SettingsManager
import com.android.consumely.ui.inventory.ItemStatusGroup
import com.android.consumely.ui.inventory.calculateItemStatusGroup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

object NotificationHelper {

    private const val CHANNEL_ID = "consumely_expiry_channel"

    fun createNotificationChannel(context: Context) {
        val name = context.getString(R.string.notification_channel_name)
        val descriptionText = context.getString(R.string.notification_channel_desc)
        val channel = NotificationChannel(
            CHANNEL_ID,
            name,
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = descriptionText
        }
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)
    }

    suspend fun checkAndNotifyExpiringItems(context: Context) = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                return@withContext
            }
        }

        createNotificationChannel(context)

        val db = AppDatabase.getDatabase(context)
        val itemsWithLoc = db.itemDao().getAllItemsWithLocationFlow().first()

        val yellowMonths = SettingsManager.DEFAULT_YELLOW_MONTHS
        val redMonths = SettingsManager.DEFAULT_RED_MONTHS

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        for (itemWithLoc in itemsWithLoc) {
            val item = itemWithLoc.item
            val location = itemWithLoc.location

            if (!item.hasNotifiedExpiry) {
                val statusGroup = calculateItemStatusGroup(
                    expiryDate = item.expiryDate,
                    dateAdded = item.dateAdded,
                    locationType = location.type,
                    yellowMonths = yellowMonths,
                    redMonths = redMonths
                )

                val isFreezerRule = item.expiryDate == null && location.type == LocationType.FREEZER
                val message = when (statusGroup) {
                    ItemStatusGroup.EXPIRED -> if (isFreezerRule) {
                        context.resources.getQuantityString(R.plurals.status_freezer_months, redMonths, redMonths)
                    } else {
                        context.getString(R.string.status_expired)
                    }
                    ItemStatusGroup.EXPIRING_SOON -> if (isFreezerRule) {
                        context.resources.getQuantityString(R.plurals.status_freezer_months, yellowMonths, yellowMonths)
                    } else {
                        context.getString(R.string.status_expiring_soon)
                    }
                    ItemStatusGroup.FRESH -> null
                }

                if (message != null) {
                    val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                        .setSmallIcon(R.drawable.ic_stat_consumely)
                        .setContentTitle(item.name)
                        .setContentText(message)
                        .setContentIntent(pendingIntent)
                        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                        .setAutoCancel(true)

                    val notificationId = item.id.hashCode()
                    try {
                        NotificationManagerCompat.from(context).notify(notificationId, builder.build())
                        db.itemDao().updateHasNotifiedExpiry(item.id, true)
                    } catch (_: SecurityException) {
                        // Notification permission may have been revoked between check and notify
                    }
                }
            }
        }
    }
}
