package com.ayman.norootfirewall.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 1. جدول قواعد التطبيقات (App Rules Table)
 * يخزن صلاحيات الاتصال بالإنترنت لكل تطبيق مثبت على الجهاز بشكل مستقل
 * لكل من شبكة الواي فاي (Wi-Fi) وبيانات الهاتف (Mobile Data)،
 * وحالة "قيد الانتظار" (Pending)، وخيار "مراقبة السلوك" (isMonitored).
 */
@Entity(
    tableName = "app_rules",
    indices = [
        Index(value = ["isPending"]),
        Index(value = ["appName"]),
        Index(value = ["isMonitored"])
    ]
)
data class AppRuleEntity(
    @PrimaryKey
    val packageName: String,
    val uid: Int,
    val appName: String,
    val isSystemApp: Boolean = false,
    val allowWifi: Boolean = true,
    val allowMobile: Boolean = true,
    /**
     * يشير إلى أن التطبيق حاول الاتصال بالإنترنت ولم يقم المستخدم بعد بتحديد قاعدته النهائية
     * فيظهر في تبويب "قيد الانتظار" (Pending).
     */
    val isPending: Boolean = false,
    val isConfiguredByUser: Boolean = false,
    /**
     * تمكين مراقبة سلوك هذا التطبيق بشكل مفصل (تتبع الوجهات والمنافذ وحجم البيانات والتنبيهات).
     */
    val isMonitored: Boolean = false,
    val lastAttemptDestination: String = "",
    val lastAttemptPort: Int = 0,
    val lastAttemptProtocol: String = "TCP",
    val lastAttemptTime: Long = 0L,
    val blockedCount: Int = 0,
    val allowedCount: Int = 0,
    val totalBytes: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * 2. جدول الفلاتر العامة المخصصة (Global Filters Table)
 * ينقسم إلى:
 * - "PRE" (Pre-Filters / فلاتر مسبقة): تُطبق على الحزمة قبل فحص قواعد التطبيقات.
 * - "POST" (Post-Filters / فلاتر لاحقة): تُطبق بعد فحص قواعد التطبيقات لتخصيص عناوين أو منافذ إضافية.
 */
@Entity(
    tableName = "global_filters",
    indices = [Index(value = ["filterPhase", "enabled"])]
)
data class GlobalFilterEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    /** "PRE" للفلاتر المسبقة أو "POST" للفلاتر اللاحقة */
    val filterPhase: String,
    /** "ALLOW" للسماح أو "DENY" للمنع */
    val action: String,
    /**
     * عنوان IP المستهدف:
     * يدعم عنوان محدد (مثل 1.1.1.1)، أو نطاق CIDR (مثل 192.168.1.0/24)، أو "*" لجميع العناوين.
     */
    val ipAddress: String = "*",
    /**
     * رقم المنفذ (Port):
     * 0 يعني جميع المنافذ (*)، أو رقم محدد مثل 53 (DNS) أو 443 (HTTPS) أو 80 (HTTP).
     */
    val port: Int = 0,
    /** البروتوكول: "ALL", "TCP", "UDP", "ICMP" */
    val protocol: String = "ALL",
    val applyOnWifi: Boolean = true,
    val applyOnMobile: Boolean = true,
    val enabled: Boolean = true,
    val hitCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * 3. جدول سجل محاولات الاتصال (Access Logs Table)
 * يسجل محاولات الاتصال المسموحة والمرفوضة بالتفصيل (التطبيق، IP، المنفذ، البروتوكول، الشبكة، والوقت).
 */
@Entity(
    tableName = "access_logs",
    indices = [Index(value = ["timestamp"]), Index(value = ["packageName"])]
)
data class AccessLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val packageName: String,
    val appName: String,
    val protocol: String,
    val sourceIp: String,
    val sourcePort: Int = 0,
    val destinationIp: String,
    val destinationPort: Int,
    /** "Wi-Fi" أو "Mobile" */
    val networkType: String,
    val isAllowed: Boolean,
    /** سبب القرار (مثل: "قاعدة التطبيق"، "فلتر مسبق: حظر التتبع"، "قيد الانتظار") */
    val matchedRule: String,
    val packetSize: Int = 64,
    val timestamp: Long = System.currentTimeMillis()
)
