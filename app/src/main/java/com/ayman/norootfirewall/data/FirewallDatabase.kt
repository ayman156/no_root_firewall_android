package com.ayman.norootfirewall.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * قاعدة بيانات Room الرئيسية لتطبيق "جدار ناري بلا رووت"
 * تستخدم Singleton آمن للتعدد الخيطي (Thread-safe) ليتم الوصول إليها من كل من
 * خدمة `MyVpnService` في الخلفية وواجهة المستخدم `FirewallViewModel`.
 */
@Database(
    entities = [
        AppRuleEntity::class,
        GlobalFilterEntity::class,
        AccessLogEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class FirewallDatabase : RoomDatabase() {

    abstract fun firewallDao(): FirewallDao

    companion object {
        @Volatile
        private var INSTANCE: FirewallDatabase? = null
        private val dbScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun getInstance(context: Context): FirewallDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    FirewallDatabase::class.java,
                    "noroot_firewall.db"
                )
                    .fallbackToDestructiveMigration()
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            // إضافة فلاتر افتراضية تعليمية/عملية عند التثبيت الأول
                            dbScope.launch {
                                INSTANCE?.firewallDao()?.let { dao ->
                                    seedDefaultFilters(dao)
                                }
                            }
                        }
                    })
                    .build()
                INSTANCE = instance
                instance
            }
        }

        private suspend fun seedDefaultFilters(dao: FirewallDao) {
            if (dao.getAllGlobalFiltersOnce().isNotEmpty()) return

            val defaults = listOf(
                GlobalFilterEntity(
                    title = "السماح بخادم DNS الآمن (Cloudflare)",
                    filterPhase = "PRE",
                    action = "ALLOW",
                    ipAddress = "1.1.1.1",
                    port = 53,
                    protocol = "UDP",
                    applyOnWifi = true,
                    applyOnMobile = true,
                    enabled = true
                ),
                GlobalFilterEntity(
                    title = "حظر منفذ NetBIOS غير الآمن (TCP/UDP 139)",
                    filterPhase = "PRE",
                    action = "DENY",
                    ipAddress = "*",
                    port = 139,
                    protocol = "ALL",
                    applyOnWifi = true,
                    applyOnMobile = true,
                    enabled = true
                ),
                GlobalFilterEntity(
                    title = "حظر خوادم التتبع التجريبية (198.51.100.0/24)",
                    filterPhase = "PRE",
                    action = "DENY",
                    ipAddress = "198.51.100.0/24",
                    port = 0,
                    protocol = "ALL",
                    applyOnWifi = true,
                    applyOnMobile = true,
                    enabled = true
                ),
                GlobalFilterEntity(
                    title = "حظر Telnet غير المشفر لجميع التطبيقات (منفذ 23)",
                    filterPhase = "POST",
                    action = "DENY",
                    ipAddress = "*",
                    port = 23,
                    protocol = "TCP",
                    applyOnWifi = true,
                    applyOnMobile = true,
                    enabled = true
                ),
                GlobalFilterEntity(
                    title = "فحص إضافي لمنفذ التعديل البعيد (5555 ADB)",
                    filterPhase = "POST",
                    action = "DENY",
                    ipAddress = "*",
                    port = 5555,
                    protocol = "TCP",
                    applyOnWifi = true,
                    applyOnMobile = true,
                    enabled = true
                )
            )
            dao.insertGlobalFilters(defaults)
        }
    }
}
