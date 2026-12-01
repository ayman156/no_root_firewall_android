package com.ayman.norootfirewall

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ayman.norootfirewall.ui.FirewallViewModel
import com.ayman.norootfirewall.ui.screens.AboutFirewallDialog
import com.ayman.norootfirewall.ui.screens.AccessLogScreen
import com.ayman.norootfirewall.ui.screens.AppBehaviorDialog
import com.ayman.norootfirewall.ui.screens.AppsScreen
import com.ayman.norootfirewall.ui.screens.ExportFiltersDialog
import com.ayman.norootfirewall.ui.screens.FirewallMenuDialog
import com.ayman.norootfirewall.ui.screens.GlobalFiltersScreen
import com.ayman.norootfirewall.ui.screens.HomeScreen
import com.ayman.norootfirewall.ui.screens.ImportFiltersDialog
import com.ayman.norootfirewall.ui.screens.PendingScreen
import com.ayman.norootfirewall.ui.screens.WhyVpnDialog
import com.ayman.norootfirewall.ui.theme.EmeraldPrimary
import com.ayman.norootfirewall.ui.theme.NoRootFirewallTheme
import com.ayman.norootfirewall.vpn.FirewallNotificationHelper
import kotlinx.coroutines.launch

/**
 * الأقسام الخمسة الرئيسية في شريط التنقل السفلي (Bottom Navigation)
 */
enum class FirewallTab(
    val route: String,
    val titleRes: Int,
    val icon: ImageVector,
    val testTag: String
) {
    HOME("home", R.string.tab_home, Icons.Default.Home, "nav_tab_home"),
    PENDING("pending", R.string.tab_pending, Icons.Default.PendingActions, "nav_tab_pending"),
    APPS("apps", R.string.tab_apps, Icons.Default.Apps, "nav_tab_apps"),
    GLOBAL("global", R.string.tab_global, Icons.Default.Public, "nav_tab_global"),
    LOGS("logs", R.string.tab_logs, Icons.Default.History, "nav_tab_logs")
}

class MainActivity : ComponentActivity() {

