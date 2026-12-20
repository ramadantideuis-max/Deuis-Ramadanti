package com.example.data

import android.content.Context
import android.location.Location
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class OfficeAreaConfig(
    val label: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Int,
) {
    fun distanceMetersTo(lat: Double, lng: Double): Float {
        val results = FloatArray(1)
        Location.distanceBetween(latitude, longitude, lat, lng, results)
        return results[0]
    }

    fun isInsideArea(lat: Double, lng: Double): Boolean =
        distanceMetersTo(lat, lng) <= radiusMeters.toFloat()

    companion object {
        val RADIUS_OPTIONS = listOf(100, 250, 500, 1000)

        fun formatDistance(meters: Float): String = if (meters < 1000f) {
            "${meters.toInt()} m"
        } else {
            String.format(Locale("id", "ID"), "%.1f km", meters / 1000f)
        }
    }
}

data class LocalAppSettings(
    val reminderEnabled: Boolean = false,
    val reminderMinutesBefore: Int = 15,
    val officeArea: OfficeAreaConfig? = null,
)

class DevicePreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<LocalAppSettings> = _settings.asStateFlow()

    private fun readSettings(): LocalAppSettings {
        val reminderEnabled = prefs.getBoolean(KEY_REMINDER_ENABLED, false)
        val minutesBefore = prefs.getInt(KEY_REMINDER_MINUTES, 15)
        val hasOffice = prefs.contains(KEY_OFFICE_LAT) && prefs.contains(KEY_OFFICE_LNG)
        val office = if (hasOffice) {
            OfficeAreaConfig(
                label = prefs.getString(KEY_OFFICE_LABEL, "Kantor Utama") ?: "Kantor Utama",
                latitude = java.lang.Double.longBitsToDouble(prefs.getLong(KEY_OFFICE_LAT, 0L)),
                longitude = java.lang.Double.longBitsToDouble(prefs.getLong(KEY_OFFICE_LNG, 0L)),
                radiusMeters = prefs.getInt(KEY_OFFICE_RADIUS, 250),
            )
        } else null
        return LocalAppSettings(
            reminderEnabled = reminderEnabled,
            reminderMinutesBefore = minutesBefore,
            officeArea = office,
        )
    }

    fun setReminder(enabled: Boolean, minutesBefore: Int) {
        prefs.edit()
            .putBoolean(KEY_REMINDER_ENABLED, enabled)
            .putInt(KEY_REMINDER_MINUTES, minutesBefore)
            .apply()
        _settings.value = readSettings()
    }

    fun saveOfficeArea(label: String, lat: Double, lng: Double, radiusMeters: Int) {
        prefs.edit()
            .putString(KEY_OFFICE_LABEL, label.trim().ifEmpty { "Kantor Utama" })
            .putLong(KEY_OFFICE_LAT, java.lang.Double.doubleToRawLongBits(lat))
            .putLong(KEY_OFFICE_LNG, java.lang.Double.doubleToRawLongBits(lng))
            .putInt(KEY_OFFICE_RADIUS, radiusMeters)
            .apply()
        _settings.value = readSettings()
    }

    fun updateOfficeRadius(radiusMeters: Int) {
        prefs.edit().putInt(KEY_OFFICE_RADIUS, radiusMeters).apply()
        _settings.value = readSettings()
    }

    fun clearOfficeArea() {
        prefs.edit()
            .remove(KEY_OFFICE_LABEL)
            .remove(KEY_OFFICE_LAT)
            .remove(KEY_OFFICE_LNG)
            .remove(KEY_OFFICE_RADIUS)
            .apply()
        _settings.value = readSettings()
    }

    companion object {
        private const val PREFS_NAME = "hadirku_device_prefs"
        private const val KEY_REMINDER_ENABLED = "reminder_enabled"
        private const val KEY_REMINDER_MINUTES = "reminder_minutes_before"
        private const val KEY_OFFICE_LABEL = "office_label"
        private const val KEY_OFFICE_LAT = "office_lat_bits"
        private const val KEY_OFFICE_LNG = "office_lng_bits"
        private const val KEY_OFFICE_RADIUS = "office_radius_m"
    }
}
