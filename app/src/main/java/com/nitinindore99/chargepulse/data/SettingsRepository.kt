package com.nitinindore99.chargepulse.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.nitinindore99.chargepulse.domain.AppThemeMode
import com.nitinindore99.chargepulse.domain.CalibrationSettings
import com.nitinindore99.chargepulse.domain.CurrentPolarityMode
import com.nitinindore99.chargepulse.domain.CurrentUnitMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.chargePulseDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "chargepulse_settings"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val DUAL_CELL = booleanPreferencesKey("dual_cell_multiplier")
        val CALIBRATION_FACTOR = doublePreferencesKey("calibration_factor")
        val UNIT_MODE = stringPreferencesKey("unit_mode")
        val POLARITY_MODE = stringPreferencesKey("polarity_mode")
        val DESIGN_CAPACITY_MAH = doublePreferencesKey("design_capacity_mah")
        val CHARGE_LIMIT_PCT = intPreferencesKey("charge_limit_pct")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val STATUS_BAR_ENABLED = booleanPreferencesKey("status_bar_enabled")
    }

    val settingsFlow: Flow<CalibrationSettings> = context.chargePulseDataStore.data.map { prefs ->
        CalibrationSettings(
            dualCellMultiplier = prefs[Keys.DUAL_CELL] ?: false,
            calibrationFactor = prefs[Keys.CALIBRATION_FACTOR] ?: 1.0,
            unitMode = prefs[Keys.UNIT_MODE]?.let { name ->
                CurrentUnitMode.entries.firstOrNull { it.name == name }
            } ?: CurrentUnitMode.AUTO,
            polarityMode = prefs[Keys.POLARITY_MODE]?.let { name ->
                CurrentPolarityMode.entries.firstOrNull { it.name == name }
            } ?: CurrentPolarityMode.AUTO,
            designCapacityMah = prefs[Keys.DESIGN_CAPACITY_MAH] ?: 4500.0,
            chargeLimitPct = prefs[Keys.CHARGE_LIMIT_PCT] ?: 80,
            themeMode = prefs[Keys.THEME_MODE]?.let { name ->
                AppThemeMode.entries.firstOrNull { it.name == name }
            } ?: AppThemeMode.SYSTEM,
            statusBarEnabled = prefs[Keys.STATUS_BAR_ENABLED] ?: false
        )
    }

    suspend fun setDualCell(enabled: Boolean) {
        context.chargePulseDataStore.edit { it[Keys.DUAL_CELL] = enabled }
    }

    suspend fun setCalibrationFactor(factor: Double) {
        context.chargePulseDataStore.edit {
            it[Keys.CALIBRATION_FACTOR] = factor.coerceIn(0.25, 4.0)
        }
    }

    suspend fun setUnitMode(mode: CurrentUnitMode) {
        context.chargePulseDataStore.edit { it[Keys.UNIT_MODE] = mode.name }
    }

    suspend fun setPolarityMode(mode: CurrentPolarityMode) {
        context.chargePulseDataStore.edit { it[Keys.POLARITY_MODE] = mode.name }
    }

    suspend fun setChargeLimitPct(pct: Int) {
        context.chargePulseDataStore.edit { it[Keys.CHARGE_LIMIT_PCT] = pct.coerceIn(50, 100) }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.chargePulseDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setStatusBarEnabled(enabled: Boolean) {
        context.chargePulseDataStore.edit { it[Keys.STATUS_BAR_ENABLED] = enabled }
    }
}
