package com.ayman.norootfirewall.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.system.OsConstants
import android.util.Log
import androidx.core.app.NotificationCompat
import com.ayman.norootfirewall.MainActivity
import com.ayman.norootfirewall.R
import com.ayman.norootfirewall.data.AccessLogEntity
import com.ayman.norootfirewall.data.AppRuleEntity
import com.ayman.norootfirewall.data.FirewallDatabase
import com.ayman.norootfirewall.data.FirewallPreferences
import com.ayman.norootfirewall.data.GlobalFilterEntity
import com.ayman.norootfirewall.receiver.PackageMonitorReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.InetSocketAddress
import java.nio.ByteBuffer
import java.util.concurrent.ConcurrentHashMap

/**
 * نموذج اتصال حي في الوقت الفعلي (Live Connection Flow)
 * يُعرض في شاشة سجل حركة المرور اللحظية وفي شاشة مراقبة سلوك التطبيق.
 */
data class LiveConnectionInfo(
    val flowKey: String,
    val packageName: String,
    val appName: String,
    val protocol: String,
    val sourceIp: String,
    val sourcePort: Int,
    val destinationIp: String,
    val destinationPort: Int,
    val networkType: String,
    val isAllowed: Boolean,
    val isMonitored: Boolean,
    val matchedRule: String,
    val packetCount: Long = 1L,
    val bytesCount: Long = 0L,
    val firstSeenAt: Long = System.currentTimeMillis(),
    val lastSeenAt: Long = System.currentTimeMillis()
)

/**
 * إحصائيات وحالة خدمة الجدار الناري في الوقت الفعلي
 */
data class VpnTelemetryState(
    val isRunning: Boolean = false,
    val currentNetworkType: String = "Wi-Fi",
    val isWifiActive: Boolean = true,
    val inspectedPackets: Long = 0L,
    val allowedPackets: Long = 0L,
    val blockedPackets: Long = 0L,
    val totalBytesInspected: Long = 0L,
    val activeDisallowedAppsCount: Int = 0,
    val sessionStartedAt: Long = 0L,
    val lastPacketTimestamp: Long = 0L
)

/**
 * خدمة الجدار الناري الأساسية (MyVpnService) بدون صلاحيات الروت (No-Root Firewall)
 *
 * تدعم:
 * - تصفية حزم البيانات (TCP/UDP/ICMP) محلياً عبر نفق TUN.
 * - إرسال إشعار فوري للمستخدم عند محاولة تطبيق مثبّت حديثاً (أو قيد الانتظار) الاتصال بالإنترنت.
 * - تتبع الاتصالات الحية في الوقت الفعلي (`liveConnections`) ومراقبة سلوك التطبيقات المحددة (`isMonitored`).
 */
class MyVpnService : VpnService() {

