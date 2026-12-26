package com.example.data.util

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class AppPreferences(private val context: Context) {
    private val lastSeenVersionCodeKey = intPreferencesKey("last_seen_version_code")
    private val lastNotifiedEpochMsKey = longPreferencesKey("last_notified_epoch_ms")
    private val lastAutoBackupDateKey = stringPreferencesKey("last_auto_backup_date")

    val lastSeenVersionCode: Flow<Int> = context.appDataStore.data.map { prefs ->
        prefs[lastSeenVersionCodeKey] ?: 0
    }

    val lastAutoBackupDate: Flow<String> = context.appDataStore.data.map { prefs ->
        prefs[lastAutoBackupDateKey] ?: ""
    }

    suspend fun getLastSeenVersionCode(): Int =
        context.appDataStore.data.first()[lastSeenVersionCodeKey] ?: 0

    suspend fun setLastSeenVersionCode(versionCode: Int) {
        context.appDataStore.edit { prefs ->
            prefs[lastSeenVersionCodeKey] = versionCode
        }
    }

    suspend fun getLastNotifiedEpochMs(): Long =
        context.appDataStore.data.first()[lastNotifiedEpochMsKey] ?: 0L

    suspend fun setLastNotifiedEpochMs(epochMs: Long) {
        context.appDataStore.edit { prefs ->
            prefs[lastNotifiedEpochMsKey] = epochMs
        }
    }

    suspend fun getLastAutoBackupDate(): String =
        context.appDataStore.data.first()[lastAutoBackupDateKey] ?: ""

    suspend fun setLastAutoBackupDate(isoDate: String) {
        context.appDataStore.edit { prefs ->
            prefs[lastAutoBackupDateKey] = isoDate
        }
    }
}
