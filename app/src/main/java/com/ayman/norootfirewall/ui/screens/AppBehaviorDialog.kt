package com.ayman.norootfirewall.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import com.ayman.norootfirewall.data.AccessLogEntity
import com.ayman.norootfirewall.data.AppRuleEntity
import com.ayman.norootfirewall.ui.formatArabicLiveTimestamp
import com.ayman.norootfirewall.ui.formatTrafficBytes
import com.ayman.norootfirewall.ui.rememberAppIcon
import com.ayman.norootfirewall.ui.theme.AmberWarning
import com.ayman.norootfirewall.ui.theme.CrimsonDanger
import com.ayman.norootfirewall.ui.theme.CyanSecondary
import com.ayman.norootfirewall.ui.theme.EmeraldPrimary
import com.ayman.norootfirewall.ui.theme.MonoFontFamily

/**
 * نافذة مراقبة سلوك التطبيق والتحكم الكامل به (App Behavior Monitor & Actions Dialog)
 * - تمكين/إيقاف مراقبة سلوك تطبيق معين (`isMonitored`)
 * - عرض إحصائيات الاتصالات المسموحة والمحظورة وحجم البيانات
 * - عرض الوجهات والمنافذ التي تواصل معها التطبيق
 * - زر إلغاء تثبيت التطبيق (Uninstall) مع تأكيد
 */
@Composable
fun AppBehaviorDialog(
    app: AppRuleEntity,
    appLogs: List<AccessLogEntity>,
    onToggleMonitor: (Boolean) -> Unit,
    onUpdatePermissions: (allowWifi: Boolean, allowMobile: Boolean) -> Unit,
    onTestAppBehavior: () -> Unit,
    onUninstallApp: () -> Unit,
    onDismiss: () -> Unit
) {
    val iconBitmap = rememberAppIcon(app.packageName)
    var confirmUninstall by remember { mutableStateOf(false) }

    val uniqueDestinations = remember(appLogs) {
        appLogs.groupBy { "${it.destinationIp}:${it.destinationPort} (${it.protocol})" }
            .map { (endpoint, entries) ->
                Triple(endpoint, entries.size, entries.any { !it.isAllowed })
            }
            .sortedByDescending { it.second }
            .take(5)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (iconBitmap != null) {
                    Image(
                        bitmap = iconBitmap,
                        contentDescription = app.appName,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(EmeraldPrimary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Android,
                            contentDescription = app.appName,
                            tint = EmeraldPrimary
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.appName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = app.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // مفتاح تمكين مراقبة سلوك التطبيق
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (app.isMonitored) {
                        EmeraldPrimary.copy(alpha = 0.14f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Radar,
                                contentDescription = null,
                                tint = if (app.isMonitored) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Column {
                                Text(
                                    text = stringResource(R.string.monitor_app_behavior),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (app.isMonitored) {
                                        "المراقبة مفعّلة: يتم تنبيهك وتسجيل كل وجهة جديدة"
                                    } else {
                                        "فعّل لتتبع الوجهات والاتصالات وتنبيهات هذا التطبيق"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = app.isMonitored,
                            onCheckedChange = onToggleMonitor,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = EmeraldPrimary
                            ),
                            modifier = Modifier.testTag("dialog_monitor_switch")
                        )
                    }
                }

                // مربعا السماح السريع (Wi-Fi / Mobile)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = app.allowWifi,
                            onCheckedChange = { onUpdatePermissions(it, app.allowMobile) },
                            colors = CheckboxDefaults.colors(checkedColor = EmeraldPrimary)
                        )
                        Text("واي فاي", style = MaterialTheme.typography.bodyMedium)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = app.allowMobile,
                            onCheckedChange = { onUpdatePermissions(app.allowWifi, it) },
                            colors = CheckboxDefaults.colors(checkedColor = CyanSecondary)
                        )
                        Text("بيانات الهاتف", style = MaterialTheme.typography.bodyMedium)
                    }
                }

                // بطاقات الإحصائيات السلوكية
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BehaviorStatChip(
                        label = "مسموح",
                        value = "${app.allowedCount}",
                        color = EmeraldPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    BehaviorStatChip(
                        label = "مرفوض",
                        value = "${app.blockedCount}",
                        color = CrimsonDanger,
                        modifier = Modifier.weight(1f)
                    )
                    BehaviorStatChip(
                        label = "البيانات",
                        value = formatTrafficBytes(app.totalBytes),
                        color = CyanSecondary,
                        modifier = Modifier.weight(1f)
                    )
                }

                // الوجهات والمنافذ الأكثر اتصالاً
                if (uniqueDestinations.isNotEmpty()) {
                    Text(
                        text = "أبرز الوجهات والمنافذ المتصل بها:",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        uniqueDestinations.forEach { (endpoint, count, hasBlocked) ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = endpoint,
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$count طلب",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (hasBlocked) CrimsonDanger else EmeraldPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()

                // سجل السلوك اللحظي للتطبيق
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "سجل اتصالات التطبيق (${appLogs.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(
                        onClick = onTestAppBehavior,
                        modifier = Modifier.testTag("dialog_test_app_packet_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = null,
                            tint = CyanSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("اختبار اتصال", style = MaterialTheme.typography.labelMedium)
                    }
                }

                if (appLogs.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Visibility,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "لم يتم رصد اتصالات مسجلة لهذا التطبيق بعد. اضغط «اختبار اتصال» أو شغّل التطبيق.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 150.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        items(appLogs.take(20), key = { it.id }) { log ->
                            val color = if (log.isAllowed) EmeraldPrimary else CrimsonDanger
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = if (log.isAllowed) Icons.Default.CheckCircle else Icons.Default.Block,
                                            contentDescription = null,
                                            tint = color,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "${log.destinationIp}:${log.destinationPort} (${log.protocol})",
                                            fontFamily = MonoFontFamily,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = formatArabicLiveTimestamp(log.timestamp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // خيار إلغاء التثبيت (لتطبيقات المستخدم فقط)
                if (!app.isSystemApp) {
                    if (!confirmUninstall) {
                        OutlinedButton(
                            onClick = { confirmUninstall = true },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dialog_uninstall_app_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteForever,
                                contentDescription = null,
                                tint = CrimsonDanger,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.uninstall_app),
                                color = CrimsonDanger,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = CrimsonDanger.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "هل تريد بالتأكيد فتح نافذة النظام لإلغاء تثبيت «${app.appName}»؟",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CrimsonDanger,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            confirmUninstall = false
                                            onUninstallApp()
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = CrimsonDanger,
                                            contentColor = Color.White
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("dialog_confirm_uninstall_button")
                                    ) {
                                        Text("تأكيد الإزالة")
                                    }
                                    OutlinedButton(
                                        onClick = { confirmUninstall = false },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("تراجع")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = "ملاحظة: هذا تطبيق نظام مدمج ولا يدعم الإزالة المباشرة.",
                        style = MaterialTheme.typography.labelMedium,
                        color = AmberWarning
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق")
            }
        }
    )
}

@Composable
private fun BehaviorStatChip(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.13f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelLarge,
                color = color,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
