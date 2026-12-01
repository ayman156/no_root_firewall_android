package com.ayman.norootfirewall.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ayman.norootfirewall.R
import com.ayman.norootfirewall.data.AppRuleEntity
import com.ayman.norootfirewall.ui.AppsFilterMode
import com.ayman.norootfirewall.ui.rememberAppIcon
import com.ayman.norootfirewall.ui.theme.CrimsonDanger
import com.ayman.norootfirewall.ui.theme.CyanSecondary
import com.ayman.norootfirewall.ui.theme.EmeraldPrimary

/**
 * شاشة "تطبيقات" (Apps Screen)
 * - تعرض جميع التطبيقات المثبتة على الجهاز.
 * - أزرار تحكم جماعي: "قطع عن الكل" (إلغاء الإنترنت عن جميع التطبيقات دفعة واحدة) و"منح للكل".
 * - بجانب كل تطبيق: مربعا اختيار (Wi-Fi و Mobile Data)، زر تمكين/فتح مراقبة السلوك،
 *   وزر إلغاء التثبيت (لتطبيقات المستخدم).
 */
@Composable
fun AppsScreen(
    apps: List<AppRuleEntity>,
    searchQuery: String,
    isSearchBarVisible: Boolean,
    filterMode: AppsFilterMode,
    isRefreshing: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onToggleSearchBar: () -> Unit,
    onFilterModeChange: (AppsFilterMode) -> Unit,
    onRefreshApps: () -> Unit,
    onUpdatePermission: (AppRuleEntity, Boolean, Boolean) -> Unit,
    onBlockAllInternet: () -> Unit,
    onAllowAllInternet: () -> Unit,
    onToggleMonitorApp: (AppRuleEntity, Boolean) -> Unit,
    onOpenAppBehavior: (AppRuleEntity) -> Unit,
    onUninstallApp: (AppRuleEntity) -> Unit
) {
    // حوار تأكيد للعمليات الجماعية ("ALLOW" أو "BLOCK" أو null)
    var bulkConfirmAction by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        // الشريط العلوي لصفحة التطبيقات: العنوان + زر بحث + زر تحديث + أزرار التحكم الجماعي
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "صلاحيات الإنترنت للتطبيقات (${apps.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "اضغط على أي تطبيق لمراقبة سلوكه أو إلغاء تثبيته",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = onToggleSearchBar,
                            modifier = Modifier.testTag("apps_search_button")
                        ) {
                            Icon(
                                imageVector = if (isSearchBarVisible) Icons.Default.Close else Icons.Default.Search,
                                contentDescription = stringResource(R.string.search_apps_hint),
                                tint = EmeraldPrimary
                            )
                        }

                        IconButton(
                            onClick = onRefreshApps,
                            enabled = !isRefreshing,
                            modifier = Modifier.testTag("apps_refresh_button")
                        ) {
                            if (isRefreshing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = EmeraldPrimary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = stringResource(R.string.refresh_apps),
                                    tint = CyanSecondary
                                )
                            }
                        }
                    }
                }

                // حقل البحث القابل للطي
                AnimatedVisibility(visible = isSearchBarVisible) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = { Text(stringResource(R.string.search_apps_hint)) },
                        singleLine = true,
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = null)
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(Icons.Default.Close, contentDescription = "مسح")
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .testTag("apps_search_input")
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // أزرار التحكم الجماعي: قطع الإنترنت عن الكل / منح الإنترنت للكل دفعة واحدة
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { bulkConfirmAction = "BLOCK" },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bulk_block_all_apps_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Block,
                            contentDescription = null,
                            tint = CrimsonDanger,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.block_all_apps),
                            color = CrimsonDanger,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Button(
                        onClick = { bulkConfirmAction = "ALLOW" },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldPrimary,
                            contentColor = Color(0xFF022C22)
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bulk_allow_all_apps_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DoneAll,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.allow_all_apps),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // شرائح التصفية السريعة (مع شريحة التطبيقات المُراقَبة)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = filterMode == AppsFilterMode.ALL,
                        onClick = { onFilterModeChange(AppsFilterMode.ALL) },
                        label = { Text("الكل") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmeraldPrimary.copy(alpha = 0.2f),
                            selectedLabelColor = EmeraldPrimary
                        )
                    )
                    FilterChip(
                        selected = filterMode == AppsFilterMode.USER_ONLY,
                        onClick = { onFilterModeChange(AppsFilterMode.USER_ONLY) },
                        label = { Text("المستخدم") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmeraldPrimary.copy(alpha = 0.2f),
                            selectedLabelColor = EmeraldPrimary
                        )
                    )
                    FilterChip(
                        selected = filterMode == AppsFilterMode.MONITORED_ONLY,
                        onClick = { onFilterModeChange(AppsFilterMode.MONITORED_ONLY) },
                        label = { Text("المُراقَبة") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Radar,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyanSecondary.copy(alpha = 0.2f),
                            selectedLabelColor = CyanSecondary
                        ),
                        modifier = Modifier.testTag("filter_monitored_apps_chip")
                    )
                    FilterChip(
                        selected = filterMode == AppsFilterMode.BLOCKED_ONLY,
                        onClick = { onFilterModeChange(AppsFilterMode.BLOCKED_ONLY) },
                        label = { Text("المقيّدة") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CrimsonDanger.copy(alpha = 0.2f),
                            selectedLabelColor = CrimsonDanger
                        )
                    )
                    FilterChip(
                        selected = filterMode == AppsFilterMode.SYSTEM_ONLY,
                        onClick = { onFilterModeChange(AppsFilterMode.SYSTEM_ONLY) },
                        label = { Text("النظام") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmeraldPrimary.copy(alpha = 0.2f),
                            selectedLabelColor = EmeraldPrimary
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // رأس الجدول لتوضيح أعمدة (Wi-Fi) و (بيانات الهاتف)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "التطبيق المثبّت",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(46.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Wifi,
                            contentDescription = "Wi-Fi",
                            tint = EmeraldPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "واي فاي",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(46.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CellTower,
                            contentDescription = "Mobile Data",
                            tint = CyanSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "البيانات",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("installed_apps_list"),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(
                items = apps,
                key = { it.packageName }
            ) { app ->
                AppPermissionRowCard(
                    app = app,
                    onWifiToggle = { checked ->
                        onUpdatePermission(app, checked, app.allowMobile)
                    },
                    onMobileToggle = { checked ->
                        onUpdatePermission(app, app.allowWifi, checked)
                    },
                    onToggleMonitor = {
                        onToggleMonitorApp(app, !app.isMonitored)
                    },
                    onOpenBehavior = {
                        onOpenAppBehavior(app)
                    },
                    onUninstall = {
                        onUninstallApp(app)
                    }
                )
            }
        }
    }

    // نافذة تأكيد قطع/منح الإنترنت على جميع التطبيقات دفعة واحدة
    bulkConfirmAction?.let { actionType ->
        val isBlock = actionType == "BLOCK"
        AlertDialog(
            onDismissRequest = { bulkConfirmAction = null },
            title = {
                Text(
                    text = if (isBlock) "قطع الإنترنت عن جميع التطبيقات؟" else "منح الإنترنت لجميع التطبيقات؟",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (isBlock) {
                        "سيتم إلغاء صلاحية الواي فاي وبيانات الهاتف عن جميع التطبيقات المثبتة دفعة واحدة."
                    } else {
                        "سيتم منح صلاحية الاتصال عبر الواي فاي وبيانات الهاتف لجميع التطبيقات المثبتة دفعة واحدة."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (isBlock) onBlockAllInternet() else onAllowAllInternet()
                        bulkConfirmAction = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isBlock) CrimsonDanger else EmeraldPrimary,
                        contentColor = if (isBlock) Color.White else Color(0xFF022C22)
                    ),
                    modifier = Modifier.testTag("confirm_bulk_action_button")
                ) {
                    Text(if (isBlock) "تأكيد القطع عن الكل" else "تأكيد المنح للكل")
                }
            },
            dismissButton = {
                TextButton(onClick = { bulkConfirmAction = null }) {
                    Text("إلغاء")
                }
            }
        )
    }
}

