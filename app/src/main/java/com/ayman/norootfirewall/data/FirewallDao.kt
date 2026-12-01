package com.ayman.norootfirewall.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * واجهة الوصول لبيانات الجدار الناري (Firewall DAO)
 * توفر تدفقات تفاعلية (Flow) لتحديث واجهة Jetpack Compose فورياً،
 * بالإضافة إلى دوال معلقة (suspend) لتحديث القواعد وحفظ سجلات الحزم ومراقبة سلوك التطبيقات.
 */
@Dao
interface FirewallDao {

    // ==================== 1. قواعد التطبيقات (App Rules) ====================

    @Query("SELECT * FROM app_rules ORDER BY isSystemApp ASC, appName COLLATE NOCASE ASC")
    fun observeAllAppRules(): Flow<List<AppRuleEntity>>

    @Query("SELECT * FROM app_rules WHERE isPending = 1 ORDER BY lastAttemptTime DESC")
    fun observePendingAppRules(): Flow<List<AppRuleEntity>>

    @Query("SELECT * FROM app_rules")
    suspend fun getAllAppRulesOnce(): List<AppRuleEntity>

    @Query("SELECT * FROM app_rules WHERE packageName = :packageName LIMIT 1")
    suspend fun getAppRuleByPackage(packageName: String): AppRuleEntity?

    @Query("SELECT * FROM app_rules WHERE uid = :uid LIMIT 1")
    suspend fun getAppRuleByUid(uid: Int): AppRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppRule(rule: AppRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppRules(rules: List<AppRuleEntity>)

    @Query(
        """
        UPDATE app_rules 
        SET allowWifi = :allowWifi, 
            allowMobile = :allowMobile, 
            isPending = 0, 
            isConfiguredByUser = 1, 
            updatedAt = :updatedAt 
        WHERE packageName = :packageName
        """
    )
    suspend fun updateAppPermissions(
        packageName: String,
        allowWifi: Boolean,
        allowMobile: Boolean,
        updatedAt: Long = System.currentTimeMillis()
    )

    /**
     * قطع أو منح الإنترنت عن جميع التطبيقات دفعة واحدة (Bulk Toggle)
     */
    @Query(
        """
        UPDATE app_rules 
        SET allowWifi = :allowWifi, 
            allowMobile = :allowMobile, 
            isPending = 0,
            isConfiguredByUser = 1,
            updatedAt = :updatedAt
        """
    )
    suspend fun updateAllAppsPermissions(
        allowWifi: Boolean,
        allowMobile: Boolean,
        updatedAt: Long = System.currentTimeMillis()
    )

    /**
     * تفعيل أو تعطيل مراقبة السلوك لتطبيق محدد
     */
    @Query("UPDATE app_rules SET isMonitored = :isMonitored, updatedAt = :updatedAt WHERE packageName = :packageName")
    suspend fun setAppMonitored(
        packageName: String,
        isMonitored: Boolean,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("DELETE FROM app_rules WHERE packageName = :packageName")
    suspend fun deleteAppRuleByPackage(packageName: String)

    @Query(
        """
        UPDATE app_rules 
        SET isPending = :isPending,
            lastAttemptDestination = :destIp,
            lastAttemptPort = :destPort,
            lastAttemptProtocol = :protocol,
            lastAttemptTime = :timestamp
        WHERE packageName = :packageName
        """
    )
    suspend fun markAppPendingAttempt(
        packageName: String,
        isPending: Boolean,
        destIp: String,
        destPort: Int,
        protocol: String,
        timestamp: Long = System.currentTimeMillis()
    )

    @Query(
        """
        UPDATE app_rules 
        SET allowedCount = allowedCount + 1, 
            totalBytes = totalBytes + :packetSize,
            lastAttemptDestination = :destIp, 
            lastAttemptPort = :destPort, 
            lastAttemptProtocol = :protocol,
            lastAttemptTime = :timestamp 
        WHERE packageName = :packageName
        """
    )
    suspend fun incrementAllowedCount(
        packageName: String,
        destIp: String,
        destPort: Int,
        protocol: String,
        packetSize: Int,
        timestamp: Long
    )

    @Query(
        """
        UPDATE app_rules 
        SET blockedCount = blockedCount + 1, 
            totalBytes = totalBytes + :packetSize,
            lastAttemptDestination = :destIp, 
            lastAttemptPort = :destPort, 
            lastAttemptProtocol = :protocol,
            lastAttemptTime = :timestamp 
        WHERE packageName = :packageName
        """
    )
    suspend fun incrementBlockedCount(
        packageName: String,
        destIp: String,
        destPort: Int,
        protocol: String,
        packetSize: Int,
        timestamp: Long
    )

    // ==================== 2. الفلاتر العامة (Global Filters) ====================

    @Query("SELECT * FROM global_filters ORDER BY filterPhase DESC, createdAt DESC")
    fun observeAllGlobalFilters(): Flow<List<GlobalFilterEntity>>

    @Query("SELECT * FROM global_filters WHERE filterPhase = :phase ORDER BY createdAt DESC")
    fun observeFiltersByPhase(phase: String): Flow<List<GlobalFilterEntity>>

    @Query("SELECT * FROM global_filters WHERE enabled = 1 ORDER BY id ASC")
    suspend fun getEnabledGlobalFiltersOnce(): List<GlobalFilterEntity>

    @Query("SELECT * FROM global_filters ORDER BY id ASC")
    suspend fun getAllGlobalFiltersOnce(): List<GlobalFilterEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGlobalFilter(filter: GlobalFilterEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGlobalFilters(filters: List<GlobalFilterEntity>)

    @Update
    suspend fun updateGlobalFilter(filter: GlobalFilterEntity)

    @Query("UPDATE global_filters SET enabled = :enabled WHERE id = :id")
    suspend fun setGlobalFilterEnabled(id: Long, enabled: Boolean)

    @Query("UPDATE global_filters SET hitCount = hitCount + 1 WHERE id = :id")
    suspend fun incrementFilterHitCount(id: Long)

    @Query("DELETE FROM global_filters WHERE id = :id")
    suspend fun deleteGlobalFilterById(id: Long)

    @Query("DELETE FROM global_filters")
    suspend fun clearAllGlobalFilters()

    // ==================== 3. سجل الدخول (Access Logs) ====================

    @Query("SELECT * FROM access_logs ORDER BY timestamp DESC LIMIT 500")
    fun observeRecentAccessLogs(): Flow<List<AccessLogEntity>>

    @Query("SELECT * FROM access_logs WHERE packageName = :packageName ORDER BY timestamp DESC LIMIT 200")
    fun observeLogsForPackage(packageName: String): Flow<List<AccessLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccessLog(log: AccessLogEntity)

    @Query("DELETE FROM access_logs")
    suspend fun clearAllAccessLogs()

    @Query("DELETE FROM access_logs WHERE id NOT IN (SELECT id FROM access_logs ORDER BY timestamp DESC LIMIT 1200)")
    suspend fun pruneOldAccessLogs()
}
