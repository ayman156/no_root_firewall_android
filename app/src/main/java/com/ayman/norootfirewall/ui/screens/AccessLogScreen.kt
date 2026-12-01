package com.ayman.norootfirewall.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ayman.norootfirewall.R
import com.ayman.norootfirewall.data.AccessLogEntity
import com.ayman.norootfirewall.ui.LogsFilterMode
import com.ayman.norootfirewall.ui.formatArabicLiveTimestamp
import com.ayman.norootfirewall.ui.formatTrafficBytes
import com.ayman.norootfirewall.ui.rememberAppIcon
import com.ayman.norootfirewall.ui.theme.CrimsonDanger
import com.ayman.norootfirewall.ui.theme.CyanSecondary
import com.ayman.norootfirewall.ui.theme.EmeraldPrimary
import com.ayman.norootfirewall.ui.theme.MonoFontFamily
import com.ayman.norootfirewall.vpn.LiveConnectionInfo
import com.ayman.norootfirewall.vpn.VpnTelemetryState

/**
 * شاشة "سجل الدخول وحركة المرور اللحظية" (Real-time Access Log & Live Connections)
 * تعرض:
 * 1. شريط حالة البث المباشر (Live Traffic) مع عدادات الحزم والبيانات وزر إيقاف/استئناف التحديث اللحظي.
 * 2. تبويباً فرعياً بين:
 *    - "الاتصالات النشطة (Live Flows)": يعرض الاتصالات الجارية مع عدد الحزم والحجم والمسار `Src -> Dst`.
 *    - "السجل اللحظي (Packet Stream)": يعرض تسلسل الحزم المسموحة والمرفوضة لحظة بلحظة بالثانية.
 * 3. بحث فوري حسب اسم التطبيق أو عنوان IP أو المنفذ، مع إمكانية النقر على أي اتصال لفتح مراقب سلوك التطبيق.
 */
