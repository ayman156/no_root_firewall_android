package com.ayman.norootfirewall.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ayman.norootfirewall.data.FirewallDatabase
import com.ayman.norootfirewall.data.FirewallRepository
import com.ayman.norootfirewall.vpn.FirewallNotificationHelper
import com.ayman.norootfirewall.vpn.MyVpnService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * مستقبل إجراءات الإشعارات الفورية (FirewallActionReceiver)
 * يعالج نقر المستخدم على أزرار "سماح" أو "منع" مباشرة من الإشعار
 * دون الحاجة لفتح التطبيق بالكامل.
 */
class FirewallActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_ALLOW_APP = "com.ayman.norootfirewall.action.ALLOW_APP"
        const val ACTION_DENY_APP = "com.ayman.norootfirewall.action.DENY_APP"
        const val EXTRA_PACKAGE_NAME = "extra_package_name"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    }

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val pkgName = intent.getStringExtra(EXTRA_PACKAGE_NAME) ?: return
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)

        val allow = action == ACTION_ALLOW_APP
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = FirewallDatabase.getInstance(context.applicationContext).firewallDao()
                val repository = FirewallRepository(context.applicationContext, dao)
                val rule = dao.getAppRuleByPackage(pkgName)
                if (rule != null) {
                    repository.resolvePendingApp(
                        rule = rule,
                        allowWifi = allow,
                        allowMobile = allow
                    )
                    if (MyVpnService.telemetryState.value.isRunning) {
                        context.startService(
                            Intent(context, MyVpnService::class.java).apply {
                                this.action = MyVpnService.ACTION_RELOAD_RULES
                            }
                        )
                    }
                }
                if (notificationId != -1) {
                    FirewallNotificationHelper.cancelNotification(context.applicationContext, notificationId)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
