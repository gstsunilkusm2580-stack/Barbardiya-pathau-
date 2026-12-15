package com.example.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.geo.MunicipalityGeofence
import com.example.core.i18n.AppLanguage
import com.example.data.model.LatLngPoint
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private val Context.appPrefsDataStore by preferencesDataStore(name = "barbardiya_prefs")

data class LocationReading(
    val point: LatLngPoint,
    val accuracyMeters: Float,
    val isMockOrJump: Boolean
)

class PreferencesManager(private val context: Context) {
    private val langKey = stringPreferencesKey("app_language")
    private val highContrastKey = booleanPreferencesKey("high_contrast_mode")
    private val offlineRideCacheKey = stringPreferencesKey("offline_ride_cache")

    val languageFlow: Flow<AppLanguage> = context.appPrefsDataStore.data.map { prefs ->
        if (prefs[langKey] == AppLanguage.NE.code) AppLanguage.NE else AppLanguage.EN
    }

    val highContrastFlow: Flow<Boolean> = context.appPrefsDataStore.data.map { prefs ->
        prefs[highContrastKey] ?: false
    }

    val offlineRideCacheFlow: Flow<String> = context.appPrefsDataStore.data.map { prefs ->
        prefs[offlineRideCacheKey].orEmpty()
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.appPrefsDataStore.edit { prefs ->
            prefs[langKey] = language.code
        }
    }

    suspend fun setHighContrast(enabled: Boolean) {
        context.appPrefsDataStore.edit { prefs ->
            prefs[highContrastKey] = enabled
        }
    }

    suspend fun cacheOfflineRideSummary(summary: String) {
        context.appPrefsDataStore.edit { prefs ->
            prefs[offlineRideCacheKey] = summary
        }
    }
}

object NotificationFeedbackHelper {
    @Suppress("DEPRECATION")
    fun playNotificationAlert(
        context: Context,
        soundEnabled: Boolean,
        vibrateEnabled: Boolean
    ) {
        if (soundEnabled) {
            try {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                RingtoneManager.getRingtone(context, uri)?.play()
            } catch (_: Exception) {
            }
        }
        if (vibrateEnabled) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                    vm?.defaultVibrator?.vibrate(
                        VibrationEffect.createOneShot(220L, VibrationEffect.DEFAULT_AMPLITUDE)
                    )
                } else {
                    val vib = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        vib?.vibrate(VibrationEffect.createOneShot(220L, VibrationEffect.DEFAULT_AMPLITUDE))
                    } else {
                        vib?.vibrate(220L)
                    }
                }
            } catch (_: Exception) {
            }
        }
    }
}

class LocationProvider(private val context: Context) {
    private val client = LocationServices.getFusedLocationProviderClient(context)

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocationOrNull(): LatLngPoint? {
        if (!hasLocationPermission()) return null
        return try {
            val loc = client.lastLocation.await()
            if (loc != null) LatLngPoint(loc.latitude, loc.longitude) else null
        } catch (_: Exception) {
            null
        }
    }

    @SuppressLint("MissingPermission")
    fun observeLocationUpdates(intervalMs: Long = 5000L): Flow<LatLngPoint> =
        observeLocationReadings(intervalMs).map { it.point }

    @SuppressLint("MissingPermission")
    fun observeLocationReadings(intervalMs: Long = 5000L): Flow<LocationReading> = callbackFlow {
        if (!hasLocationPermission()) {
            trySend(LocationReading(MunicipalityGeofence.DEFAULT_CENTER, 15f, false))
            close()
            return@callbackFlow
        }
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMs)
            .setMinUpdateIntervalMillis(2500L)
            .build()
        var previousPoint: LatLngPoint? = null
        var previousTimeMs = System.currentTimeMillis()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                val next = LatLngPoint(loc.latitude, loc.longitude)
                val nowMs = System.currentTimeMillis()
                val elapsedSec = ((nowMs - previousTimeMs).coerceAtLeast(500L)) / 1000.0
                val isMock = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    loc.isMock
                } else {
                    @Suppress("DEPRECATION")
                    loc.isFromMockProvider
                }
                val plausibleJump = MunicipalityGeofence.isPlausibleGpsJump(previousPoint, next, elapsedSec)
                previousPoint = next
                previousTimeMs = nowMs
                trySend(
                    LocationReading(
                        point = next,
                        accuracyMeters = if (loc.hasAccuracy()) loc.accuracy else 25f,
                        isMockOrJump = isMock || !plausibleJump
                    )
                )
            }
        }
        client.requestLocationUpdates(request, callback, context.mainLooper)
        awaitClose { client.removeLocationUpdates(callback) }
    }

    fun observeNetworkConnected(): Flow<Boolean> = callbackFlow {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm == null) {
            trySend(true)
            close()
            return@callbackFlow
        }
        fun isCurrentlyConnected(): Boolean {
            val active = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(active) ?: return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }
        trySend(isCurrentlyConnected())

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(true)
            }

            override fun onLost(network: Network) {
                trySend(isCurrentlyConnected())
            }
        }
        val req = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        try {
            cm.registerNetworkCallback(req, callback)
        } catch (_: Exception) {
            trySend(true)
        }
        awaitClose {
            try {
                cm.unregisterNetworkCallback(callback)
            } catch (_: Exception) {
            }
        }
    }
}
