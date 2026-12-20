package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class WorkMode(val label: String, val description: String) {
    WFO("WFO", "Di Kantor"),
    WFH("WFH", "Dari Rumah"),
    DINAS("DINAS", "Tugas Luar");

    companion object {
        fun fromRaw(raw: String?): WorkMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: WFO
    }
}

enum class AttendanceStatus(val label: String) {
    TEPAT_WAKTU("Tepat Waktu"),
    TERLAMBAT("Terlambat"),
    PULANG_CEPAT("Pulang Cepat");

    companion object {
        fun fromRaw(raw: String?): AttendanceStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: TEPAT_WAKTU
    }
}

enum class LeaveType(val label: String) {
    CUTI("Cuti"),
    IZIN("Izin"),
    SAKIT("Sakit");

    companion object {
        fun fromRaw(raw: String?): LeaveType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: IZIN
    }
}

enum class LeaveStatus(val label: String) {
    MENUNGGU("Menunggu"),
    DISETUJUI("Disetujui"),
    DITOLAK("Ditolak");

    companion object {
        fun fromRaw(raw: String?): LeaveStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MENUNGGU
    }
}

@Keep
@IgnoreExtraProperties
data class EmployeeProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val employeeId: String = "EMP-001",
    val department: String = "Umum",
    val position: String = "Karyawan",
    val workStartTime: String = "08:00",
    val workEndTime: String = "17:00",
    val workModeDefault: String = WorkMode.WFO.name,
    val photoUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val defaultModeEnum: WorkMode get() = WorkMode.fromRaw(workModeDefault)
}

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val checkInTime: String = "",
    val checkInEpochMs: Long = 0L,
    val checkOutTime: String? = null,
    val checkOutEpochMs: Long? = null,
    val durationMinutes: Long? = null,
    val workMode: String = WorkMode.WFO.name,
    val status: String = AttendanceStatus.TEPAT_WAKTU.name,
    val locationLabel: String? = null,
    val checkOutLocationLabel: String? = null,
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val modeEnum: WorkMode get() = WorkMode.fromRaw(workMode)
    val statusEnum: AttendanceStatus get() = AttendanceStatus.fromRaw(status)
    val hasCheckedOut: Boolean get() = !checkOutTime.isNullOrBlank()
}

@Keep
@IgnoreExtraProperties
data class LeaveRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = LeaveType.IZIN.name,
    val startDate: String = "",
    val endDate: String = "",
    val daysCount: Long = 1L,
    val reason: String = "",
    val status: String = LeaveStatus.MENUNGGU.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val typeEnum: LeaveType get() = LeaveType.fromRaw(type)
    val statusEnum: LeaveStatus get() = LeaveStatus.fromRaw(status)
    val canModify: Boolean get() = statusEnum == LeaveStatus.MENUNGGU
}
