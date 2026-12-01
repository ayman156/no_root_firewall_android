package com.ayman.norootfirewall.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ayman.norootfirewall.R
import com.ayman.norootfirewall.data.AppRuleEntity
import com.ayman.norootfirewall.ui.theme.CrimsonDanger
import com.ayman.norootfirewall.ui.theme.CyanSecondary
import com.ayman.norootfirewall.ui.theme.EmeraldPrimary
import com.ayman.norootfirewall.ui.theme.MonoFontFamily
import com.ayman.norootfirewall.vpn.VpnTelemetryState

@Composable
fun HomeScreen(
    telemetry: VpnTelemetryState,
    autoStartOnBoot: Boolean,
    pendingCount: Int,
    totalAppsCount: Int,
    blockedAppsCount: Int,
    activeFiltersCount: Int,
    sampleApp: AppRuleEntity?,
    onToggleVpn: () -> Unit,
    onAutoStartChange: (Boolean) -> Unit,
    onTestPacket: (String, Int, String) -> Unit,
    onNavigateToPending: () -> Unit
) {
    val isRunning = telemetry.isRunning
    val infiniteTransition = rememberInfiniteTransition(label = "shield_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isRunning) 1.09f else 1.02f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val statusColor by animateColorAsState(
        targetValue = if (isRunning) EmeraldPrimary else MaterialTheme.colorScheme.outline,
        animationSpec = tween(400),
        label = "status_color"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier.widthIn(max = 600.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // بطاقة الحالة العلوية ونوع الشبكة الحالية
            Surface(
                shape = RoundedCornerShape(50),
                color = if (isRunning) {
                    EmeraldPrimary.copy(alpha = 0.14f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                },
                modifier = Modifier
                    .border(
                        width = 1.dp,
                        color = statusColor.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(50)
                    )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (telemetry.isWifiActive) Icons.Default.Wifi else Icons.Default.CellTower,
                        contentDescription = telemetry.currentNetworkType,
                        tint = if (isRunning) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isRunning) {
                            "الحماية نشطة • الشبكة الحالية: ${if (telemetry.isWifiActive) "واي فاي (Wi-Fi)" else "بيانات الهاتف"}"
                        } else {
                            "الجدار الناري متوقف • الشبكة: ${if (telemetry.isWifiActive) "واي فاي (Wi-Fi)" else "بيانات الهاتف"}"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isRunning) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // الزر الدائري الكبير للتشغيل (ابدأ) والإيقاف (توقف)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(220.dp)
            ) {
                // حلقات الرادار الزخرفية حول زر التشغيل
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .scale(pulseScale)
                ) {
                    val strokeColor = if (isRunning) EmeraldPrimary else Color(0xFF64748B)
                    drawCircle(
                        color = strokeColor.copy(alpha = 0.18f),
                        radius = size.minDimension / 2f,
                        style = Stroke(width = 3.dp.toPx())
                    )
                    drawCircle(
                        color = strokeColor.copy(alpha = 0.10f),
                        radius = size.minDimension / 2.3f
                    )
                }

                // الزر الفعلي الكبير (ابدأ / توقف)
                Surface(
                    onClick = onToggleVpn,
                    shape = CircleShape,
                    color = Color.Transparent,
                    shadowElevation = if (isRunning) 16.dp else 6.dp,
                    modifier = Modifier
                        .size(172.dp)
                        .clip(CircleShape)
                        .background(
                            brush = if (isRunning) {
                                Brush.linearGradient(
                                    colors = listOf(Color(0xFF059669), Color(0xFF047857), Color(0xFF064E3B))
                                )
                            } else {
                                Brush.linearGradient(
                                    colors = listOf(Color(0xFF1E293B), Color(0xFF0F172A))
                                )
                            }
                        )
                        .border(
                            width = 3.dp,
                            color = if (isRunning) EmeraldPrimary else MaterialTheme.colorScheme.outline,
                            shape = CircleShape
                        )
                        .testTag("vpn_toggle_button")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (isRunning) Icons.Default.GppGood else Icons.Default.PowerSettingsNew,
                            contentDescription = if (isRunning) stringResource(R.string.btn_stop_vpn) else stringResource(R.string.btn_start_vpn),
                            tint = if (isRunning) Color.White else EmeraldPrimary,
                            modifier = Modifier.size(52.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (isRunning) {
                                stringResource(R.string.btn_stop_vpn)
                            } else {
                                stringResource(R.string.btn_start_vpn)
                            },
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isRunning) "اضغط للإيقاف" else "اضغط للتشغيل",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // خيار (Checkbox) "تشغيل تلقائي عند تشغيل الجوال" (Auto-start on boot)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onAutoStartChange(!autoStartOnBoot) }
                    .testTag("auto_start_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = EmeraldPrimary.copy(alpha = 0.15f),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Security,
                                    contentDescription = null,
                                    tint = EmeraldPrimary
                                )
                            }
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.auto_start_boot),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "تفعيل خدمة الجدار الناري تلقائياً فور إقلاع نظام أندرويد",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Checkbox(
                        checked = autoStartOnBoot,
                        onCheckedChange = onAutoStartChange,
                        colors = CheckboxDefaults.colors(
                            checkedColor = EmeraldPrimary
                        ),
                        modifier = Modifier.testTag("auto_start_checkbox")
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // تنبيه التطبيقات قيد الانتظار إذا وجدت
            if (pendingCount > 0) {
                Card(
                    onClick = onNavigateToPending,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pending_alert_card"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFF78350F).copy(alpha = 0.28f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.GppMaybe,
                                contentDescription = null,
                                tint = Color(0xFFF59E0B),
                                modifier = Modifier.size(28.dp)
                            )
                            Column {
                                Text(
                                    text = "يوجد $pendingCount تطبيقات قيد الانتظار",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "حاولت الاتصال بالإنترنت وتنتظر قرار السماح أو المنع",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = "مراجعة ←",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFFF59E0B)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            // شبكة إحصائيات الفحص المباشر (4 بطاقات)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatMetricCard(
                    title = "التطبيقات المفحوصة",
                    value = "$totalAppsCount",
                    subtitle = "$blockedAppsCount مقيّدة",
                    accentColor = CyanSecondary,
                    modifier = Modifier.weight(1f)
                )
                StatMetricCard(
                    title = "الفلاتر العامة النشطة",
                    value = "$activeFiltersCount",
                    subtitle = "Pre & Post Filters",
                    accentColor = EmeraldPrimary,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatMetricCard(
                    title = "حزم مسموحة (Allowed)",
                    value = "${telemetry.allowedPackets}",
                    subtitle = "توجيه مباشر آمن",
                    accentColor = EmeraldPrimary,
                    modifier = Modifier.weight(1f)
                )
                StatMetricCard(
                    title = "حزم محظورة (Blocked)",
                    value = "${telemetry.blockedPackets}",
                    subtitle = "تم إسقاطها عبر TUN",
                    accentColor = CrimsonDanger,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // أداة فحص واختبار معالج الحزم (Packet Parser Live Tester)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = null,
                            tint = CyanSecondary
                        )
                        Text(
                            text = "اختبار محرك تصفية الحزم (TCP/UDP Packet Inspector)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "يمكنك توليد حزمة IPv4 حقيقية وتمريرها عبر محلل ByteBuffer للتحقق الفوري من الفلاتر المسبقة وقواعد التطبيقات وتسجيلها في سجل الدخول:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onTestPacket("1.1.1.1", 53, "UDP") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("test_dns_packet_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "فحص DNS (1.1.1.1:53)",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        Button(
                            onClick = { onTestPacket("198.51.100.42", 443, "TCP") },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CrimsonDanger.copy(alpha = 0.85f),
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("test_blocked_packet_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "فحص تتبع (محظور)",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun StatMetricCard(
    title: String,
    value: String,
    subtitle: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = accentColor
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            )
        }
    }
}
