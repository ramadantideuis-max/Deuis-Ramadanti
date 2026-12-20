package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AttendanceDateUtils
import com.example.data.AttendanceRecord
import com.example.data.AttendanceRepository
import com.example.data.AttendanceStatus
import com.example.data.CapturedLocation
import com.example.data.EmployeeProfile
import com.example.data.LeaveRequest
import com.example.data.LeaveType
import com.example.data.UiState
import com.example.data.WorkMode
import com.example.data.toFriendlyIndonesianMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AttendanceViewModel(
    private val repository: AttendanceRepository,
    private val currentUserId: String,
    private val userEmail: String,
    private val displayName: String?,
    private val photoUrl: String?,
) : ViewModel() {

    private val _nowEpochMs = MutableStateFlow(System.currentTimeMillis())
    val nowEpochMs: StateFlow<Long> = _nowEpochMs.asStateFlow()

    private val _isMutating = MutableStateFlow(false)
    val isMutating: StateFlow<Boolean> = _isMutating.asStateFlow()

    private val _capturedLocation = MutableStateFlow<CapturedLocation?>(null)
    val capturedLocation: StateFlow<CapturedLocation?> = _capturedLocation.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    val profileState: StateFlow<UiState<EmployeeProfile?>> =
        repository.observeProfile(currentUserId)
            .map<EmployeeProfile?, UiState<EmployeeProfile?>> { UiState.Success(it) }
            .catch { error ->
                val root = unwrapFirestoreOrRethrow(error)
                Log.w(TAG, "Error observing profile", root)
                emit(UiState.Error(root.toFriendlyIndonesianMessage()))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading,
            )

    val attendanceState: StateFlow<UiState<List<AttendanceRecord>>> =
        repository.observeAttendance(currentUserId)
            .map<List<AttendanceRecord>, UiState<List<AttendanceRecord>>> { UiState.Success(it) }
            .catch { error ->
                val root = unwrapFirestoreOrRethrow(error)
                Log.w(TAG, "Error observing attendance", root)
                emit(UiState.Error(root.toFriendlyIndonesianMessage()))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading,
            )

    val leaveState: StateFlow<UiState<List<LeaveRequest>>> =
        repository.observeLeaveRequests(currentUserId)
            .map<List<LeaveRequest>, UiState<List<LeaveRequest>>> { UiState.Success(it) }
            .catch { error ->
                val root = unwrapFirestoreOrRethrow(error)
                Log.w(TAG, "Error observing leave requests", root)
                emit(UiState.Error(root.toFriendlyIndonesianMessage()))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading,
            )

    init {
        viewModelScope.launch {
            while (true) {
                _nowEpochMs.value = System.currentTimeMillis()
                delay(1000L)
            }
        }
        viewModelScope.launch {
            val res = repository.ensureUserProfile(
                email = userEmail,
                displayName = displayName,
                photoUrl = photoUrl,
            )
            res.onFailure {
                _messages.send(it.toFriendlyIndonesianMessage())
            }
        }
    }

    private fun unwrapFirestoreOrRethrow(error: Throwable): Throwable {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        return firestoreError ?: error
    }

    fun setCapturedLocation(location: CapturedLocation?) {
        _capturedLocation.value = location
    }

    fun showMessage(message: String) {
        viewModelScope.launch {
            _messages.send(message)
        }
    }

    fun performCheckIn(
        workMode: WorkMode,
        shiftStart: String,
        note: String,
    ) {
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            val nowMs = System.currentTimeMillis()
            val dateKey = AttendanceDateUtils.todayDateKey(nowMs)
            val timeStr = AttendanceDateUtils.formatClockWithSeconds(nowMs)
            val result = repository.checkIn(
                dateKey = dateKey,
                checkInTime = timeStr,
                checkInEpochMs = nowMs,
                workMode = workMode,
                shiftStart = shiftStart,
                locationLabel = _capturedLocation.value?.label,
                note = note.takeIf { it.isNotBlank() },
            )
            _isMutating.value = false
            result.onSuccess { status ->
                val suffix = if (status == AttendanceStatus.TERLAMBAT) " (Terlambat)" else " (Tepat Waktu)"
                _messages.send("Check-In berhasil pukul $timeStr$suffix")
            }.onFailure {
                _messages.send(it.toFriendlyIndonesianMessage())
            }
        }
    }

    fun performCheckOut(
        record: AttendanceRecord,
        shiftEnd: String,
        note: String,
    ) {
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            val nowMs = System.currentTimeMillis()
            val timeStr = AttendanceDateUtils.formatClockWithSeconds(nowMs)
            val result = repository.checkOut(
                record = record,
                checkOutTime = timeStr,
                checkOutEpochMs = nowMs,
                shiftEnd = shiftEnd,
                checkOutLocationLabel = _capturedLocation.value?.label,
                note = note.takeIf { it.isNotBlank() },
            )
            _isMutating.value = false
            result.onSuccess {
                _messages.send("Check-Out berhasil pukul $timeStr. Terima kasih atas kerja keras Anda!")
            }.onFailure {
                _messages.send(it.toFriendlyIndonesianMessage())
            }
        }
    }

    fun updateAttendanceNote(dateKey: String, note: String, onDone: () -> Unit = {}) {
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.updateAttendanceNote(dateKey, note)
            _isMutating.value = false
            result.onSuccess {
                _messages.send("Catatan berhasil diperbarui.")
                onDone()
            }.onFailure {
                _messages.send(it.toFriendlyIndonesianMessage())
            }
        }
    }

    fun submitLeaveRequest(
        type: LeaveType,
        startDate: String,
        endDate: String,
        reason: String,
        onDone: () -> Unit = {},
    ) {
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.submitLeaveRequest(type, startDate, endDate, reason)
            _isMutating.value = false
            result.onSuccess {
                _messages.send("Pengajuan ${type.label} berhasil dikirim.")
                onDone()
            }.onFailure {
                _messages.send(it.toFriendlyIndonesianMessage())
            }
        }
    }

    fun updateLeaveRequest(
        requestId: String,
        type: LeaveType,
        startDate: String,
        endDate: String,
        reason: String,
        onDone: () -> Unit = {},
    ) {
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.updateLeaveRequest(requestId, type, startDate, endDate, reason)
            _isMutating.value = false
            result.onSuccess {
                _messages.send("Pengajuan berhasil diperbarui.")
                onDone()
            }.onFailure {
                _messages.send(it.toFriendlyIndonesianMessage())
            }
        }
    }

    fun cancelLeaveRequest(requestId: String, onDone: () -> Unit = {}) {
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.cancelLeaveRequest(requestId)
            _isMutating.value = false
            result.onSuccess {
                _messages.send("Pengajuan berhasil dibatalkan.")
                onDone()
            }.onFailure {
                _messages.send(it.toFriendlyIndonesianMessage())
            }
        }
    }

    fun updateProfile(
        fullName: String,
        employeeId: String,
        department: String,
        position: String,
        workStartTime: String,
        workEndTime: String,
        workModeDefault: WorkMode,
        onDone: () -> Unit = {},
    ) {
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.updateProfile(
                fullName = fullName,
                employeeId = employeeId,
                department = department,
                position = position,
                workStartTime = workStartTime,
                workEndTime = workEndTime,
                workModeDefault = workModeDefault,
            )
            _isMutating.value = false
            result.onSuccess {
                _messages.send("Profil karyawan berhasil disimpan.")
                onDone()
            }.onFailure {
                _messages.send(it.toFriendlyIndonesianMessage())
            }
        }
    }

    private companion object {
        const val TAG = "AttendanceVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
