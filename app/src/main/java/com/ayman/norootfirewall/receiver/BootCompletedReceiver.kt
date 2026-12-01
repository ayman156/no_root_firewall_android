package com.ayman.norootfirewall.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import com.ayman.norootfirewall.data.FirewallPreferences
import com.ayman.norootfirewall.vpn.MyVpnService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * مستقبل إقلاع الجهاز (BootCompletedReceiver)
 * يقوم بتشغيل خدمة `MyVpnService` تلقائياً عند إعادة تشغيل الهاتف إذا قام المستخدم
 * بتفعيل خيار "تشغيل تلقائي عند تشغيل الجوال" (Auto-start on boot).
 */
class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != "android.intent.action.QUICKBOOT_POWERON" &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = FirewallPreferences(context.applicationContext)
                val shouldAutoStart = prefs.isAutoStartOnBoot()
                // لا يمكن تشغيل VpnService في الخلفية إلا إذا كان المستخدم قد منح موافقة الـ VPN مسبقاً
                val vpnPrepared = VpnService.prepare(context) == null

                if (shouldAutoStart && vpnPrepared) {
                    val serviceIntent = Intent(context, MyVpnService::class.java).apply {
                        this.action = MyVpnService.ACTION_START_VPN
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        context.startForegroundService(serviceIntent)
                    } else {
                        context.startService(serviceIntent)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
