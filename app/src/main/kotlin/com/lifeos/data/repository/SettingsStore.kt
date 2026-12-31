package com.lifeos.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.lifeos.domain.AsrMethod
import com.lifeos.domain.CalcMethod
import com.lifeos.domain.PrayerConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore("settings")

@Singleton
class SettingsStore @Inject constructor(@ApplicationContext private val context: Context) {
    private val latitude = doublePreferencesKey("latitude")
    private val longitude = doublePreferencesKey("longitude")
    private val method = stringPreferencesKey("method")
    private val asr = stringPreferencesKey("asr")
    private val light = booleanPreferencesKey("light")

    /** Null until the user enters a location; no city is assumed. */
    val prayer: Flow<PrayerConfig?> = context.store.data.map { p ->
        val lat = p[latitude] ?: return@map null
        val lon = p[longitude] ?: return@map null
        PrayerConfig(
            lat, lon,
            method = p[method]?.let(CalcMethod::valueOf) ?: CalcMethod.KARACHI,
            asr = p[asr]?.let(AsrMethod::valueOf) ?: AsrMethod.HANAFI
        )
    }
    val lightTheme: Flow<Boolean> = context.store.data.map { it[light] ?: false }

    suspend fun savePrayer(config: PrayerConfig) {
        context.store.edit {
            it[latitude] = config.latitude
            it[longitude] = config.longitude
            it[method] = config.method.name
            it[asr] = config.asr.name
        }
    }

    suspend fun setLightTheme(value: Boolean) {
        context.store.edit { it[light] = value }
    }
}