@Composable
fun AccessLogScreen(
    telemetry: VpnTelemetryState,
    liveConnections: List<LiveConnectionInfo>,
    logs: List<AccessLogEntity>,
    filterMode: LogsFilterMode,
    searchQuery: String,
    isPaused: Boolean,
    onFilterModeChange: (LogsFilterMode) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onTogglePause: () -> Unit,
    onSimulatePacket: () -> Unit,
    onClearLogs: () -> Unit,
    onInspectApp: (String) -> Unit
) {
    // 0 = السجل اللحظي (Packet Stream), 1 = الاتصالات النشطة (Live Flows)
    var selectedSubTab by remember { mutableIntStateOf(0) }

    // تجميد نسخة العرض مؤقتاً عند ضغط المستخدم على زر "إيقاف التحديث مؤقتاً"
    var frozenLogs by remember { mutableStateOf(logs) }
    var frozenConnections by remember { mutableStateOf(liveConnections) }
    LaunchedEffect(logs, liveConnections, isPaused) {
        if (!isPaused) {
            frozenLogs = logs
            frozenConnections = liveConnections
        }
    }
    val displayedLogs = if (isPaused) frozenLogs else logs
    val displayedConnections = if (isPaused) frozenConnections else liveConnections

    val infiniteTransition = rememberInfiniteTransition(label = "live_dot")
    val liveDotAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "live_dot_alpha"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        // بطاقة رأس حركة المرور اللحظية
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
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .alpha(if (isPaused) 0.4f else liveDotAlpha)
                                .clip(CircleShape)
                                .background(if (isPaused) Color(0xFFF59E0B) else EmeraldPrimary)
                        )
                        Column {
                            Text(
                                text = if (isPaused) "حركة المرور (متوقفة للمعاينة)" else "حركة المرور اللحظية (مباشر)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "حزم: ${telemetry.inspectedPackets} • مسموح: ${telemetry.allowedPackets} • مرفوض: ${telemetry.blockedPackets} • ${formatTrafficBytes(telemetry.totalBytesInspected)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onTogglePause,
                            modifier = Modifier.testTag("toggle_live_pause_button")
                        ) {
                            Icon(
                                imageVector = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                contentDescription = if (isPaused) "استئناف البث اللحظي" else "إيقاف مؤقت للمعاينة",
                                tint = if (isPaused) EmeraldPrimary else CyanSecondary
                            )
                        }

                        OutlinedButton(
                            onClick = onSimulatePacket,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("simulate_log_packet_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = null,
                                tint = CyanSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("فحص", style = MaterialTheme.typography.labelMedium)
                        }

                        IconButton(
                            onClick = onClearLogs,
                            modifier = Modifier.testTag("clear_logs_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteSweep,
                                contentDescription = stringResource(R.string.clear_logs),
                                tint = CrimsonDanger
                            )
                        }
                    }
                }

                // حقل البحث في السجل والاتصالات الحية
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("ابحث بالتطبيق، عنوان IP، أو المنفذ (Port)...") },
                    singleLine = true,
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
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
                        .testTag("logs_search_input")
                )

                // مبدّل العرض: السجل اللحظي مقابل الاتصالات النشطة الحية
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = { selectedSubTab = 0 },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selectedSubTab == 0) EmeraldPrimary else MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("subtab_packet_stream")
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                tint = if (selectedSubTab == 0) Color(0xFF022C22) else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "السجل اللحظي (${displayedLogs.size})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (selectedSubTab == 0) Color(0xFF022C22) else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Surface(
                        onClick = { selectedSubTab = 1 },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selectedSubTab == 1) CyanSecondary else MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("subtab_live_connections")
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.SwapVert,
                                contentDescription = null,
                                tint = if (selectedSubTab == 1) Color(0xFF083344) else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "الاتصالات الحية (${displayedConnections.size})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (selectedSubTab == 1) Color(0xFF083344) else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // فلاتر الحالة السريعة
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = filterMode == LogsFilterMode.ALL,
                        onClick = { onFilterModeChange(LogsFilterMode.ALL) },
                        label = { Text("الكل") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyanSecondary.copy(alpha = 0.2f),
                            selectedLabelColor = CyanSecondary
                        )
                    )
                    FilterChip(
                        selected = filterMode == LogsFilterMode.ALLOWED_ONLY,
                        onClick = { onFilterModeChange(LogsFilterMode.ALLOWED_ONLY) },
                        label = { Text("مسموح فقط") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmeraldPrimary.copy(alpha = 0.2f),
                            selectedLabelColor = EmeraldPrimary
                        )
                    )
                    FilterChip(
                        selected = filterMode == LogsFilterMode.BLOCKED_ONLY,
                        onClick = { onFilterModeChange(LogsFilterMode.BLOCKED_ONLY) },
                        label = { Text("مرفوض فقط") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CrimsonDanger.copy(alpha = 0.2f),
                            selectedLabelColor = CrimsonDanger
                        )
                    )
                    FilterChip(
                        selected = filterMode == LogsFilterMode.MONITORED_APPS_ONLY,
                        onClick = { onFilterModeChange(LogsFilterMode.MONITORED_APPS_ONLY) },
                        label = { Text("المُراقَبة فقط") },
                        leadingIcon = {
                            Icon(Icons.Default.Radar, contentDescription = null, modifier = Modifier.size(15.dp))
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmeraldPrimary.copy(alpha = 0.2f),
                            selectedLabelColor = EmeraldPrimary
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (selectedSubTab == 1) {
            if (displayedConnections.isEmpty()) {
                EmptyTrafficPlaceholder(
                    title = "لا توجد اتصالات حية نشطة حالياً",
                    subtitle = "عند مرور حزم الشبكة عبر الجدار الناري ستظهر الاتصالات النشطة هنا مع المسار الكامل (Source → Destination) وعدد الحزم لحظياً."
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("live_connections_list"),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = displayedConnections,
                        key = { it.flowKey }
                    ) { flow ->
                        LiveConnectionCard(
                            flow = flow,
                            onClick = { onInspectApp(flow.packageName) }
                        )
                    }
                }
            }
        } else {
            if (displayedLogs.isEmpty()) {
                EmptyTrafficPlaceholder(
                    title = "لا توجد سجلات اتصال حالياً",
                    subtitle = "سيتم عرض جميع محاولات الاتصال (التطبيق، المسار IP:Port، الحجم، والوقت بالثانية) فور اعتراض الحزم أو الضغط على زر (فحص)."
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("access_logs_list"),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = displayedLogs,
                        key = { it.id }
                    ) { logEntry ->
                        AccessLogItemCard(
                            log = logEntry,
                            onClick = { onInspectApp(logEntry.packageName) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyTrafficPlaceholder(
    title: String,
    subtitle: String
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = CyanSecondary.copy(alpha = 0.14f),
                modifier = Modifier.size(76.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = CyanSecondary,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun LiveConnectionCard(
    flow: LiveConnectionInfo,
    onClick: () -> Unit
) {
    val iconBitmap = rememberAppIcon(flow.packageName)
    val statusColor = if (flow.isAllowed) EmeraldPrimary else CrimsonDanger

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .testTag("live_flow_${flow.flowKey}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (iconBitmap != null) {
                        Image(
                            bitmap = iconBitmap,
                            contentDescription = flow.appName,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(statusColor.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Android,
                                contentDescription = flow.appName,
                                tint = statusColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = flow.appName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (flow.isMonitored) {
                                Icon(
                                    imageVector = Icons.Default.Radar,
                                    contentDescription = "تطبيق مُراقَب",
                                    tint = CyanSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        Text(
                            text = flow.matchedRule,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = statusColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "${flow.packetCount} حزمة • ${formatTrafficBytes(flow.bytesCount)}",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelMedium,
                            color = statusColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = formatArabicLiveTimestamp(flow.lastSeenAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val srcPortStr = if (flow.sourcePort > 0) ":${flow.sourcePort}" else ""
                    Text(
                        text = "${flow.sourceIp}$srcPortStr  ←  ${flow.destinationIp}:${flow.destinationPort}",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${flow.protocol} • ${flow.networkType}",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                        color = CyanSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun AccessLogItemCard(
    log: AccessLogEntity,
    onClick: () -> Unit
) {
    val iconBitmap = rememberAppIcon(log.packageName)
    val statusColor = if (log.isAllowed) EmeraldPrimary else CrimsonDanger

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .testTag("log_item_${log.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (iconBitmap != null) {
                        Image(
                            bitmap = iconBitmap,
                            contentDescription = log.appName,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(statusColor.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Android,
                                contentDescription = log.appName,
                                tint = statusColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = log.appName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = log.matchedRule,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = statusColor.copy(alpha = 0.16f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (log.isAllowed) Icons.Default.CheckCircle else Icons.Default.Block,
                                contentDescription = null,
                                tint = statusColor,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (log.isAllowed) "مسموح" else "مرفوض",
                                style = MaterialTheme.typography.labelMedium,
                                color = statusColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = formatArabicLiveTimestamp(log.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    val srcPortStr = if (log.sourcePort > 0) ":${log.sourcePort}" else ""
                    Text(
                        text = "${log.sourceIp}$srcPortStr ← ${log.destinationIp}:${log.destinationPort}",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                Text(
                    text = "${log.protocol} • ${log.networkType} • ${log.packetSize}B",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelMedium,
                    color = CyanSecondary
                )
            }
        }
    }
}
