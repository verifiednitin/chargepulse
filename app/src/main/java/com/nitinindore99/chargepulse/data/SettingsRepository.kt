package com.nitinindore99.chargepulse.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.nitinindore99.chargepulse.domain.AppThemeMode
import com.nitinindore99.chargepulse.domain.CalibrationSettings
import com.nitinindore99.chargepulse.domain.CurrentPolarityMode
import com.nitinindore99.chargepulse.domain.CurrentUnitMode
import com.nitinindore99.chargepulse.domain.StatusBarMode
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
        val CHARGE_LIMIT_ALARM_ENABLED = booleanPreferencesKey("charge_limit_alarm_enabled")
        val HIGH_TEMP_THRESHOLD_C = doublePreferencesKey("high_temp_threshold_c")
        val HIGH_TEMP_ALARM_ENABLED = booleanPreferencesKey("high_temp_alarm_enabled")
        val SLOW_CHARGER_THRESHOLD_W = doublePreferencesKey("slow_charger_threshold_w")
        val SLOW_CHARGER_WARNING_ENABLED = booleanPreferencesKey("slow_charger_warning_enabled")
        val ACTIVE_PROFILE_ID = longPreferencesKey("active_profile_id")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val STATUS_BAR_ENABLED = booleanPreferencesKey("status_bar_enabled")
        val STATUS_BAR_MODE = stringPreferencesKey("status_bar_mode")
    }

    val settingsFlow: Flow<CalibrationSettings> = context.chargePulseDataStore.data.map { prefs ->
        val mode = prefs[Keys.STATUS_BAR_MODE]?.let { name ->
            StatusBarMode.entries.firstOrNull { it.name == name }
        } ?: StatusBarMode.CHARGING_ONLY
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
            chargeLimitAlarmEnabled = prefs[Keys.CHARGE_LIMIT_ALARM_ENABLED] ?: true,
            highTempThresholdC = prefs[Keys.HIGH_TEMP_THRESHOLD_C] ?: 42.0,
            highTempAlarmEnabled = prefs[Keys.HIGH_TEMP_ALARM_ENABLED] ?: true,
            slowChargerThresholdWatts = prefs[Keys.SLOW_CHARGER_THRESHOLD_W] ?: 7.0,
            slowChargerWarningEnabled = prefs[Keys.SLOW_CHARGER_WARNING_ENABLED] ?: true,
            activeProfileId = prefs[Keys.ACTIVE_PROFILE_ID]?.takeIf { it > 0L },
            themeMode = prefs[Keys.THEME_MODE]?.let { name ->
                AppThemeMode.entries.firstOrNull { it.name == name }
            } ?: AppThemeMode.LIGHT,
            statusBarEnabled = mode != StatusBarMode.OFF,
            statusBarMode = mode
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

    suspend fun setDesignCapacityMah(mah: Double) {
        context.chargePulseDataStore.edit {
            it[Keys.DESIGN_CAPACITY_MAH] = mah.coerceIn(1500.0, 12000.0)
        }
    }

    suspend fun setChargeLimitPct(pct: Int) {
        context.chargePulseDataStore.edit { it[Keys.CHARGE_LIMIT_PCT] = pct.coerceIn(50, 100) }
    }

    suspend fun setChargeLimitAlarmEnabled(enabled: Boolean) {
        context.chargePulseDataStore.edit { it[Keys.CHARGE_LIMIT_ALARM_ENABLED] = enabled }
    }

    suspend fun setHighTempThresholdC(tempC: Double) {
        context.chargePulseDataStore.edit {
            it[Keys.HIGH_TEMP_THRESHOLD_C] = tempC.coerceIn(36.0, 50.0)
        }
    }

    suspend fun setHighTempAlarmEnabled(enabled: Boolean) {
        context.chargePulseDataStore.edit { it[Keys.HIGH_TEMP_ALARM_ENABLED] = enabled }
    }

    suspend fun setSlowChargerThresholdWatts(watts: Double) {
        context.chargePulseDataStore.edit {
            it[Keys.SLOW_CHARGER_THRESHOLD_W] = watts.coerceIn(2.0, 30.0)
        }
    }

    suspend fun setSlowChargerWarningEnabled(enabled: Boolean) {
        context.chargePulseDataStore.edit { it[Keys.SLOW_CHARGER_WARNING_ENABLED] = enabled }
    }

    suspend fun setActiveProfileId(profileId: Long?) {
        context.chargePulseDataStore.edit {
            if (profileId == null) it.remove(Keys.ACTIVE_PROFILE_ID)
            else it[Keys.ACTIVE_PROFILE_ID] = profileId
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.chargePulseDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setStatusBarEnabled(enabled: Boolean) {
        context.chargePulseDataStore.edit {
            it[Keys.STATUS_BAR_ENABLED] = enabled
            it[Keys.STATUS_BAR_MODE] = if (enabled) StatusBarMode.ALWAYS.name else StatusBarMode.OFF.name
        }
    }

    suspend fun setStatusBarMode(mode: StatusBarMode) {
        context.chargePulseDataStore.edit {
            it[Keys.STATUS_BAR_MODE] = mode.name
            it[Keys.STATUS_BAR_ENABLED] = mode != StatusBarMode.OFF
        }
    }
}
