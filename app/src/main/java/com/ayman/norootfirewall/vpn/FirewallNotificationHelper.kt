package com.ayman.norootfirewall.vpn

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
import com.ayman.norootfirewall.MainActivity
import com.ayman.norootfirewall.R
import com.ayman.norootfirewall.receiver.FirewallActionReceiver
import java.util.concurrent.ConcurrentHashMap

/**
 * مساعد الإشعارات الفورية للجدار الناري (FirewallNotificationHelper)
 * مسؤول عن:
 * 1. تنبيه المستخدم فوراً عند محاولة تطبيق مثبّت حديثاً (أو قيد الانتظار) الاتصال بالإنترنت،
 *    مع أزرار سريعة داخل الإشعار لـ "سماح" أو "منع" مباشرة.
 * 2. تنبيه المستخدم عند رصد نشاط جديد لتطبيق مُفعّلة له ميزة "مراقبة السلوك".
 */
object FirewallNotificationHelper {

    const val ALERTS_CHANNEL_ID = "noroot_firewall_alerts_channel"
    const val EXTRA_OPEN_TAB = "extra_open_tab"
    const val EXTRA_MONITOR_PACKAGE = "extra_monitor_package"

    private val lastAlertTimestampByPkg = ConcurrentHashMap<String, Long>()
    private val lastMonitoredAlertByFlow = ConcurrentHashMap<String, Long>()

    fun ensureAlertChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(ALERTS_CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    ALERTS_CHANNEL_ID,
                    context.getString(R.string.vpn_alerts_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "تنبيهات محاولة اتصال التطبيقات الجديدة والنشاط الشبكي للتطبيقات المُراقَبة"
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    private fun canPostNotifications(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    /**
     * إظهار إشعار تفاعلي عند محاولة تطبيق جديد أو قيد الانتظار الاتصال بالإنترنت
     */
    fun notifyNewAppConnectionAttempt(
        context: Context,
        packageName: String,
        appName: String,
        destIp: String,
        destPort: Int,
        protocol: String
    ) {
        if (!canPostNotifications(context)) return

        val now = System.currentTimeMillis()
        val lastTime = lastAlertTimestampByPkg[packageName] ?: 0L
        if (now - lastTime < 12_000L) return
        lastAlertTimestampByPkg[packageName] = now

        ensureAlertChannel(context)
        val notificationId = notificationIdForPackage(packageName)

        val openPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_TAB, "pending")
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val allowPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId + 1,
            Intent(context, FirewallActionReceiver::class.java).apply {
                action = FirewallActionReceiver.ACTION_ALLOW_APP
                putExtra(FirewallActionReceiver.EXTRA_PACKAGE_NAME, packageName)
                putExtra(FirewallActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val denyPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId + 2,
            Intent(context, FirewallActionReceiver::class.java).apply {
                action = FirewallActionReceiver.ACTION_DENY_APP
                putExtra(FirewallActionReceiver.EXTRA_PACKAGE_NAME, packageName)
                putExtra(FirewallActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, ALERTS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("طلب اتصال بالإنترنت: $appName")
            .setContentText("يحاول الاتصال بـ $destIp:$destPort ($protocol)")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "التطبيق الجديد «$appName» يحاول الاتصال بالإنترنت عبر $protocol إلى العنوان $destIp:$destPort. يمكنك السماح أو المنع مباشرة."
                )
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openPendingIntent)
            .addAction(
                android.R.drawable.ic_input_add,
                context.getString(R.string.allow_action),
                allowPendingIntent
            )
            .addAction(
                android.R.drawable.ic_delete,
                context.getString(R.string.deny_action),
                denyPendingIntent
            )
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(notificationId, notification)
    }

    /**
     * إظهار تنبيه عند تثبيت تطبيق جديد على الجهاز ووضعه تحت الحماية المسبقة
     */
    fun notifyNewAppInstalled(
        context: Context,
        packageName: String,
        appName: String
    ) {
        if (!canPostNotifications(context)) return
        ensureAlertChannel(context)
        val notificationId = notificationIdForPackage(packageName)

        val openPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_TAB, "pending")
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val allowPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId + 1,
            Intent(context, FirewallActionReceiver::class.java).apply {
                action = FirewallActionReceiver.ACTION_ALLOW_APP
                putExtra(FirewallActionReceiver.EXTRA_PACKAGE_NAME, packageName)
                putExtra(FirewallActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val denyPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId + 2,
            Intent(context, FirewallActionReceiver::class.java).apply {
                action = FirewallActionReceiver.ACTION_DENY_APP
                putExtra(FirewallActionReceiver.EXTRA_PACKAGE_NAME, packageName)
                putExtra(FirewallActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, ALERTS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("تم تثبيت تطبيق جديد: $appName")
            .setContentText("تم وضعه قيد الانتظار لحمايتك عند محاولة الاتصال بالإنترنت")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openPendingIntent)
            .addAction(
                android.R.drawable.ic_input_add,
                context.getString(R.string.allow_action),
                allowPendingIntent
            )
            .addAction(
                android.R.drawable.ic_delete,
                context.getString(R.string.deny_action),
                denyPendingIntent
            )
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(notificationId, notification)
    }

    /**
     * تنبيه نشاط لتطبيق مُفعّلة له ميزة "مراقبة السلوك"
     */
    fun notifyMonitoredAppActivity(
        context: Context,
        packageName: String,
        appName: String,
        destIp: String,
        destPort: Int,
        protocol: String,
        isAllowed: Boolean
    ) {
        if (!canPostNotifications(context)) return

        val flowKey = "$packageName:$destIp:$destPort"
        val now = System.currentTimeMillis()
        val last = lastMonitoredAlertByFlow[flowKey] ?: 0L
        if (now - last < 20_000L) return
        lastMonitoredAlertByFlow[flowKey] = now

        ensureAlertChannel(context)
        val notificationId = 50_000 + (packageName.hashCode() and 0x7FFF)

        val openMonitorIntent = PendingIntent.getActivity(
            context,
            notificationId,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_TAB, "logs")
                putExtra(EXTRA_MONITOR_PACKAGE, packageName)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val statusAr = if (isAllowed) "اتصال مسموح" else "اتصال مرفوض"
        val notification = NotificationCompat.Builder(context, ALERTS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("مراقبة سلوك: $appName")
            .setContentText("$statusAr ← $destIp:$destPort ($protocol)")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openMonitorIntent)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(notificationId, notification)
    }

    fun cancelNotification(context: Context, notificationId: Int) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(notificationId)
    }

    private fun notificationIdForPackage(packageName: String): Int {
        return 20_000 + (packageName.hashCode() and 0x3FFF) * 4
    }
}
