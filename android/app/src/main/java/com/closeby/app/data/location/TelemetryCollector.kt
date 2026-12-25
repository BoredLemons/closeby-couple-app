package com.closeby.app.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import androidx.core.content.ContextCompat
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

data class DeviceTelemetry(
    val latitude: Double?,
    val longitude: Double?,
    val batteryLevel: Int,
    val isCharging: Boolean
)

object TelemetryCollector {

    fun hasLocationPermission(context: Context): Boolean {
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

    fun readBattery(context: Context): Pair<Int, Boolean> {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val pct = if (level >= 0 && scale > 0) {
            ((level * 100f) / scale).toInt().coerceIn(0, 100)
        } else {
            85
        }
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return pct to isCharging
    }

    @SuppressLint("MissingPermission")
    suspend fun collect(context: Context): DeviceTelemetry {
        val (battery, charging) = readBattery(context)
        if (!hasLocationPermission(context)) {
            return DeviceTelemetry(
                latitude = null,
                longitude = null,
                batteryLevel = battery,
                isCharging = charging
            )
        }

        val fusedClient = LocationServices.getFusedLocationProviderClient(context)
        val cached = runCatching { fusedClient.lastLocation.await() }.getOrNull()
        val location = cached ?: run {
            val cts = CancellationTokenSource()
            try {
                withTimeoutOrNull(8_000L) {
                    val req = CurrentLocationRequest.Builder()
                        .setPriority(Priority.PRIORITY_BALANCED_POWER_ACCURACY)
                        .setMaxUpdateAgeMillis(5L * 60L * 1000L)
                        .setDurationMillis(8_000L)
                        .build()
                    fusedClient.getCurrentLocation(req, cts.token).await()
                }
            } catch (_: Exception) {
                null
            } finally {
                cts.cancel()
            }
        }

        return DeviceTelemetry(
            latitude = location?.latitude,
            longitude = location?.longitude,
            batteryLevel = battery,
            isCharging = charging
        )
    }
}
