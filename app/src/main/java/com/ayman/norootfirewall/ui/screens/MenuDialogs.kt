package com.ayman.norootfirewall.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ayman.norootfirewall.ui.theme.CyanSecondary
import com.ayman.norootfirewall.ui.theme.EmeraldPrimary
import com.ayman.norootfirewall.ui.theme.MonoFontFamily
import androidx.compose.ui.platform.LocalUriHandler


/**
 * النوافذ المنبثقة الخاصة بالقائمة العلوية (Menu Dialogs):
 * 1. Export filters (تصدير الفلاتر)
 * 2. Import filters (استيراد الفلاتر)
 * 3. لماذا يحتاج اتصال VPN؟
 * 4. حول جدار ناري بلا رووت
 */
enum class FirewallMenuDialog {
    EXPORT_FILTERS,
    IMPORT_FILTERS,
    WHY_VPN,
    ABOUT_APP
}

@Composable
fun ExportFiltersDialog(
    exportedJson: String,
    onSaveToFile: () -> Unit,
    onDismiss: () -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.FileUpload,
                contentDescription = null,
                tint = EmeraldPrimary
            )
        },
        title = {
            Text(
                text = "تصدير الفلاتر (Export Filters)",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "يحتوي ملف JSON التالي على كافة الفلاتر العامة (Pre/Post Filters) وقواعد التطبيقات المحفوظة في قاعدة بيانات Room:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 240.dp)
                ) {
                    Text(
                        text = exportedJson,
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier
                            .padding(10.dp)
                            .verticalScroll(rememberScrollState())
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(exportedJson))
                            copied = true
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("copy_exported_json_button")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null)
                        Text(if (copied) " تم النسخ!" else " نسخ JSON")
                    }

                    Button(
                        onClick = onSaveToFile,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldPrimary,
                            contentColor = Color(0xFF022C22)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("save_exported_file_button")
                    ) {
                        Text("حفظ كملف", fontWeight = FontWeight.Bold)
                    }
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
fun ImportFiltersDialog(
    onPickFile: () -> Unit,
    onImportJsonText: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var jsonInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.FileDownload,
                contentDescription = null,
                tint = CyanSecondary
            )
        },
        title = {
            Text(
                text = "استيراد الفلاتر (Import Filters)",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "يمكنك اختيار ملف JSON محفوظ مسبقاً من ذاكرة الجهاز أو لصق محتوى الفلاتر مباشرة:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedButton(
                    onClick = onPickFile,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pick_import_file_button")
                ) {
                    Icon(Icons.Default.FileDownload, contentDescription = null)
                    Text(" اختيار ملف JSON من الجهاز")
                }

                OutlinedTextField(
                    value = jsonInput,
                    onValueChange = { jsonInput = it },
                    label = { Text("أو الصق كود JSON هنا...") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .testTag("import_json_text_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onImportJsonText(jsonInput) },
                enabled = jsonInput.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldPrimary,
                    contentColor = Color(0xFF022C22)
                ),
                modifier = Modifier.testTag("confirm_import_json_button")
            ) {
                Text("استيراد الآن", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}

@Composable
fun WhyVpnDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.VpnKey,
                contentDescription = null,
                tint = EmeraldPrimary
            )
        },
        title = {
            Text(
                text = "لماذا يحتاج اتصال VPN؟",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "في نظام Android، لا يُسمح للتطبيقات العادية بالتحكم في جدار الحماية الخاص بالنواة (iptables / nftables) إلا في حال وجود صلاحيات الروت (Root).",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "لذلك يستخدم تطبيق «جدار ناري بلا رووت» واجهة VpnService الرسمية المدمجة في أندرويد لإنشاء نفق شبكة محلي وهمي (Loopback TUN Interface) داخل هاتفك فقط.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EmeraldPrimary.copy(alpha = 0.12f)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "ضمان الخصوصية الكاملة (100% On-Device):",
                            style = MaterialTheme.typography.titleSmall,
                            color = EmeraldPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "• لا يتم إرسال أي بيانات إلى أي خادم VPN خارجي مطلقاً.\n• تتم تصفية حزم (TCP / UDP / ICMP) محلياً على معالج هاتفك.\n• التطبيقات المسموح لها تمر مباشرة بأقصى سرعة للإنترنت ودون استنزاف البطارية.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldPrimary,
                    contentColor = Color(0xFF022C22)
                )
            ) {
                Text("فهمت ذلك", fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
fun AboutFirewallDialog(onDismiss: () -> Unit) {
    val uriHandler = LocalUriHandler.current

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                tint = CyanSecondary
            )
        },
        title = {
            Text(
                text = "حول جدار ناري بلا رووت",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "الإصدار 1.0.0 (مفتوح المصدر - متوافق مع معايير F-Droid)",
                    style = MaterialTheme.typography.titleSmall,
                    color = EmeraldPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "تطبيق جدار ناري متكامل لنظام أندرويد يمنحك السيطرة الكاملة على صلاحيات وصول كل تطبيق للإنترنت عبر شبكات الواي فاي (Wi-Fi) وبيانات الهاتف (Mobile Data) دون الحاجة لصلاحيات الروت.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = CyanSecondary
                            )
                            Text(
                                text = "المواصفات التقنية والمعمارية:",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "• محرك فحص حزم IPv4/IPv6 مباشر عبر ByteBuffer\n• دعم الفلاتر المسبقة (Pre) واللاحقة (Post) وصيغ CIDR\n• قاعدة بيانات محلية مستقلة عبر AndroidX Room\n• خالٍ تماماً من مكتبات الإعلانات أو التتبع",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        },
        confirmButton = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldPrimary,
                        contentColor = Color(0xFF022C22)
                    )
                ) {
                    Text("إغلاق", fontWeight = FontWeight.Bold)
                }

                TextButton(
                    onClick = {
                        uriHandler.openUri("https://t.me/AYM_E2")
                    }
                ) {
                    Text(
                        text = "قناة المطور على تليجرام",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    )
}

