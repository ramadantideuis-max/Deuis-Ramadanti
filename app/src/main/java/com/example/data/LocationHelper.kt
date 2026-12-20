package com.example.data

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

data class CapturedLocation(
    val latitude: Double,
    val longitude: Double,
    val label: String,
)

object LocationHelper {
    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(context: Context): CapturedLocation? = withContext(Dispatchers.IO) {
        val manager = context.applicationContext.getSystemService(Context.LOCATION_SERVICE)
            as? LocationManager ?: return@withContext null

        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
        )

        var bestLocation: Location? = null
        for (provider in providers) {
            val loc = try {
                if (manager.isProviderEnabled(provider)) {
                    manager.getLastKnownLocation(provider)
                } else null
            } catch (_: SecurityException) {
                return@withContext null
            } catch (_: Exception) {
                null
            }
            if (loc != null && (bestLocation == null || loc.accuracy < bestLocation.accuracy)) {
                bestLocation = loc
            }
        }

        val location = bestLocation ?: return@withContext null
        val geocoded = reverseGeocode(context.applicationContext, location.latitude, location.longitude)
        val label = geocoded ?: String.format(Locale.US, "%.4f, %.4f", location.latitude, location.longitude)
        CapturedLocation(
            latitude = location.latitude,
            longitude = location.longitude,
            label = label,
        )
    }

    @Suppress("DEPRECATION")
    private fun reverseGeocode(context: Context, lat: Double, lng: Double): String? {
        if (!Geocoder.isPresent()) return null
        return try {
            val geocoder = Geocoder(context, Locale("id", "ID"))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                null
            } else {
                val results = geocoder.getFromLocation(lat, lng, 1)
                val addr = results?.firstOrNull()
                listOfNotNull(addr?.subLocality, addr?.locality ?: addr?.subAdminArea)
                    .distinct()
                    .joinToString(", ")
                    .takeIf { it.isNotBlank() }
                    ?.take(160)
            }
        } catch (_: Exception) {
            null
        }
    }
}
