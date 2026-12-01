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
 * مستقبل مراقبة تثبيت وإزالة التطبيقات (PackageMonitorReceiver)
 * - عند تثبيت تطبيق جديد: يضيفه إلى قاعدة البيانات بحالة "قيد الانتظار" (Pending)
 *   مع منع اتصاله مؤقتاً وإرسال إشعار، وعند محاولته الاتصال يظهر إشعار فوري للمستخدم.
 * - عند إلغاء تثبيت تطبيق: يحذف قاعدته تلقائياً من قاعدة البيانات.
 */
class PackageMonitorReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val pkgName = intent.data?.schemeSpecificPart ?: return
        val isReplacing = intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)
        if (isReplacing) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = FirewallDatabase.getInstance(context.applicationContext).firewallDao()
                val repository = FirewallRepository(context.applicationContext, dao)

                when (action) {
                    Intent.ACTION_PACKAGE_ADDED -> {
                        val rule = repository.registerNewlyInstalledApp(pkgName)
                        if (rule != null) {
                            FirewallNotificationHelper.notifyNewAppInstalled(
                                context = context.applicationContext,
                                packageName = rule.packageName,
                                appName = rule.appName
                            )
                            if (MyVpnService.telemetryState.value.isRunning) {
                                context.startService(
                                    Intent(context, MyVpnService::class.java).apply {
                                        this.action = MyVpnService.ACTION_RELOAD_RULES
                                    }
                                )
                            }
                        }
                    }

                    Intent.ACTION_PACKAGE_REMOVED -> {
                        repository.removeUninstalledApp(pkgName)
                        if (MyVpnService.telemetryState.value.isRunning) {
                            context.startService(
                                Intent(context, MyVpnService::class.java).apply {
                                    this.action = MyVpnService.ACTION_RELOAD_RULES
                                }
                            )
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