    private var deepLinkTabState by mutableStateOf<FirewallTab?>(null)
    private var deepLinkMonitorPkgState by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIntentExtras(intent)
        enableEdgeToEdge()
        setContent {
            NoRootFirewallTheme {
                FirewallMainApp(
                    requestedTab = deepLinkTabState,
                    requestedMonitorPkg = deepLinkMonitorPkgState,
                    onDeepLinkConsumed = {
                        deepLinkTabState = null
                        deepLinkMonitorPkgState = null
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntentExtras(intent)
    }

    private fun handleIntentExtras(intent: Intent?) {
        val tabName = intent?.getStringExtra(FirewallNotificationHelper.EXTRA_OPEN_TAB)
        if (tabName != null) {
            deepLinkTabState = when (tabName) {
                "pending" -> FirewallTab.PENDING
                "apps" -> FirewallTab.APPS
                "global" -> FirewallTab.GLOBAL
                "logs" -> FirewallTab.LOGS
                else -> FirewallTab.HOME
            }
        }
        val monitorPkg = intent?.getStringExtra(FirewallNotificationHelper.EXTRA_MONITOR_PACKAGE)
        if (!monitorPkg.isNullOrBlank()) {
            deepLinkMonitorPkgState = monitorPkg
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FirewallMainApp(
    viewModel: FirewallViewModel = viewModel(),
    requestedTab: FirewallTab? = null,
    requestedMonitorPkg: String? = null,
    onDeepLinkConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val telemetry by viewModel.telemetryState.collectAsStateWithLifecycle()
    val liveConnections by viewModel.filteredLiveConnections.collectAsStateWithLifecycle()
    val autoStartOnBoot by viewModel.autoStartOnBoot.collectAsStateWithLifecycle()
    val allApps by viewModel.allAppRules.collectAsStateWithLifecycle()
    val filteredApps by viewModel.filteredAppRules.collectAsStateWithLifecycle()
    val pendingApps by viewModel.pendingAppRules.collectAsStateWithLifecycle()
    val preFilters by viewModel.preFilters.collectAsStateWithLifecycle()
    val postFilters by viewModel.postFilters.collectAsStateWithLifecycle()
    val filteredLogs by viewModel.filteredAccessLogs.collectAsStateWithLifecycle()
    val appsSearchQuery by viewModel.appsSearchQuery.collectAsStateWithLifecycle()
    val isSearchBarVisible by viewModel.isSearchBarVisible.collectAsStateWithLifecycle()
    val appsFilterMode by viewModel.appsFilterMode.collectAsStateWithLifecycle()
    val isRefreshingApps by viewModel.isRefreshingApps.collectAsStateWithLifecycle()
    val logsFilterMode by viewModel.logsFilterMode.collectAsStateWithLifecycle()
    val logsSearchQuery by viewModel.logsSearchQuery.collectAsStateWithLifecycle()
    val isLiveStreamPaused by viewModel.isLiveStreamPaused.collectAsStateWithLifecycle()
    val selectedMonitoredApp by viewModel.selectedMonitoredAppRule.collectAsStateWithLifecycle()
    val selectedMonitoredAppLogs by viewModel.selectedMonitoredAppLogs.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(FirewallTab.HOME) }
    var isOverflowMenuExpanded by remember { mutableStateOf(false) }
    var activeMenuDialog by remember { mutableStateOf<FirewallMenuDialog?>(null) }
    var exportedJsonCache by remember { mutableStateOf("") }
    var pendingUninstallPackage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(requestedTab, requestedMonitorPkg) {
        if (requestedTab != null) {
            currentTab = requestedTab
        }
        if (!requestedMonitorPkg.isNullOrBlank()) {
            viewModel.openAppBehaviorMonitor(requestedMonitorPkg)
        }
        if (requestedTab != null || requestedMonitorPkg != null) {
            onDeepLinkConsumed()
        }
    }

    BackHandler(enabled = currentTab != FirewallTab.HOME) {
        currentTab = FirewallTab.HOME
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.startVpnService()
        } else {
            viewModel.startVpnService()
        }
    }

    // مشغل إلغاء التثبيت عبر نافذة النظام الآمنة وتحديث قائمة التطبيقات عند العودة
    val uninstallAppLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { _ ->
        pendingUninstallPackage?.let { pkg ->
            val stillInstalled = try {
                context.packageManager.getPackageInfo(pkg, 0)
                true
            } catch (_: Exception) {
                false
            }
            if (!stillInstalled) {
                viewModel.removeUninstalledAppFromList(pkg)
                viewModel.closeAppBehaviorMonitor()
            } else {
                viewModel.refreshInstalledApps()
            }
            pendingUninstallPackage = null
        }
    }

    val launchUninstall: (String) -> Unit = { pkg ->
        pendingUninstallPackage = pkg
        val uninstallIntent = Intent(Intent.ACTION_DELETE).apply {
            data = Uri.parse("package:$pkg")
            putExtra(Intent.EXTRA_RETURN_RESULT, true)
        }
        uninstallAppLauncher.launch(uninstallIntent)
    }

    val exportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val json = viewModel.exportFiltersJson()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                    snackbarHostState.showSnackbar("تم تصدير الفلاتر وحفظها بنجاح")
                } catch (_: Exception) {
                    snackbarHostState.showSnackbar("تعذر حفظ ملف الفلاتر")
                }
            }
        }
    }

    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val content = context.contentResolver.openInputStream(uri)?.use { input ->
                        input.bufferedReader(Charsets.UTF_8).readText()
                    } ?: ""
                    if (content.isNotBlank()) {
                        viewModel.importFiltersJson(content) { _, _ ->
                            activeMenuDialog = null
                        }
                    }
                } catch (_: Exception) {
                    snackbarHostState.showSnackbar("تعذر قراءة الملف المختار")
                }
            }
        }
    }

    val handleToggleVpn = {
        if (telemetry.isRunning) {
            viewModel.stopVpnService()
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            val prepareIntent = try {
                VpnService.prepare(context)
            } catch (_: Exception) {
                null
            }
            if (prepareIntent != null) {
                vpnPermissionLauncher.launch(prepareIntent)
            } else {
                viewModel.startVpnService()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (telemetry.isRunning) {
                                EmeraldPrimary.copy(alpha = 0.2f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Shield,
                                    contentDescription = null,
                                    tint = if (telemetry.isRunning) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    Box {
                        IconButton(
                            onClick = { isOverflowMenuExpanded = true },
                            modifier = Modifier.testTag("top_overflow_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "القائمة"
                            )
                        }

                        DropdownMenu(
                            expanded = isOverflowMenuExpanded,
                            onDismissRequest = { isOverflowMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.menu_export_filters)) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.FileUpload,
                                        contentDescription = null,
                                        tint = EmeraldPrimary
                                    )
                                },
                                onClick = {
                                    isOverflowMenuExpanded = false
                                    scope.launch {
                                        exportedJsonCache = viewModel.exportFiltersJson()
                                        activeMenuDialog = FirewallMenuDialog.EXPORT_FILTERS
                                    }
                                },
                                modifier = Modifier.testTag("menu_item_export")
                            )

                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.menu_import_filters)) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.FileDownload,
                                        contentDescription = null,
                                        tint = EmeraldPrimary
                                    )
                                },
                                onClick = {
                                    isOverflowMenuExpanded = false
                                    activeMenuDialog = FirewallMenuDialog.IMPORT_FILTERS
                                },
                                modifier = Modifier.testTag("menu_item_import")
                            )

                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.menu_why_vpn)) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.HelpOutline,
                                        contentDescription = null,
                                        tint = EmeraldPrimary
                                    )
                                },
                                onClick = {
                                    isOverflowMenuExpanded = false
                                    activeMenuDialog = FirewallMenuDialog.WHY_VPN
                                },
                                modifier = Modifier.testTag("menu_item_why_vpn")
                            )

                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.menu_about)) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.Info,
                                        contentDescription = null,
                                        tint = EmeraldPrimary
                                    )
                                },
                                onClick = {
                                    isOverflowMenuExpanded = false
                                    activeMenuDialog = FirewallMenuDialog.ABOUT_APP
                                },
                                modifier = Modifier.testTag("menu_item_about")
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp
            ) {
                FirewallTab.entries.forEach { tab ->
                    val isSelected = currentTab == tab
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = { currentTab = tab },
                        icon = {
                            if (tab == FirewallTab.PENDING && pendingApps.isNotEmpty()) {
                                BadgedBox(
                                    badge = {
                                        Badge(
                                            containerColor = Color(0xFFF59E0B),
                                            contentColor = Color(0xFF0F172A)
                                        ) {
                                            Text("${pendingApps.size}")
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = stringResource(tab.titleRes)
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = stringResource(tab.titleRes)
                                )
                            }
                        },
                        label = {
                            Text(
                                text = stringResource(tab.titleRes),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color(0xFF022C22),
                            selectedTextColor = EmeraldPrimary,
                            indicatorColor = EmeraldPrimary
                        ),
                        modifier = Modifier.testTag(tab.testTag)
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentTab) {
                FirewallTab.HOME -> {
                    val blockedCount = allApps.count { !it.allowWifi || !it.allowMobile }
                    val activeFilters = preFilters.count { it.enabled } + postFilters.count { it.enabled }
                    HomeScreen(
                        telemetry = telemetry,
                        autoStartOnBoot = autoStartOnBoot,
                        pendingCount = pendingApps.size,
                        totalAppsCount = allApps.size,
                        blockedAppsCount = blockedCount,
                        activeFiltersCount = activeFilters,
                        sampleApp = allApps.firstOrNull(),
                        onToggleVpn = handleToggleVpn,
                        onAutoStartChange = { viewModel.setAutoStartOnBoot(it) },
                        onTestPacket = { ip, port, proto ->
                            viewModel.testPacketThroughEngine(
                                appRule = allApps.firstOrNull { !it.isSystemApp } ?: allApps.firstOrNull(),
                                destIp = ip,
                                destPort = port,
                                protocolName = proto
                            )
                        },
                        onNavigateToPending = { currentTab = FirewallTab.PENDING }
                    )
                }

                FirewallTab.PENDING -> {
                    PendingScreen(
                        pendingApps = pendingApps,
                        onAllowApp = { app ->
                            viewModel.resolvePendingApp(app, allowWifi = true, allowMobile = true)
                        },
                        onDenyApp = { app ->
                            viewModel.resolvePendingApp(app, allowWifi = false, allowMobile = false)
                        },
                        onAllowAll = { viewModel.resolveAllPending(true) },
                        onDenyAll = { viewModel.resolveAllPending(false) }
                    )
                }

                FirewallTab.APPS -> {
                    AppsScreen(
                        apps = filteredApps,
                        searchQuery = appsSearchQuery,
                        isSearchBarVisible = isSearchBarVisible,
                        filterMode = appsFilterMode,
                        isRefreshing = isRefreshingApps,
                        onSearchQueryChange = { viewModel.setAppsSearchQuery(it) },
                        onToggleSearchBar = { viewModel.toggleSearchBar() },
                        onFilterModeChange = { viewModel.setAppsFilterMode(it) },
                        onRefreshApps = { viewModel.refreshInstalledApps() },
                        onUpdatePermission = { app, wifi, mobile ->
                            viewModel.updateAppPermission(app, wifi, mobile)
                        },
                        onBlockAllInternet = {
                            viewModel.setAllAppsInternet(allowWifi = false, allowMobile = false)
                        },
                        onAllowAllInternet = {
                            viewModel.setAllAppsInternet(allowWifi = true, allowMobile = true)
                        },
                        onToggleMonitorApp = { app, monitored ->
                            viewModel.setAppMonitored(app, monitored)
                        },
                        onOpenAppBehavior = { app ->
                            viewModel.openAppBehaviorMonitor(app.packageName)
                        },
                        onUninstallApp = { app ->
                            viewModel.openAppBehaviorMonitor(app.packageName)
                        }
                    )
                }

                FirewallTab.GLOBAL -> {
                    GlobalFiltersScreen(
                        preFilters = preFilters,
                        postFilters = postFilters,
                        onAddFilter = { title, phase, action, ip, port, proto, wifi, mobile ->
                            viewModel.addGlobalFilter(title, phase, action, ip, port, proto, wifi, mobile)
                        },
                        onToggleFilter = { id, enabled ->
                            viewModel.toggleGlobalFilter(id, enabled)
                        },
                        onDeleteFilter = { id ->
                            viewModel.deleteGlobalFilter(id)
                        }
                    )
                }

                FirewallTab.LOGS -> {
                    AccessLogScreen(
                        telemetry = telemetry,
                        liveConnections = liveConnections,
                        logs = filteredLogs,
                        filterMode = logsFilterMode,
                        searchQuery = logsSearchQuery,
                        isPaused = isLiveStreamPaused,
                        onFilterModeChange = { viewModel.setLogsFilterMode(it) },
                        onSearchQueryChange = { viewModel.setLogsSearchQuery(it) },
                        onTogglePause = { viewModel.toggleLiveStreamPaused() },
                        onSimulatePacket = {
                            val randomApp = allApps.randomOrNull()
                            val sampleTargets = listOf(
                                Triple("1.1.1.1", 53, "UDP"),
                                Triple("198.51.100.42", 443, "TCP"),
                                Triple("142.250.180.14", 443, "TCP"),
                                Triple("185.199.108.153", 23, "TCP")
                            )
                            val (ip, port, proto) = sampleTargets.random()
                            viewModel.testPacketThroughEngine(randomApp, ip, port, proto)
                        },
                        onClearLogs = { viewModel.clearAccessLogs() },
                        onInspectApp = { pkg ->
                            viewModel.openAppBehaviorMonitor(pkg)
                        }
                    )
                }
            }
        }
    }

    // نافذة مراقبة سلوك التطبيق وإلغاء التثبيت
    selectedMonitoredApp?.let { monitoredApp ->
        AppBehaviorDialog(
            app = monitoredApp,
            appLogs = selectedMonitoredAppLogs,
            onToggleMonitor = { enabled ->
                viewModel.setAppMonitored(monitoredApp, enabled)
            },
            onUpdatePermissions = { wifi, mobile ->
                viewModel.updateAppPermission(monitoredApp, wifi, mobile)
            },
            onTestAppBehavior = {
                val sampleTargets = listOf(
                    Triple("142.250.180.14", 443, "TCP"),
                    Triple("1.1.1.1", 53, "UDP"),
                    Triple("93.184.216.34", 80, "TCP")
                )
                val (ip, port, proto) = sampleTargets.random()
                viewModel.testPacketThroughEngine(monitoredApp, ip, port, proto)
            },
            onUninstallApp = {
                launchUninstall(monitoredApp.packageName)
            },
            onDismiss = { viewModel.closeAppBehaviorMonitor() }
        )
    }

    // نوافذ القائمة العلوية (Export / Import / Why VPN / About)
    when (activeMenuDialog) {
        FirewallMenuDialog.EXPORT_FILTERS -> {
            ExportFiltersDialog(
                exportedJson = exportedJsonCache,
                onSaveToFile = {
                    exportFileLauncher.launch("noroot_firewall_filters.json")
                },
                onDismiss = { activeMenuDialog = null }
            )
        }

        FirewallMenuDialog.IMPORT_FILTERS -> {
            ImportFiltersDialog(
                onPickFile = {
                    importFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                },
                onImportJsonText = { jsonText ->
                    viewModel.importFiltersJson(jsonText) { success, _ ->
                        if (success) activeMenuDialog = null
                    }
                },
                onDismiss = { activeMenuDialog = null }
            )
        }

        FirewallMenuDialog.WHY_VPN -> {
            WhyVpnDialog(onDismiss = { activeMenuDialog = null })
        }

        FirewallMenuDialog.ABOUT_APP -> {
            AboutFirewallDialog(onDismiss = { activeMenuDialog = null })
        }

        null -> {}
    }
}