    companion object {
        private const val TAG = "MyVpnService"
        const val ACTION_START_VPN = "com.ayman.norootfirewall.vpn.ACTION_START_VPN"
        const val ACTION_STOP_VPN = "com.ayman.norootfirewall.vpn.ACTION_STOP_VPN"
        const val ACTION_RELOAD_RULES = "com.ayman.norootfirewall.vpn.ACTION_RELOAD_RULES"

        private const val NOTIFICATION_CHANNEL_ID = "noroot_firewall_vpn_channel"
        private const val NOTIFICATION_ID = 1001

        private val _telemetryState = MutableStateFlow(VpnTelemetryState())
        val telemetryState: StateFlow<VpnTelemetryState> = _telemetryState.asStateFlow()

        private val liveFlowsMap = ConcurrentHashMap<String, LiveConnectionInfo>()
        private val _liveConnections = MutableStateFlow<List<LiveConnectionInfo>>(emptyList())
        val liveConnections: StateFlow<List<LiveConnectionInfo>> = _liveConnections.asStateFlow()

        fun clearLiveConnections() {
            liveFlowsMap.clear()
            _liveConnections.value = emptyList()
        }

        private fun publishLiveConnection(
            packageName: String,
            appName: String,
            packet: ParsedPacket,
            networkType: String,
            isAllowed: Boolean,
            isMonitored: Boolean,
            matchedRule: String
        ) {
            val now = System.currentTimeMillis()
            val flowKey = "$packageName|${packet.protocolName}|${packet.destinationIp}:${packet.destinationPort}"
            val existing = liveFlowsMap[flowKey]
            val updated = if (existing != null) {
                existing.copy(
                    sourceIp = packet.sourceIp,
                    sourcePort = packet.sourcePort,
                    networkType = networkType,
                    isAllowed = isAllowed,
                    isMonitored = isMonitored,
                    matchedRule = matchedRule,
                    packetCount = existing.packetCount + 1L,
                    bytesCount = existing.bytesCount + packet.totalLength,
                    lastSeenAt = now
                )
            } else {
                LiveConnectionInfo(
                    flowKey = flowKey,
                    packageName = packageName,
                    appName = appName,
                    protocol = packet.protocolName,
                    sourceIp = packet.sourceIp,
                    sourcePort = packet.sourcePort,
                    destinationIp = packet.destinationIp,
                    destinationPort = packet.destinationPort,
                    networkType = networkType,
                    isAllowed = isAllowed,
                    isMonitored = isMonitored,
                    matchedRule = matchedRule,
                    packetCount = 1L,
                    bytesCount = packet.totalLength.toLong(),
                    firstSeenAt = now,
                    lastSeenAt = now
                )
            }
            liveFlowsMap[flowKey] = updated

            // الحفاظ على أحدث 60 اتصالاً حياً مرتبة حسب آخر نشاط
            if (liveFlowsMap.size > 80) {
                val oldestKey = liveFlowsMap.values.minByOrNull { it.lastSeenAt }?.flowKey
                if (oldestKey != null) liveFlowsMap.remove(oldestKey)
            }
            _liveConnections.value = liveFlowsMap.values
                .sortedByDescending { it.lastSeenAt }
                .take(60)
        }

        /**
         * اختبار وتقييم حزمة بيانات مع تحديث سجل الدخول والاتصالات الحية وإرسال الإشعارات عند اللزوم
         */
        suspend fun evaluatePacketWithDatabase(
            context: Context,
            packet: ParsedPacket,
            packageName: String,
            appName: String
        ): Boolean {
            val db = FirewallDatabase.getInstance(context)
            val dao = db.firewallDao()
            val isWifi = _telemetryState.value.isWifiActive
            val netLabel = if (isWifi) "Wi-Fi" else "Mobile"

            val appRule = dao.getAppRuleByPackage(packageName)
            val isMonitoredApp = appRule?.isMonitored == true

            val enabledFilters = dao.getEnabledGlobalFiltersOnce()
            val preFilters = enabledFilters.filter { it.filterPhase == "PRE" }
            val postFilters = enabledFilters.filter { it.filterPhase == "POST" }

            // 1. فحص الفلاتر المسبقة (Pre-Filters)
            for (pre in preFilters) {
                if (PacketParser.matchesGlobalFilter(pre, packet, isWifi)) {
                    val allowed = pre.action == "ALLOW"
                    dao.incrementFilterHitCount(pre.id)
                    recordDecision(
                        context = context,
                        dao = dao,
                        packageName = packageName,
                        appName = appName,
                        packet = packet,
                        networkType = netLabel,
                        isAllowed = allowed,
                        isMonitored = isMonitoredApp,
                        reason = "فلتر مسبق: ${pre.title}"
                    )
                    return allowed
                }
            }

            // 2. فحص الفلاتر اللاحقة (Post-Filters)
            for (post in postFilters) {
                if (PacketParser.matchesGlobalFilter(post, packet, isWifi)) {
                    val allowed = post.action == "ALLOW"
                    dao.incrementFilterHitCount(post.id)
                    recordDecision(
                        context = context,
                        dao = dao,
                        packageName = packageName,
                        appName = appName,
                        packet = packet,
                        networkType = netLabel,
                        isAllowed = allowed,
                        isMonitored = isMonitoredApp,
                        reason = "فلتر لاحق: ${post.title}"
                    )
                    return allowed
                }
            }

            // 3. فحص قاعدة التطبيق (App Rule)
            val isAllowedByApp: Boolean
            val reasonText: String
            var triggerPendingNotification = false

            if (appRule == null) {
                // تطبيق جديد يحاول الاتصال لأول مرة -> وضعه في قائمة قيد الانتظار + إشعار فوري للمستخدم
                val newPendingRule = AppRuleEntity(
                    packageName = packageName,
                    uid = 0,
                    appName = appName,
                    isSystemApp = false,
                    allowWifi = false,
                    allowMobile = false,
                    isPending = true,
                    isConfiguredByUser = false,
                    isMonitored = true,
                    lastAttemptDestination = packet.destinationIp,
                    lastAttemptPort = packet.destinationPort,
                    lastAttemptProtocol = packet.protocolName,
                    lastAttemptTime = System.currentTimeMillis(),
                    blockedCount = 1,
                    totalBytes = packet.totalLength.toLong()
                )
                dao.upsertAppRule(newPendingRule)
                isAllowedByApp = false
                reasonText = "تطبيق جديد قيد الانتظار (بانتظار قرارك)"
                triggerPendingNotification = true
            } else if (appRule.isPending) {
                dao.markAppPendingAttempt(
                    packageName = packageName,
                    isPending = true,
                    destIp = packet.destinationIp,
                    destPort = packet.destinationPort,
                    protocol = packet.protocolName
                )
                isAllowedByApp = false
                reasonText = "قيد الانتظار (يحاول الاتصال بالإنترنت)"
                triggerPendingNotification = true
            } else {
                isAllowedByApp = if (isWifi) appRule.allowWifi else appRule.allowMobile
                reasonText = if (isAllowedByApp) {
                    "مسموح عبر $netLabel (قاعدة التطبيق)"
                } else {
                    "محظور عبر $netLabel (قاعدة التطبيق)"
                }
            }

            if (triggerPendingNotification) {
                FirewallNotificationHelper.notifyNewAppConnectionAttempt(
                    context = context.applicationContext,
                    packageName = packageName,
                    appName = appName,
                    destIp = packet.destinationIp,
                    destPort = packet.destinationPort,
                    protocol = packet.protocolName
                )
            }

            recordDecision(
                context = context,
                dao = dao,
                packageName = packageName,
                appName = appName,
                packet = packet,
                networkType = netLabel,
                isAllowed = isAllowedByApp,
                isMonitored = isMonitoredApp,
                reason = reasonText
            )
            return isAllowedByApp
        }

        private suspend fun recordDecision(
            context: Context,
            dao: com.ayman.norootfirewall.data.FirewallDao,
            packageName: String,
            appName: String,
            packet: ParsedPacket,
            networkType: String,
            isAllowed: Boolean,
            isMonitored: Boolean,
            reason: String
        ) {
            val now = System.currentTimeMillis()
            if (isAllowed) {
                dao.incrementAllowedCount(
                    packageName = packageName,
                    destIp = packet.destinationIp,
                    destPort = packet.destinationPort,
                    protocol = packet.protocolName,
                    packetSize = packet.totalLength,
                    timestamp = now
                )
            } else {
                dao.incrementBlockedCount(
                    packageName = packageName,
                    destIp = packet.destinationIp,
                    destPort = packet.destinationPort,
                    protocol = packet.protocolName,
                    packetSize = packet.totalLength,
                    timestamp = now
                )
            }

            dao.insertAccessLog(
                AccessLogEntity(
                    packageName = packageName,
                    appName = appName,
                    protocol = packet.protocolName,
                    sourceIp = packet.sourceIp,
                    sourcePort = packet.sourcePort,
                    destinationIp = packet.destinationIp,
                    destinationPort = packet.destinationPort,
                    networkType = networkType,
                    isAllowed = isAllowed,
                    matchedRule = reason,
                    packetSize = packet.totalLength,
                    timestamp = now
                )
            )

            publishLiveConnection(
                packageName = packageName,
                appName = appName,
                packet = packet,
                networkType = networkType,
                isAllowed = isAllowed,
                isMonitored = isMonitored,
                matchedRule = reason
            )

            if (isMonitored) {
                FirewallNotificationHelper.notifyMonitoredAppActivity(
                    context = context.applicationContext,
                    packageName = packageName,
                    appName = appName,
                    destIp = packet.destinationIp,
                    destPort = packet.destinationPort,
                    protocol = packet.protocolName,
                    isAllowed = isAllowed
                )
            }

            val current = _telemetryState.value
            _telemetryState.value = current.copy(
                inspectedPackets = current.inspectedPackets + 1,
                allowedPackets = current.allowedPackets + if (isAllowed) 1 else 0,
                blockedPackets = current.blockedPackets + if (isAllowed) 0 else 1,
                totalBytesInspected = current.totalBytesInspected + packet.totalLength,
                lastPacketTimestamp = now
            )
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var vpnInterface: ParcelFileDescriptor? = null
    private var packetLoopJob: Job? = null
    private var rulesObserverJob: Job? = null
    private var packageMonitorReceiver: PackageMonitorReceiver? = null

    @Volatile
    private var cachedRulesByUid: Map<Int, AppRuleEntity> = emptyMap()

    @Volatile
    private var cachedRulesByPkg: Map<String, AppRuleEntity> = emptyMap()

    @Volatile
    private var cachedPreFilters: List<GlobalFilterEntity> = emptyList()

    @Volatile
    private var cachedPostFilters: List<GlobalFilterEntity> = emptyList()

    // تسجيل فوري في السجل كل 600 مللي ثانية لنفس التدفق لعرض حركة المرور لحظياً بدون بطء
    private val recentFlowLogTimestamps = ConcurrentHashMap<String, Long>()

    private lateinit var connectivityManager: ConnectivityManager
    private lateinit var preferences: FirewallPreferences

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            val isWifi = networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
            val label = if (isWifi) "Wi-Fi" else "Mobile"
            val previousWifi = _telemetryState.value.isWifiActive
            _telemetryState.value = _telemetryState.value.copy(
                currentNetworkType = label,
                isWifiActive = isWifi
            )
            if (previousWifi != isWifi && _telemetryState.value.isRunning) {
                serviceScope.launch {
                    rebuildVpnInterfaceIfNeeded()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        preferences = FirewallPreferences(applicationContext)
        updateCurrentNetworkState()
        FirewallNotificationHelper.ensureAlertChannel(applicationContext)

        try {
            connectivityManager.registerDefaultNetworkCallback(networkCallback)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to register network callback", e)
        }

        // تسجيل مستقبل تثبيت وإزالة التطبيقات ديناميكياً أثناء عمل الخدمة لضمان الاستجابة الفورية على أندرويد 8+
        try {
            val pkgFilter = IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_ADDED)
                addAction(Intent.ACTION_PACKAGE_REMOVED)
                addDataScheme("package")
            }
            packageMonitorReceiver = PackageMonitorReceiver()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(packageMonitorReceiver, pkgFilter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(packageMonitorReceiver, pkgFilter)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to register PackageMonitorReceiver", e)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_VPN -> {
                stopFirewallVpn()
                return START_NOT_STICKY
            }
            ACTION_RELOAD_RULES -> {
                serviceScope.launch {
                    refreshInMemoryRulesCache()
                    rebuildVpnInterfaceIfNeeded()
                }
                return START_STICKY
            }
            else -> {
                startForegroundWithNotification()
                serviceScope.launch {
                    preferences.setVpnShouldRun(true)
                    refreshInMemoryRulesCache()
                    startFirewallVpn()
                    observeDatabaseRuleChanges()
                }
                return START_STICKY
            }
        }
    }

    private fun startForegroundWithNotification() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                getString(R.string.vpn_notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.vpn_notification_text_active)
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopVpnIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, MyVpnService::class.java).apply { action = ACTION_STOP_VPN },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification: Notification = NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.vpn_notification_title_active))
            .setContentText(getString(R.string.vpn_notification_text_active))
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .addAction(
                android.R.drawable.ic_media_pause,
                getString(R.string.btn_stop_vpn),
                stopVpnIntent
            )
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private suspend fun refreshInMemoryRulesCache() {
        val dao = FirewallDatabase.getInstance(applicationContext).firewallDao()
        val allApps = dao.getAllAppRulesOnce()
        cachedRulesByUid = allApps.associateBy { it.uid }
        cachedRulesByPkg = allApps.associateBy { it.packageName }

        val enabledFilters = dao.getEnabledGlobalFiltersOnce()
        cachedPreFilters = enabledFilters.filter { it.filterPhase == "PRE" }
        cachedPostFilters = enabledFilters.filter { it.filterPhase == "POST" }
    }

    private fun observeDatabaseRuleChanges() {
        if (rulesObserverJob?.isActive == true) return
        val dao = FirewallDatabase.getInstance(applicationContext).firewallDao()
        rulesObserverJob = serviceScope.launch {
            dao.observeAllAppRules().collect { rules ->
                cachedRulesByUid = rules.associateBy { it.uid }
                cachedRulesByPkg = rules.associateBy { it.packageName }
            }
        }
        serviceScope.launch {
            dao.observeAllGlobalFilters().collect { filters ->
                val enabled = filters.filter { it.enabled }
                cachedPreFilters = enabled.filter { it.filterPhase == "PRE" }
                cachedPostFilters = enabled.filter { it.filterPhase == "POST" }
            }
        }
    }

    @Synchronized
    private fun startFirewallVpn() {
        updateCurrentNetworkState()
        establishTunInterface()

        if (packetLoopJob?.isActive != true) {
            packetLoopJob = serviceScope.launch {
                runPacketInspectionLoop()
            }
        }
    }

    @Synchronized
    private fun rebuildVpnInterfaceIfNeeded() {
        if (!_telemetryState.value.isRunning) return
        establishTunInterface()
    }

    private fun establishTunInterface() {
        try {
            val isWifi = _telemetryState.value.isWifiActive
            val builder = Builder()
                .setSession(getString(R.string.app_name))
                .setMtu(1500)
                .addAddress("10.1.10.1", 32)
                .addAddress("fd00:1:fd00:1:fd00:1:fd00:1", 128)
                .addDnsServer("1.1.1.1")
                .addDnsServer("2606:4700:4700::1111")
                .addRoute("0.0.0.0", 0)
                .addRoute("::", 0)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                builder.setMetered(false)
            }

            try {
                builder.addDisallowedApplication(packageName)
            } catch (_: Exception) {
            }

            var bypassedCount = 0
            for (rule in cachedRulesByPkg.values) {
                val allowedOnCurrentNet = !rule.isPending &&
                    (if (isWifi) rule.allowWifi else rule.allowMobile)
                if (allowedOnCurrentNet) {
                    try {
                        builder.addDisallowedApplication(rule.packageName)
                        bypassedCount++
                    } catch (_: Exception) {
                    }
                }
            }

            val oldInterface = vpnInterface
            vpnInterface = builder.establish()
            try {
                oldInterface?.close()
            } catch (_: Exception) {
            }

            val now = System.currentTimeMillis()
            _telemetryState.value = _telemetryState.value.copy(
                isRunning = vpnInterface != null,
                activeDisallowedAppsCount = bypassedCount,
                sessionStartedAt = if (_telemetryState.value.sessionStartedAt == 0L) now else _telemetryState.value.sessionStartedAt
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to establish VPN interface", e)
            _telemetryState.value = _telemetryState.value.copy(isRunning = false)
        }
    }

    private suspend fun runPacketInspectionLoop() {
        val packetBuffer = ByteBuffer.allocateDirect(32767)
        val byteArray = ByteArray(32767)

        while (serviceScope.isActive && _telemetryState.value.isRunning) {
            val descriptor = vpnInterface?.fileDescriptor
            if (descriptor == null) {
                delay(250)
                continue
            }

            try {
                val inputStream = FileInputStream(descriptor)
                val outputStream = FileOutputStream(descriptor)

                while (serviceScope.isActive && vpnInterface != null) {
                    val readBytes = inputStream.read(byteArray)
                    if (readBytes <= 0) {
                        delay(20)
                        continue
                    }

                    packetBuffer.clear()
                    packetBuffer.put(byteArray, 0, readBytes)
                    packetBuffer.flip()

                    val parsed = PacketParser.parse(packetBuffer, readBytes) ?: continue

                    val ownerRule = resolvePacketOwnerApp(parsed)
                    val pkgName = ownerRule?.packageName ?: "android.network.stack"
                    val appLabel = ownerRule?.appName ?: "حزمة نظام / شبكة"

                    val flowKey = "$pkgName:${parsed.protocolName}:${parsed.destinationIp}:${parsed.destinationPort}"
                    val now = System.currentTimeMillis()
                    val lastLogged = recentFlowLogTimestamps[flowKey] ?: 0L

                    val isAllowed = if (now - lastLogged > 600L) {
                        recentFlowLogTimestamps[flowKey] = now
                        evaluatePacketWithDatabase(
                            context = applicationContext,
                            packet = parsed,
                            packageName = pkgName,
                            appName = appLabel
                        )
                    } else {
                        val fastVerdict = evaluateFastInMemory(parsed, ownerRule)
                        publishLiveConnection(
                            packageName = pkgName,
                            appName = appLabel,
                            packet = parsed,
                            networkType = _telemetryState.value.currentNetworkType,
                            isAllowed = fastVerdict,
                            isMonitored = ownerRule?.isMonitored == true,
                            matchedRule = if (fastVerdict) "تدفق سريع مسموح" else "تدفق سريع مرفوض"
                        )
                        fastVerdict
                    }

                    if (!isAllowed && parsed.ipVersion == 4 && parsed.protocolNumber == PacketParser.PROTO_TCP) {
                        val rstPacket = PacketParser.buildIpv4TcpResetResponse(packetBuffer, readBytes)
                        if (rstPacket != null) {
                            try {
                                outputStream.write(rstPacket)
                            } catch (_: Exception) {
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                if (serviceScope.isActive) {
                    delay(200)
                }
            }
        }
    }

    private fun evaluateFastInMemory(packet: ParsedPacket, appRule: AppRuleEntity?): Boolean {
        val isWifi = _telemetryState.value.isWifiActive
        for (pre in cachedPreFilters) {
            if (PacketParser.matchesGlobalFilter(pre, packet, isWifi)) {
                return pre.action == "ALLOW"
            }
        }
        for (post in cachedPostFilters) {
            if (PacketParser.matchesGlobalFilter(post, packet, isWifi)) {
                return post.action == "ALLOW"
            }
        }
        if (appRule == null || appRule.isPending) return false
        return if (isWifi) appRule.allowWifi else appRule.allowMobile
    }

    private fun resolvePacketOwnerApp(packet: ParsedPacket): AppRuleEntity? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            (packet.protocolNumber == PacketParser.PROTO_TCP || packet.protocolNumber == PacketParser.PROTO_UDP)
        ) {
            try {
                val protoConstant = if (packet.protocolNumber == PacketParser.PROTO_TCP) {
                    OsConstants.IPPROTO_TCP
                } else {
                    OsConstants.IPPROTO_UDP
                }
                val localAddr = InetSocketAddress(packet.sourceIp, packet.sourcePort)
                val remoteAddr = InetSocketAddress(packet.destinationIp, packet.destinationPort)
                val uid = connectivityManager.getConnectionOwnerUid(protoConstant, localAddr, remoteAddr)
                if (uid > 0) {
                    cachedRulesByUid[uid]?.let { return it }
                    val packages = packageManager.getPackagesForUid(uid)
                    if (!packages.isNullOrEmpty()) {
                        val pkg = packages[0]
                        cachedRulesByPkg[pkg]?.let { return it }
                        // تطبيق مثبّت للتو ولم يُسجل بعد
                        val label = try {
                            val info = packageManager.getApplicationInfo(pkg, 0)
                            packageManager.getApplicationLabel(info).toString()
                        } catch (_: Exception) {
                            pkg
                        }
                        return AppRuleEntity(
                            packageName = pkg,
                            uid = uid,
                            appName = label,
                            allowWifi = false,
                            allowMobile = false,
                            isPending = true
                        )
                    }
                }
            } catch (_: Exception) {
            }
        }
        return cachedRulesByPkg.values.firstOrNull { it.isPending || !it.allowWifi || !it.allowMobile }
    }

    private fun updateCurrentNetworkState() {
        try {
            val activeNetwork = connectivityManager.activeNetwork
            val caps = connectivityManager.getNetworkCapabilities(activeNetwork)
            val isWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ?: true
            _telemetryState.value = _telemetryState.value.copy(
                currentNetworkType = if (isWifi) "Wi-Fi" else "Mobile",
                isWifiActive = isWifi
            )
        } catch (_: Exception) {
        }
    }

    private fun stopFirewallVpn() {
        serviceScope.launch {
            preferences.setVpnShouldRun(false)
        }
        packetLoopJob?.cancel()
        rulesObserverJob?.cancel()
        try {
            vpnInterface?.close()
        } catch (_: Exception) {
        }
        vpnInterface = null

        _telemetryState.value = _telemetryState.value.copy(
            isRunning = false,
            sessionStartedAt = 0L
        )
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onRevoke() {
        stopFirewallVpn()
        super.onRevoke()
    }

    override fun onDestroy() {
        try {
            connectivityManager.unregisterNetworkCallback(networkCallback)
        } catch (_: Exception) {
        }
        try {
            packageMonitorReceiver?.let { unregisterReceiver(it) }
        } catch (_: Exception) {
        }
        try {
            vpnInterface?.close()
        } catch (_: Exception) {
        }
        serviceScope.cancel()
        super.onDestroy()
    }
}
