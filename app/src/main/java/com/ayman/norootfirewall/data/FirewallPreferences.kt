package com.ayman.norootfirewall.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.firewallDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "firewall_preferences"
)

/**
 * مدير الإعدادات الخفيفة باستخدام Jetpack DataStore
 * يحفظ خيار "تشغيل تلقائي عند تشغيل الجوال" (Auto-start on boot)
 * وحالة تفعيل الجدار الناري والسياسة الافتراضية للتطبيقات الجديدة.
 */
class FirewallPreferences(private val context: Context) {

    companion object {
        private val KEY_AUTO_START_ON_BOOT = booleanPreferencesKey("auto_start_on_boot")
        private val KEY_VPN_SHOULD_RUN = booleanPreferencesKey("vpn_should_run")
        private val KEY_DEFAULT_NEW_APP_MODE = stringPreferencesKey("default_new_app_mode") // "ASK_PENDING", "ALLOW", "BLOCK"
        private val KEY_DNS_SERVER = stringPreferencesKey("dns_server")
    }

    val autoStartOnBootFlow: Flow<Boolean> = context.firewallDataStore.data.map { prefs ->
        prefs[KEY_AUTO_START_ON_BOOT] ?: false
    }

    val vpnShouldRunFlow: Flow<Boolean> = context.firewallDataStore.data.map { prefs ->
        prefs[KEY_VPN_SHOULD_RUN] ?: false
    }

    val defaultNewAppModeFlow: Flow<String> = context.firewallDataStore.data.map { prefs ->
        prefs[KEY_DEFAULT_NEW_APP_MODE] ?: "ASK_PENDING"
    }

    val dnsServerFlow: Flow<String> = context.firewallDataStore.data.map { prefs ->
        prefs[KEY_DNS_SERVER] ?: "1.1.1.1"
    }

    suspend fun setAutoStartOnBoot(enabled: Boolean) {
        context.firewallDataStore.edit { prefs ->
            prefs[KEY_AUTO_START_ON_BOOT] = enabled
        }
    }

    suspend fun isAutoStartOnBoot(): Boolean {
        return autoStartOnBootFlow.first()
    }

    suspend fun setVpnShouldRun(running: Boolean) {
        context.firewallDataStore.edit { prefs ->
            prefs[KEY_VPN_SHOULD_RUN] = running
        }
    }

    suspend fun isVpnShouldRun(): Boolean {
        return vpnShouldRunFlow.first()
    }

    suspend fun setDefaultNewAppMode(mode: String) {
        context.firewallDataStore.edit { prefs ->
            prefs[KEY_DEFAULT_NEW_APP_MODE] = mode
        }
    }
}
