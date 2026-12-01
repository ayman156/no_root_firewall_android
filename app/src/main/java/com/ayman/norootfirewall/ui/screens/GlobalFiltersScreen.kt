package com.ayman.norootfirewall.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ayman.norootfirewall.R
import com.ayman.norootfirewall.data.GlobalFilterEntity
import com.ayman.norootfirewall.ui.theme.CrimsonDanger
import com.ayman.norootfirewall.ui.theme.CyanSecondary
import com.ayman.norootfirewall.ui.theme.EmeraldPrimary
import com.ayman.norootfirewall.ui.theme.MonoFontFamily

/**
 * شاشة الفلاتر العامة (Global Filters Screen)
 * تتيح للمستخدم إضافة فلاتر مخصصة بناءً على عناوين IP والمنافذ (Ports).
 * تنقسم إلى:
 * 1) "Pre-Filters" (فلاتر مسبقة) مع زر مستقل لإضافة فلتر جديد.
 * 2) "Post-Filters" (فلاتر لاحقة) مع زر مستقل لإضافة فلتر جديد.
 */
@Composable
fun GlobalFiltersScreen(
    preFilters: List<GlobalFilterEntity>,
    postFilters: List<GlobalFilterEntity>,
    onAddFilter: (
        title: String,
        phase: String,
        action: String,
        ipAddress: String,
        portText: String,
        protocol: String,
        applyOnWifi: Boolean,
        applyOnMobile: Boolean
    ) -> Unit,
    onToggleFilter: (Long, Boolean) -> Unit,
    onDeleteFilter: (Long) -> Unit
) {
    // حوار إضافة فلتر جديد ("PRE" أو "POST" أو null)
    var activeAddDialogPhase by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("global_filters_list"),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // ==================== القسم الأول: الفلاتر المسبقة (Pre-Filters) ====================
        item {
            FilterSectionHeader(
                title = stringResource(R.string.pre_filters_title),
                subtitle = "تُفحص قبل قواعد التطبيقات (مثالية لحظر خوادم التتبع أو السماح بـ DNS محدد)",
                badgeCount = preFilters.size,
                accentColor = EmeraldPrimary,
                buttonTestTag = "add_pre_filter_button",
                onAddClick = { activeAddDialogPhase = "PRE" }
            )
        }

        if (preFilters.isEmpty()) {
            item {
                EmptyFilterPhaseCard(
                    message = "لا توجد فلاتر مسبقة (Pre-Filters). اضغط على (إضافة فلتر جديد) لإضافة قاعدة IP/Port."
                )
            }
        } else {
            items(
                items = preFilters,
                key = { "pre_${it.id}" }
            ) { filter ->
                GlobalFilterItemCard(
                    filter = filter,
                    onToggle = { enabled -> onToggleFilter(filter.id, enabled) },
                    onDelete = { onDeleteFilter(filter.id) }
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
        }

        // ==================== القسم الثاني: الفلاتر اللاحقة (Post-Filters) ====================
        item {
            FilterSectionHeader(
                title = stringResource(R.string.post_filters_title),
                subtitle = "تُفحص كطبقة تدقيق إضافية للمنافذ والعناوين الحساسة (مثل Telnet 23 أو ADB 5555)",
                badgeCount = postFilters.size,
                accentColor = CyanSecondary,
                buttonTestTag = "add_post_filter_button",
                onAddClick = { activeAddDialogPhase = "POST" }
            )
        }

        if (postFilters.isEmpty()) {
            item {
                EmptyFilterPhaseCard(
                    message = "لا توجد فلاتر لاحقة (Post-Filters). اضغط على (إضافة فلتر جديد) لإضافة قاعدة."
                )
            }
        } else {
            items(
                items = postFilters,
                key = { "post_${it.id}" }
            ) { filter ->
                GlobalFilterItemCard(
                    filter = filter,
                    onToggle = { enabled -> onToggleFilter(filter.id, enabled) },
                    onDelete = { onDeleteFilter(filter.id) }
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    // نافذة إضافة فلتر مخصص جديد (IP + Port + Protocol + Action)
    activeAddDialogPhase?.let { phase ->
        AddGlobalFilterDialog(
            filterPhase = phase,
            onDismiss = { activeAddDialogPhase = null },
            onConfirm = { title, action, ip, port, proto, wifi, mobile ->
                onAddFilter(title, phase, action, ip, port, proto, wifi, mobile)
                activeAddDialogPhase = null
            }
        )
    }
}

@Composable
private fun FilterSectionHeader(
    title: String,
    subtitle: String,
    badgeCount: Int,
    accentColor: Color,
    buttonTestTag: String,
    onAddClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    Icon(
                        imageVector = if (accentColor == EmeraldPrimary) Icons.Default.FilterAlt else Icons.Default.Layers,
                        contentDescription = null,
                        tint = accentColor
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = accentColor.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = "$badgeCount",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelLarge,
                            color = accentColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Button(
                onClick = onAddClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = Color(0xFF022C22)
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(buttonTestTag)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.add_filter),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun EmptyFilterPhaseCard(message: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun GlobalFilterItemCard(
    filter: GlobalFilterEntity,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val isAllow = filter.action == "ALLOW"
    val badgeColor = if (isAllow) EmeraldPrimary else CrimsonDanger

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("filter_card_${filter.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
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
                    Icon(
                        imageVector = if (isAllow) Icons.Default.CheckCircle else Icons.Default.Block,
                        contentDescription = null,
                        tint = badgeColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = filter.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(
                        checked = filter.enabled,
                        onCheckedChange = onToggle,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = EmeraldPrimary
                        ),
                        modifier = Modifier.testTag("filter_switch_${filter.id}")
                    )
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("filter_delete_${filter.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "حذف الفلتر",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // تفاصيل IP والمنفذ والبروتوكول والشبكة
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = badgeColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = if (isAllow) "سماح (ALLOW)" else "منع (DENY)",
                        style = MaterialTheme.typography.labelMedium,
                        color = badgeColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    val portDisplay = if (filter.port <= 0) "*" else filter.port.toString()
                    Text(
                        text = "${filter.protocol} • ${filter.ipAddress}:$portDisplay",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                if (filter.applyOnWifi) {
                    Icon(
                        imageVector = Icons.Default.Wifi,
                        contentDescription = "Wi-Fi",
                        tint = EmeraldPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                if (filter.applyOnMobile) {
                    Icon(
                        imageVector = Icons.Default.CellTower,
                        contentDescription = "Mobile",
                        tint = CyanSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AddGlobalFilterDialog(
    filterPhase: String,
    onDismiss: () -> Unit,
    onConfirm: (
        title: String,
        action: String,
        ipAddress: String,
        portText: String,
        protocol: String,
        applyOnWifi: Boolean,
        applyOnMobile: Boolean
    ) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var action by remember { mutableStateOf("DENY") }
    var ipAddress by remember { mutableStateOf("*") }
    var portText by remember { mutableStateOf("443") }
    var protocol by remember { mutableStateOf("TCP") }
    var applyOnWifi by remember { mutableStateOf(true) }
    var applyOnMobile by remember { mutableStateOf(true) }

    val phaseLabel = if (filterPhase == "PRE") "فلتر مسبق (Pre-Filter)" else "فلتر لاحق (Post-Filter)"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "إضافة $phaseLabel",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("اسم الفلتر (مثال: حظر خادم خارجي)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_filter_title_input")
                )

                // نوع الإجراء: منع أو سماح
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = action == "DENY",
                        onClick = { action = "DENY" },
                        label = { Text("منع الاتصال (DENY)") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = action == "ALLOW",
                        onClick = { action = "ALLOW" },
                        label = { Text("سماح بالاتصال (ALLOW)") },
                        modifier = Modifier.weight(1f)
                    )
                }

                // حقل عنوان IP أو النطاق الفرعي CIDR
                OutlinedTextField(
                    value = ipAddress,
                    onValueChange = { ipAddress = it },
                    label = { Text("عنوان IP أو CIDR (مثال: 1.1.1.1 أو 192.168.1.0/24 أو *)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_filter_ip_input")
                )

                // حقل المنفذ (Port)
                OutlinedTextField(
                    value = portText,
                    onValueChange = { portText = it },
                    label = { Text("المنفذ Port (مثال: 443 أو 53 أو * للكل)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_filter_port_input")
                )

                // اختيار البروتوكول
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("ALL", "TCP", "UDP", "ICMP").forEach { proto ->
                        FilterChip(
                            selected = protocol == proto,
                            onClick = { protocol = proto },
                            label = { Text(proto) }
                        )
                    }
                }

                // خيارات تطبيق الفلتر على الواي فاي وبيانات الهاتف
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = applyOnWifi,
                            onCheckedChange = { applyOnWifi = it }
                        )
                        Text("واي فاي", style = MaterialTheme.typography.bodyMedium)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = applyOnMobile,
                            onCheckedChange = { applyOnMobile = it }
                        )
                        Text("بيانات الهاتف", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        title,
                        action,
                        ipAddress,
                        portText,
                        protocol,
                        applyOnWifi,
                        applyOnMobile
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldPrimary,
                    contentColor = Color(0xFF022C22)
                ),
                modifier = Modifier.testTag("dialog_save_filter_button")
            ) {
                Text("حفظ الفلتر", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}
