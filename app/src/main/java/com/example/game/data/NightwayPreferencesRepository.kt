package com.example.game.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.game.model.PersistentRecords
import com.example.game.model.RadioStation
import com.example.game.model.SteeringMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.nightwayDataStore: DataStore<Preferences> by preferencesDataStore(name = "nightway_prefs")

class NightwayPreferencesRepository(private val context: Context) {

    private object Keys {
        val BEST_DISTANCE_KM = floatPreferencesKey("best_distance_km")
        val BEST_CASH_DOLLARS = intPreferencesKey("best_cash_dollars")
        val STEERING_MODE = stringPreferencesKey("steering_mode")
        val RADIO_STATION = stringPreferencesKey("radio_station")
        val IS_MUTED = booleanPreferencesKey("is_muted")
    }

    val recordsFlow: Flow<PersistentRecords> = context.nightwayDataStore.data.map { prefs ->
        val mode = prefs[Keys.STEERING_MODE]?.let {
            runCatching { SteeringMode.valueOf(it) }.getOrNull()
        } ?: SteeringMode.BUTTONS

        val station = prefs[Keys.RADIO_STATION]?.let {
            runCatching { RadioStation.valueOf(it) }.getOrNull()
        } ?: RadioStation.LOFI

        PersistentRecords(
            bestDistanceKm = prefs[Keys.BEST_DISTANCE_KM] ?: 0f,
            bestCashDollars = prefs[Keys.BEST_CASH_DOLLARS] ?: 0,
            steeringMode = mode,
            radioStation = station,
            isMuted = prefs[Keys.IS_MUTED] ?: false,
        )
    }

    suspend fun saveRunRecords(distanceKm: Float, cashDollars: Int) {
        context.nightwayDataStore.edit { prefs ->
            val currentBestDist = prefs[Keys.BEST_DISTANCE_KM] ?: 0f
            if (distanceKm > currentBestDist) {
                prefs[Keys.BEST_DISTANCE_KM] = distanceKm
            }
            val currentBestCash = prefs[Keys.BEST_CASH_DOLLARS] ?: 0
            if (cashDollars > currentBestCash) {
                prefs[Keys.BEST_CASH_DOLLARS] = cashDollars
            }
        }
    }

    suspend fun setSteeringMode(mode: SteeringMode) {
        context.nightwayDataStore.edit { prefs ->
            prefs[Keys.STEERING_MODE] = mode.name
        }
    }

    suspend fun setRadioStation(station: RadioStation) {
        context.nightwayDataStore.edit { prefs ->
            prefs[Keys.RADIO_STATION] = station.name
        }
    }

    suspend fun setMuted(muted: Boolean) {
        context.nightwayDataStore.edit { prefs ->
            prefs[Keys.IS_MUTED] = muted
        }
    }
}
