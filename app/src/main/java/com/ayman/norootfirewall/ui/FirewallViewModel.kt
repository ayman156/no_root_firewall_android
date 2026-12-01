package com.ayman.norootfirewall.ui

import android.app.Application
import android.content.Intent
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ayman.norootfirewall.data.AccessLogEntity
import com.ayman.norootfirewall.data.AppRuleEntity
import com.ayman.norootfirewall.data.FirewallDatabase
import com.ayman.norootfirewall.data.FirewallPreferences
import com.ayman.norootfirewall.data.FirewallRepository
import com.ayman.norootfirewall.data.GlobalFilterEntity
import com.ayman.norootfirewall.vpn.LiveConnectionInfo
import com.ayman.norootfirewall.vpn.MyVpnService
import com.ayman.norootfirewall.vpn.PacketParser
import com.ayman.norootfirewall.vpn.VpnTelemetryState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AppsFilterMode {
    ALL,
    USER_ONLY,
    SYSTEM_ONLY,
    BLOCKED_ONLY,
    MONITORED_ONLY
}

enum class LogsFilterMode {
    ALL,
    ALLOWED_ONLY,
    BLOCKED_ONLY,
    MONITORED_APPS_ONLY
}

/**
 * نموذج العرض الرئيسي (FirewallViewModel)
 * يدير حالة الأقسام الخمسة بالإضافة إلى:
 * - قطع أو منح الإنترنت على جميع التطبيقات دفعة واحدة
 * - مراقبة سلوك تطبيق معين لحظياً (Behavior Monitoring)
 * - عرض الاتصالات الحية وحركة المرور اللحظية (Live Connections & Packet Stream)
 * - إزالة التطبيقات التي يتم إلغاء تثبيتها
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FirewallViewModel(application: Application) : AndroidViewModel(application) {

    private val context = application.applicationContext
    private val database = FirewallDatabase.getInstance(context)
    private val dao = database.firewallDao()
    private val repository = FirewallRepository(context, dao)
    private val preferences = FirewallPreferences(context)

    val telemetryState: StateFlow<VpnTelemetryState> = MyVpnService.telemetryState
    val liveConnections: StateFlow<List<LiveConnectionInfo>> = MyVpnService.liveConnections

    val autoStartOnBoot: StateFlow<Boolean> = preferences.autoStartOnBootFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = false
    )

    // البحث والفلترة في صفحة التطبيقات
    private val _appsSearchQuery = MutableStateFlow("")
    val appsSearchQuery: StateFlow<String> = _appsSearchQuery.asStateFlow()

    private val _isSearchBarVisible = MutableStateFlow(false)
    val isSearchBarVisible: StateFlow<Boolean> = _isSearchBarVisible.asStateFlow()

    private val _appsFilterMode = MutableStateFlow(AppsFilterMode.ALL)
    val appsFilterMode: StateFlow<AppsFilterMode> = _appsFilterMode.asStateFlow()

    private val _isRefreshingApps = MutableStateFlow(false)
    val isRefreshingApps: StateFlow<Boolean> = _isRefreshingApps.asStateFlow()

    // فلترة والبحث في سجل حركة المرور اللحظي
    private val _logsFilterMode = MutableStateFlow(LogsFilterMode.ALL)
    val logsFilterMode: StateFlow<LogsFilterMode> = _logsFilterMode.asStateFlow()

    private val _logsSearchQuery = MutableStateFlow("")
    val logsSearchQuery: StateFlow<String> = _logsSearchQuery.asStateFlow()

    private val _isLiveStreamPaused = MutableStateFlow(false)
    val isLiveStreamPaused: StateFlow<Boolean> = _isLiveStreamPaused.asStateFlow()

    // التطبيق المختار حالياً في نافذة مراقبة السلوك (App Behavior Monitor)
    private val _selectedMonitorPackage = MutableStateFlow<String?>(null)
    val selectedMonitorPackage: StateFlow<String?> = _selectedMonitorPackage.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    // قوائم البيانات التفاعلية من Room
    val allAppRules: StateFlow<List<AppRuleEntity>> = repository.allAppRules.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val filteredAppRules: StateFlow<List<AppRuleEntity>> = combine(
        allAppRules,
        _appsSearchQuery,
        _appsFilterMode
    ) { rules, query, filterMode ->
        val trimmed = query.trim()
        rules.filter { app ->
            val matchesQuery = trimmed.isEmpty() ||
                app.appName.contains(trimmed, ignoreCase = true) ||
                app.packageName.contains(trimmed, ignoreCase = true)

            val matchesMode = when (filterMode) {
                AppsFilterMode.ALL -> true
                AppsFilterMode.USER_ONLY -> !app.isSystemApp
                AppsFilterMode.SYSTEM_ONLY -> app.isSystemApp
                AppsFilterMode.BLOCKED_ONLY -> !app.allowWifi || !app.allowMobile
                AppsFilterMode.MONITORED_ONLY -> app.isMonitored
            }
            matchesQuery && matchesMode
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val pendingAppRules: StateFlow<List<AppRuleEntity>> = repository.pendingAppRules.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val preFilters: StateFlow<List<GlobalFilterEntity>> = repository.allGlobalFilters
        .map { list -> list.filter { it.filterPhase == "PRE" } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val postFilters: StateFlow<List<GlobalFilterEntity>> = repository.allGlobalFilters
        .map { list -> list.filter { it.filterPhase == "POST" } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val allAccessLogs: StateFlow<List<AccessLogEntity>> = repository.recentAccessLogs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val filteredAccessLogs: StateFlow<List<AccessLogEntity>> = combine(
        allAccessLogs,
        allAppRules,
        _logsFilterMode,
        _logsSearchQuery
    ) { logs, rules, mode, query ->
        val monitoredPackages = rules.asSequence().filter { it.isMonitored }.map { it.packageName }.toSet()
        val trimmed = query.trim()
        logs.filter { entry ->
            val matchesMode = when (mode) {
                LogsFilterMode.ALL -> true
                LogsFilterMode.ALLOWED_ONLY -> entry.isAllowed
                LogsFilterMode.BLOCKED_ONLY -> !entry.isAllowed
                LogsFilterMode.MONITORED_APPS_ONLY -> entry.packageName in monitoredPackages
            }
            val matchesQuery = trimmed.isEmpty() ||
                entry.appName.contains(trimmed, ignoreCase = true) ||
                entry.packageName.contains(trimmed, ignoreCase = true) ||
                entry.destinationIp.contains(trimmed, ignoreCase = true) ||
                entry.destinationPort.toString().contains(trimmed)
            matchesMode && matchesQuery
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val filteredLiveConnections: StateFlow<List<LiveConnectionInfo>> = combine(
        liveConnections,
        allAppRules,
        _logsFilterMode,
        _logsSearchQuery
    ) { flows, rules, mode, query ->
        val monitoredPackages = rules.asSequence().filter { it.isMonitored }.map { it.packageName }.toSet()
        val trimmed = query.trim()
        flows.filter { flow ->
            val matchesMode = when (mode) {
                LogsFilterMode.ALL -> true
                LogsFilterMode.ALLOWED_ONLY -> flow.isAllowed
                LogsFilterMode.BLOCKED_ONLY -> !flow.isAllowed
                LogsFilterMode.MONITORED_APPS_ONLY -> flow.packageName in monitoredPackages || flow.isMonitored
            }
            val matchesQuery = trimmed.isEmpty() ||
                flow.appName.contains(trimmed, ignoreCase = true) ||
                flow.packageName.contains(trimmed, ignoreCase = true) ||
                flow.destinationIp.contains(trimmed, ignoreCase = true) ||
                flow.destinationPort.toString().contains(trimmed)
            matchesMode && matchesQuery
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val selectedMonitoredAppRule: StateFlow<AppRuleEntity?> = combine(
        _selectedMonitorPackage,
        allAppRules
    ) { pkg, rules ->
        if (pkg == null) null else rules.firstOrNull { it.packageName == pkg }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    val selectedMonitoredAppLogs: StateFlow<List<AccessLogEntity>> = _selectedMonitorPackage
        .flatMapLatest { pkg ->
            if (pkg == null) flowOf(emptyList()) else repository.observeLogsForApp(pkg)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    init {
        viewModelScope.launch(Dispatchers.IO) {
            _isRefreshingApps.value = true
            repository.syncInstalledApps()
            seedInitialLogsIfEmpty()
            _isRefreshingApps.value = false
        }
    }

    private suspend fun seedInitialLogsIfEmpty() {
        val currentLogs = repository.recentAccessLogs.first()
        if (currentLogs.isNotEmpty()) return

        val apps = dao.getAllAppRulesOnce()
        val firstUserApp = apps.firstOrNull { !it.isSystemApp } ?: apps.firstOrNull()
        val secondApp = apps.getOrNull(1) ?: firstUserApp

        if (firstUserApp != null) {
            simulateRealIpv4PacketEvaluation(
                appName = firstUserApp.appName,
                packageName = firstUserApp.packageName,
                destIp = "1.1.1.1",
                destPort = 53,
                protocol = PacketParser.PROTO_UDP
            )
            simulateRealIpv4PacketEvaluation(
                appName = firstUserApp.appName,
                packageName = firstUserApp.packageName,
                destIp = "198.51.100.42",
                destPort = 443,
                protocol = PacketParser.PROTO_TCP
            )
        }
        if (secondApp != null) {
            simulateRealIpv4PacketEvaluation(
                appName = secondApp.appName,
                packageName = secondApp.packageName,
                destIp = "142.250.180.14",
                destPort = 443,
                protocol = PacketParser.PROTO_TCP
            )
        }
    }

    fun testPacketThroughEngine(
        appRule: AppRuleEntity?,
        destIp: String,
        destPort: Int,
        protocolName: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val protoNum = when (protocolName.uppercase(Locale.ROOT)) {
                "UDP" -> PacketParser.PROTO_UDP
                "ICMP" -> PacketParser.PROTO_ICMP
                else -> PacketParser.PROTO_TCP
            }
            val targetApp = appRule ?: allAppRules.value.firstOrNull()
            val pkg = targetApp?.packageName ?: "com.android.chrome"
            val name = targetApp?.appName ?: "متصفح الويب"

            val allowed = simulateRealIpv4PacketEvaluation(
                appName = name,
                packageName = pkg,
                destIp = destIp.trim().ifBlank { "93.184.216.34" },
                destPort = destPort.coerceIn(1, 65535),
                protocol = protoNum
            )
            val verdict = if (allowed) "مسموح (ALLOWED)" else "مرفوض (BLOCKED)"
            _statusMessage.value = "نتيجة فحص الحزمة لـ $name ($destIp:$destPort): $verdict"
        }
    }

    private suspend fun simulateRealIpv4PacketEvaluation(
        appName: String,
        packageName: String,
        destIp: String,
        destPort: Int,
        protocol: Int
    ): Boolean {
        val rawBuffer = ByteBuffer.allocateDirect(40)
        rawBuffer.put(0, 0x45.toByte())
        rawBuffer.put(2, 0x00.toByte())
        rawBuffer.put(3, 40.toByte())
        rawBuffer.put(8, 64.toByte())
        rawBuffer.put(9, protocol.toByte())

        rawBuffer.put(12, 10.toByte())
        rawBuffer.put(13, 1.toByte())
        rawBuffer.put(14, 10.toByte())
        rawBuffer.put(15, 1.toByte())

        val parts = destIp.split(".")
        if (parts.size == 4) {
            for (i in 0..3) {
                rawBuffer.put(16 + i, (parts[i].toIntOrNull() ?: 1).toByte())
            }
        } else {
            rawBuffer.put(16, 1.toByte())
            rawBuffer.put(17, 1.toByte())
            rawBuffer.put(18, 1.toByte())
            rawBuffer.put(19, 1.toByte())
        }

        val srcPort = (49152..65000).random()
        rawBuffer.put(20, ((srcPort ushr 8) and 0xFF).toByte())
        rawBuffer.put(21, (srcPort and 0xFF).toByte())
        rawBuffer.put(22, ((destPort ushr 8) and 0xFF).toByte())
        rawBuffer.put(23, (destPort and 0xFF).toByte())
        rawBuffer.put(33, 0x02.toByte())

        val parsed = PacketParser.parse(rawBuffer, 40) ?: return false
        return MyVpnService.evaluatePacketWithDatabase(
            context = context,
            packet = parsed,
            packageName = packageName,
            appName = appName
        )
    }

    // ==================== التحكم في خدمة الـ VPN ====================

    fun startVpnService() {
        val intent = Intent(context, MyVpnService::class.java).apply {
            action = MyVpnService.ACTION_START_VPN
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
        _statusMessage.value = "تم تشغيل الجدار الناري المحلي بنجاح"
    }

    fun stopVpnService() {
        val intent = Intent(context, MyVpnService::class.java).apply {
            action = MyVpnService.ACTION_STOP_VPN
        }
        context.startService(intent)
        _statusMessage.value = "تم إيقاف خدمة الجدار الناري"
    }

    private fun notifyVpnRulesReload() {
        if (telemetryState.value.isRunning) {
            val intent = Intent(context, MyVpnService::class.java).apply {
                action = MyVpnService.ACTION_RELOAD_RULES
            }
            context.startService(intent)
        }
    }

    fun setAutoStartOnBoot(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setAutoStartOnBoot(enabled)
            _statusMessage.value = if (enabled) {
                "تم تفعيل التشغيل التلقائي عند إقلاع الجهاز"
            } else {
                "تم إلغاء التشغيل التلقائي عند إقلاع الجهاز"
            }
        }
    }

    // ==================== التحكم في التطبيقات، الحظر الجماعي، والمراقبة ====================

    fun refreshInstalledApps() {
        viewModelScope.launch {
            _isRefreshingApps.value = true
            val count = repository.syncInstalledApps()
            _isRefreshingApps.value = false
            notifyVpnRulesReload()
            _statusMessage.value = "تم تحديث قائمة التطبيقات ($count تطبيق)"
        }
    }

    fun setAppsSearchQuery(query: String) {
        _appsSearchQuery.value = query
    }

    fun toggleSearchBar() {
        val next = !_isSearchBarVisible.value
        _isSearchBarVisible.value = next
        if (!next) {
            _appsSearchQuery.value = ""
        }
    }

    fun setAppsFilterMode(mode: AppsFilterMode) {
        _appsFilterMode.value = mode
    }

    fun updateAppPermission(rule: AppRuleEntity, allowWifi: Boolean, allowMobile: Boolean) {
        viewModelScope.launch {
            repository.updateAppPermissions(
                packageName = rule.packageName,
                allowWifi = allowWifi,
                allowMobile = allowMobile
            )
            notifyVpnRulesReload()
        }
    }

    /**
     * قطع أو منح الإنترنت عن جميع التطبيقات دفعة واحدة
     */
    fun setAllAppsInternet(allowWifi: Boolean, allowMobile: Boolean) {
        viewModelScope.launch {
            repository.setAllAppsInternet(allowWifi = allowWifi, allowMobile = allowMobile)
            notifyVpnRulesReload()
            _statusMessage.value = if (!allowWifi && !allowMobile) {
                "تم قطع الإنترنت (واي فاي وبيانات) عن جميع التطبيقات"
            } else if (allowWifi && allowMobile) {
                "تم منح الإنترنت لجميع التطبيقات"
            } else {
                "تم تحديث صلاحيات جميع التطبيقات"
            }
        }
    }

    /**
     * تفعيل/إيقاف مراقبة السلوك لتطبيق معين
     */
    fun setAppMonitored(rule: AppRuleEntity, monitored: Boolean) {
        viewModelScope.launch {
            repository.setAppMonitored(rule.packageName, monitored)
            notifyVpnRulesReload()
            _statusMessage.value = if (monitored) {
                "تم تمكين مراقبة سلوك «${rule.appName}»"
            } else {
                "تم إيقاف مراقبة سلوك «${rule.appName}»"
            }
        }
    }

    fun openAppBehaviorMonitor(packageName: String) {
        _selectedMonitorPackage.value = packageName
    }

    fun closeAppBehaviorMonitor() {
        _selectedMonitorPackage.value = null
    }

    fun removeUninstalledAppFromList(packageName: String) {
        viewModelScope.launch {
            repository.removeUninstalledApp(packageName)
            notifyVpnRulesReload()
        }
    }

    fun resolvePendingApp(rule: AppRuleEntity, allowWifi: Boolean, allowMobile: Boolean) {
        viewModelScope.launch {
            repository.resolvePendingApp(
                rule = rule,
                allowWifi = allowWifi,
                allowMobile = allowMobile
            )
            notifyVpnRulesReload()
            val statusText = if (allowWifi || allowMobile) "تم السماح لـ ${rule.appName}" else "تم حظر ${rule.appName}"
            _statusMessage.value = statusText
        }
    }

    fun resolveAllPending(allow: Boolean) {
        viewModelScope.launch {
            repository.resolveAllPendingApps(allow)
            notifyVpnRulesReload()
            _statusMessage.value = if (allow) {
                "تم السماح لجميع التطبيقات قيد الانتظار"
            } else {
                "تم حظر جميع التطبيقات قيد الانتظار"
            }
        }
    }

    // ==================== التحكم في الفلاتر العامة (Global Filters) ====================

    fun addGlobalFilter(
        title: String,
        filterPhase: String,
        action: String,
        ipAddress: String,
        portText: String,
        protocol: String,
        applyOnWifi: Boolean,
        applyOnMobile: Boolean
    ) {
        viewModelScope.launch {
            val port = portText.trim().let {
                if (it.isEmpty() || it == "*") 0 else (it.toIntOrNull() ?: 0)
            }
            repository.addGlobalFilter(
                title = title,
                filterPhase = filterPhase,
                action = action,
                ipAddress = ipAddress,
                port = port,
                protocol = protocol,
                applyOnWifi = applyOnWifi,
                applyOnMobile = applyOnMobile
            )
            notifyVpnRulesReload()
            val phaseAr = if (filterPhase == "PRE") "مسبق (Pre-Filter)" else "لاحق (Post-Filter)"
            _statusMessage.value = "تمت إضافة فلتر $phaseAr بنجاح"
        }
    }

    fun toggleGlobalFilter(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleGlobalFilter(id, enabled)
            notifyVpnRulesReload()
        }
    }

    fun deleteGlobalFilter(id: Long) {
        viewModelScope.launch {
            repository.deleteGlobalFilter(id)
            notifyVpnRulesReload()
            _statusMessage.value = "تم حذف الفلتر"
        }
    }

    // ==================== التحكم في سجل الدخول اللحظي والتصدير/الاستيراد ====================

    fun setLogsFilterMode(mode: LogsFilterMode) {
        _logsFilterMode.value = mode
    }

    fun setLogsSearchQuery(query: String) {
        _logsSearchQuery.value = query
    }

    fun toggleLiveStreamPaused() {
        _isLiveStreamPaused.value = !_isLiveStreamPaused.value
    }

    fun clearAccessLogs() {
        viewModelScope.launch {
            repository.clearAccessLogs()
            MyVpnService.clearLiveConnections()
            _statusMessage.value = "تم مسح سجل الدخول والاتصالات الحية بالكامل"
        }
    }

    suspend fun exportFiltersJson(): String {
        return repository.exportFiltersToJson()
    }

    fun importFiltersJson(jsonString: String, onComplete: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            try {
                val (filtersCount, appsCount) = repository.importFiltersFromJson(jsonString)
                notifyVpnRulesReload()
                val msg = "تم استيراد $filtersCount فلتر عام و $appsCount قاعدة تطبيق بنجاح"
                _statusMessage.value = msg
                onComplete(true, msg)
            } catch (e: Exception) {
                val err = "فشل استيراد الفلاتر: تأكد من صحة تنسيق ملف JSON"
                _statusMessage.value = err
                onComplete(false, err)
            }
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }
}

/**
 * تنسيق الوقت لعرضه في سجل الدخول وقيد الانتظار بالشكل المطلوب:
 * مثال: "16:32 ٢٠-١٠"
 */
fun formatArabicFirewallTimestamp(timestamp: Long): String {
    if (timestamp <= 0L) return "--:--"
    val timePart = SimpleDateFormat("HH:mm", Locale.US).format(Date(timestamp))
    val datePart = SimpleDateFormat("dd-MM", Locale("ar")).format(Date(timestamp))
    return "$timePart $datePart"
}

/**
 * تنسيق الوقت اللحظي بالثواني لسجل حركة المرور المباشرة:
 * مثال: "16:32:08 ٢٠-١٠"
 */
fun formatArabicLiveTimestamp(timestamp: Long): String {
    if (timestamp <= 0L) return "--:--:--"
    val timePart = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(timestamp))
    val datePart = SimpleDateFormat("dd-MM", Locale("ar")).format(Date(timestamp))
    return "$timePart $datePart"
}

/**
 * تنسيق حجم البيانات المقروء (Bytes / KB / MB)
 */
fun formatTrafficBytes(bytes: Long): String {
    return when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
    }
}