@Composable
private fun AppPermissionRowCard(
    app: AppRuleEntity,
    onWifiToggle: (Boolean) -> Unit,
    onMobileToggle: (Boolean) -> Unit,
    onToggleMonitor: () -> Unit,
    onOpenBehavior: () -> Unit,
    onUninstall: () -> Unit
) {
    val iconBitmap = rememberAppIcon(app.packageName)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onOpenBehavior() }
            .testTag("app_row_${app.packageName}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (app.isMonitored) {
                CyanSecondary.copy(alpha = 0.09f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (iconBitmap != null) {
                    Image(
                        bitmap = iconBitmap,
                        contentDescription = app.appName,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(EmeraldPrimary.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Android,
                            contentDescription = app.appName,
                            tint = EmeraldPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = app.appName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (app.isSystemApp) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                            ) {
                                Text(
                                    text = "نظام",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                        if (app.isMonitored) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = CyanSecondary.copy(alpha = 0.22f)
                            ) {
                                Text(
                                    text = "مُراقَب",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanSecondary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = app.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // مربعا الاختيار (Wi-Fi و Mobile Data)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier.width(46.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Checkbox(
                            checked = app.allowWifi,
                            onCheckedChange = onWifiToggle,
                            colors = CheckboxDefaults.colors(checkedColor = EmeraldPrimary),
                            modifier = Modifier.testTag("wifi_checkbox_${app.packageName}")
                        )
                    }

                    Box(
                        modifier = Modifier.width(46.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Checkbox(
                            checked = app.allowMobile,
                            onCheckedChange = onMobileToggle,
                            colors = CheckboxDefaults.colors(checkedColor = CyanSecondary),
                            modifier = Modifier.testTag("mobile_checkbox_${app.packageName}")
                        )
                    }
                }
            }

            // شريط الأدوات السريع لكل تطبيق: مراقبة السلوك + فتح التفاصيل + إلغاء التثبيت
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(
                    onClick = onToggleMonitor,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.testTag("toggle_monitor_${app.packageName}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Radar,
                        contentDescription = null,
                        tint = if (app.isMonitored) CyanSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (app.isMonitored) "إيقاف المراقبة" else "مراقبة السلوك",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (app.isMonitored) CyanSecondary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = onOpenBehavior,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.testTag("open_behavior_${app.packageName}")
                    ) {
                        Text(
                            text = "التفاصيل (${app.allowedCount}/${app.blockedCount})",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldPrimary
                        )
                    }

                    if (!app.isSystemApp) {
                        IconButton(
                            onClick = onUninstall,
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("uninstall_app_${app.packageName}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = stringResource(R.string.uninstall_app),
                                tint = CrimsonDanger,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
