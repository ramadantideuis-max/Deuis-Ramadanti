package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class AttendanceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")

    private fun handleStreamError(error: Throwable, operation: OperationType, path: String, uid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operation, path)
        }
    }

    fun observeProfile(userId: String): Flow<EmployeeProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            EmployeeProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    handleStreamError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeAttendance(userId: String): Flow<List<AttendanceRecord>> = flow {
        val path = "users/$userId/attendance"
        emitAll(
            db.collection("users").document(userId).collection("attendance")
                .orderBy("dateKey", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AttendanceRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeLeaveRequests(userId: String): Flow<List<LeaveRequest>> = flow {
        val path = "users/$userId/leaveRequests"
        emitAll(
            db.collection("users").document(userId).collection("leaveRequests")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LeaveRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(
        email: String,
        displayName: String?,
        photoUrl: String?,
    ): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val safeName = displayName?.trim()?.take(80)?.takeIf { it.isNotEmpty() }
                    ?: email.substringBefore("@").take(80).ifEmpty { "Karyawan" }
                val safeEmail = email.trim().take(120).ifEmpty { "user@company.local" }
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("fullName", safeName)
                    put("email", safeEmail)
                    put("employeeId", "EMP-${uid.take(6).uppercase()}")
                    put("department", "Umum")
                    put("position", "Karyawan")
                    put("workStartTime", "08:00")
                    put("workEndTime", "17:00")
                    put("workModeDefault", WorkMode.WFO.name)
                    photoUrl?.trim()?.take(500)?.takeIf { it.isNotEmpty() }?.let {
                        put("photoUrl", it)
                    }
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        fullName: String,
        employeeId: String,
        department: String,
        position: String,
        workStartTime: String,
        workEndTime: String,
        workModeDefault: WorkMode,
    ): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val cleanName = fullName.trim()
            val cleanEmpId = employeeId.trim()
            val cleanDept = department.trim()
            val cleanPos = position.trim()
            require(cleanName.length in 1..80) { "Nama lengkap wajib diisi (1–80 karakter)." }
            require(cleanEmpId.length in 1..32) { "ID Karyawan wajib diisi (1–32 karakter)." }
            require(cleanDept.length in 1..60) { "Departemen wajib diisi (1–60 karakter)." }
            require(cleanPos.length in 1..60) { "Jabatan wajib diisi (1–60 karakter)." }
            require(AttendanceDateUtils.isValidClockTimeFormat(workStartTime)) {
                "Format jam mulai harus HH:mm (contoh 08:00)."
            }
            require(AttendanceDateUtils.isValidClockTimeFormat(workEndTime)) {
                "Format jam pulang harus HH:mm (contoh 17:00)."
            }

            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "fullName" to cleanName,
                    "employeeId" to cleanEmpId,
                    "department" to cleanDept,
                    "position" to cleanPos,
                    "workStartTime" to workStartTime,
                    "workEndTime" to workEndTime,
                    "workModeDefault" to workModeDefault.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun checkIn(
        dateKey: String,
        checkInTime: String,
        checkInEpochMs: Long,
        workMode: WorkMode,
        shiftStart: String,
        locationLabel: String?,
        note: String?,
    ): Result<AttendanceStatus> {
        var docPath = "users/unknown/attendance/$dateKey"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("attendance").document(dateKey)
            docPath = docRef.path

            val status = if (AttendanceDateUtils.isLateCheckIn(checkInTime, shiftStart)) {
                AttendanceStatus.TERLAMBAT
            } else {
                AttendanceStatus.TEPAT_WAKTU
            }

            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("dateKey", dateKey)
                put("checkInTime", checkInTime)
                put("checkInEpochMs", checkInEpochMs)
                put("workMode", workMode.name)
                put("status", status.name)
                locationLabel?.trim()?.take(160)?.takeIf { it.isNotEmpty() }?.let {
                    put("locationLabel", it)
                }
                note?.trim()?.take(300)?.takeIf { it.isNotEmpty() }?.let {
                    put("note", it)
                }
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(status)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun checkOut(
        record: AttendanceRecord,
        checkOutTime: String,
        checkOutEpochMs: Long,
        shiftEnd: String,
        checkOutLocationLabel: String?,
        note: String?,
    ): Result<AttendanceStatus> {
        var docPath = "users/unknown/attendance/${record.dateKey}"
        return try {
            val uid = requireUserId()
            val dateKey = record.dateKey.ifBlank { record.id }
            require(dateKey.isNotBlank()) { "Tanggal absensi tidak valid." }
            val docRef = db.collection("users").document(uid)
                .collection("attendance").document(dateKey)
            docPath = docRef.path

            val durationMinutes = AttendanceDateUtils.computeDurationMinutes(
                checkInEpochMs = record.checkInEpochMs,
                checkOutEpochMs = checkOutEpochMs,
            )
            val finalStatus = when {
                record.statusEnum == AttendanceStatus.TERLAMBAT -> AttendanceStatus.TERLAMBAT
                AttendanceDateUtils.isEarlyCheckOut(checkOutTime, shiftEnd) ->
                    AttendanceStatus.PULANG_CEPAT
                else -> AttendanceStatus.TEPAT_WAKTU
            }

            val updates = buildMap<String, Any> {
                put("checkOutTime", checkOutTime)
                put("checkOutEpochMs", checkOutEpochMs)
                put("durationMinutes", durationMinutes)
                put("status", finalStatus.name)
                checkOutLocationLabel?.trim()?.take(160)?.takeIf { it.isNotEmpty() }?.let {
                    put("checkOutLocationLabel", it)
                }
                note?.trim()?.take(300)?.takeIf { it.isNotEmpty() }?.let {
                    put("note", it)
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.update(updates).await()
            Result.success(finalStatus)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateAttendanceNote(dateKey: String, note: String): Result<Unit> {
        var docPath = "users/unknown/attendance/$dateKey"
        return try {
            val uid = requireUserId()
            val cleanNote = note.trim()
            require(cleanNote.length <= 300) { "Catatan maksimal 300 karakter." }
            val docRef = db.collection("users").document(uid)
                .collection("attendance").document(dateKey)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "note" to cleanNote,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitLeaveRequest(
        type: LeaveType,
        startDate: String,
        endDate: String,
        reason: String,
    ): Result<Unit> {
        var docPath = "users/unknown/leaveRequests"
        return try {
            val uid = requireUserId()
            val cleanReason = reason.trim()
            require(cleanReason.length in 3..300) { "Alasan wajib diisi (3–300 karakter)." }
            require(startDate.isNotBlank() && endDate.isNotBlank()) { "Tanggal wajib dipilih." }
            require(endDate >= startDate) { "Tanggal selesai tidak boleh sebelum tanggal mulai." }
            val daysCount = AttendanceDateUtils.calculateDaysInclusive(startDate, endDate)

            val docRef = db.collection("users").document(uid)
                .collection("leaveRequests").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "type" to type.name,
                "startDate" to startDate,
                "endDate" to endDate,
                "daysCount" to daysCount,
                "reason" to cleanReason,
                "status" to LeaveStatus.MENUNGGU.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateLeaveRequest(
        requestId: String,
        type: LeaveType,
        startDate: String,
        endDate: String,
        reason: String,
    ): Result<Unit> {
        var docPath = "users/unknown/leaveRequests/$requestId"
        return try {
            val uid = requireUserId()
            require(requestId.isNotBlank()) { "ID pengajuan tidak valid." }
            val cleanReason = reason.trim()
            require(cleanReason.length in 3..300) { "Alasan wajib diisi (3–300 karakter)." }
            require(endDate >= startDate) { "Tanggal selesai tidak boleh sebelum tanggal mulai." }
            val daysCount = AttendanceDateUtils.calculateDaysInclusive(startDate, endDate)

            val docRef = db.collection("users").document(uid)
                .collection("leaveRequests").document(requestId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "type" to type.name,
                    "startDate" to startDate,
                    "endDate" to endDate,
                    "daysCount" to daysCount,
                    "reason" to cleanReason,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun cancelLeaveRequest(requestId: String): Result<Unit> {
        var docPath = "users/unknown/leaveRequests/$requestId"
        return try {
            val uid = requireUserId()
            require(requestId.isNotBlank()) { "ID pengajuan tidak valid." }
            val docRef = db.collection("users").document(uid)
                .collection("leaveRequests").document(requestId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
