package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.AttendanceDateUtils
import com.example.data.EmployeeProfile
import com.example.data.LocalAppSettings
import com.example.data.LocationHelper
import com.example.data.OfficeAreaConfig
import com.example.data.UiState
import com.example.data.WorkMode
import com.example.notifications.ShiftReminderScheduler
import com.example.ui.components.EmployeeAvatar
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LoadingCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMono
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    profileState: UiState<EmployeeProfile?>,
    localSettings: LocalAppSettings,
    fallbackName: String,
    fallbackEmail: String,
    fallbackPhotoUrl: String?,
    isMutating: Boolean,
    onUpdateProfile: (String, String, String, String, String, String, WorkMode, () -> Unit) -> Unit,
    onSetReminder: (Boolean, Int, String, String) -> Unit,
    onSaveOfficeArea: (String, Double, Double, Int) -> Unit,
    onUpdateOfficeRadius: (Int) -> Unit,
    onClearOfficeArea: () -> Unit,
    onShowMessage: (String) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showEditSheet by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var isSavingOffice by remember { mutableStateOf(false) }

    val profile = (profileState as? UiState.Success)?.data
    val displayName = profile?.fullName?.takeIf { it.isNotBlank() } ?: fallbackName
    val email = profile?.email?.takeIf { it.isNotBlank() } ?: fallbackEmail
    val employeeId = profile?.employeeId ?: "EMP-001"
    val department = profile?.department ?: "Umum"
    val position = profile?.position ?: "Karyawan"
    val shiftStart = profile?.workStartTime ?: "08:00"
    val shiftEnd = profile?.workEndTime ?: "17:00"
    val workModeDefault = profile?.defaultModeEnum ?: WorkMode.WFO
    val photoUrl = profile?.photoUrl ?: fallbackPhotoUrl

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text(
                    text = stringResource(R.string.profile_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            when (profileState) {
                is UiState.Loading -> item { LoadingCard("Memuat profil karyawan…") }
                is UiState.Error -> item { ErrorBanner(message = profileState.message) }
                is UiState.Success -> {}
            }

            // Employee ID Card
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    tonalElevation = 1.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        EmployeeAvatar(
                            name = displayName,
                            photoUrl = photoUrl,
                            size = 76.dp,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "$position • $department",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        StatusPill(
                            label = employeeId,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        OutlinedButton(
                            onClick = { showEditSheet = true },
                            shape = RoundedCornerShape(14.dp),
                            enabled = profile != null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("edit_profile_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.profile_edit))
                        }
                    }
                }
            }

            // Employee Info Section
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Informasi Karyawan",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        ProfileRowItem(Icons.Rounded.Email, "Email", email)
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 10.dp),
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                        ProfileRowItem(Icons.Rounded.Badge, "ID Karyawan", employeeId)
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 10.dp),
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                        ProfileRowItem(Icons.Rounded.Business, "Departemen", department)
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 10.dp),
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                        ProfileRowItem(Icons.Rounded.WorkOutline, "Jabatan", position)
                    }
                }
            }

            // Work Schedule Card
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.profile_work_schedule),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.weight(1f),
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = "Jam Masuk",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = shiftStart,
                                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.weight(1f),
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = "Jam Pulang",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = shiftEnd,
                                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        ProfileRowItem(
                            icon = Icons.Rounded.Schedule,
                            label = "Mode Kerja Bawaan",
                            value = "${workModeDefault.label} (${workModeDefault.description})",
                        )
                    }
                }
            }

            // Daily Shift Notification Reminder Card
            item {
                val notificationPermLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    if (granted) {
                        onSetReminder(true, localSettings.reminderMinutesBefore, shiftStart, shiftEnd)
                    } else {
                        onShowMessage("Izin notifikasi ditolak. Aktifkan di pengaturan perangkat.")
                    }
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Column {
                                    Text(
                                        text = "Pengingat Shift Harian",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "Notifikasi sebelum jam masuk & pulang",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Switch(
                                checked = localSettings.reminderEnabled,
                                onCheckedChange = { enabled ->
                                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context, Manifest.permission.POST_NOTIFICATIONS
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) {
                                            onSetReminder(true, localSettings.reminderMinutesBefore, shiftStart, shiftEnd)
                                        } else {
                                            notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    } else {
                                        onSetReminder(enabled, localSettings.reminderMinutesBefore, shiftStart, shiftEnd)
                                    }
                                },
                                modifier = Modifier.testTag("shift_reminder_switch"),
                            )
                        }
                        if (localSettings.reminderEnabled) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Ingatkan sebelumnya:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                listOf(5, 10, 15, 30).forEach { mins ->
                                    FilterChip(
                                        selected = localSettings.reminderMinutesBefore == mins,
                                        onClick = { onSetReminder(true, mins, shiftStart, shiftEnd) },
                                        label = { Text("$mins mnt") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                        ),
                                    )
                                }
                            }
                            TextButton(
                                onClick = {
                                    ShiftReminderScheduler.showNotification(
                                        context = context,
                                        notificationId = 4199,
                                        title = "Tes Pengingat HadirKu",
                                        body = "Notifikasi aktif! Anda akan diingatkan ${localSettings.reminderMinutesBefore} menit sebelum shift.",
                                    )
                                },
                                modifier = Modifier.align(Alignment.End),
                            ) {
                                Text("Tes Notifikasi")
                            }
                        }
                    }
                }
            }

            // Optional Office Geofence Area Card
            item {
                val officePermLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) { grants ->
                    val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                        grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
                    if (granted) {
                        isSavingOffice = true
                        scope.launch {
                            val loc = LocationHelper.getCurrentLocation(context)
                            if (loc != null) {
                                onSaveOfficeArea(
                                    loc.label.ifBlank { "Kantor Utama" },
                                    loc.latitude,
                                    loc.longitude,
                                    localSettings.officeArea?.radiusMeters ?: 250,
                                )
                            } else {
                                onShowMessage("Lokasi GPS belum tersedia. Aktifkan GPS lalu coba lagi.")
                            }
                            isSavingOffice = false
                        }
                    } else {
                        onShowMessage("Izin lokasi diperlukan untuk menyimpan titik kantor.")
                    }
                }

                val office = localSettings.officeArea
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Area Kantor (Radius WFO)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = if (office != null) {
                                        "${office.label} • batas ${office.radiusMeters} m"
                                    } else {
                                        "Opsional: simpan lokasi GPS kantor untuk cek jarak saat absen"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        if (office != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OfficeAreaConfig.RADIUS_OPTIONS.forEach { radius ->
                                    val label = if (radius >= 1000) "1 km" else "$radius m"
                                    FilterChip(
                                        selected = office.radiusMeters == radius,
                                        onClick = { onUpdateOfficeRadius(radius) },
                                        label = { Text(label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                        ),
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val hasFine = ContextCompat.checkSelfPermission(
                                        context, Manifest.permission.ACCESS_FINE_LOCATION
                                    ) == PackageManager.PERMISSION_GRANTED
                                    val hasCoarse = ContextCompat.checkSelfPermission(
                                        context, Manifest.permission.ACCESS_COARSE_LOCATION
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (hasFine || hasCoarse) {
                                        isSavingOffice = true
                                        scope.launch {
                                            val loc = LocationHelper.getCurrentLocation(context)
                                            if (loc != null) {
                                                onSaveOfficeArea(
                                                    loc.label.ifBlank { "Kantor Utama" },
                                                    loc.latitude,
                                                    loc.longitude,
                                                    office?.radiusMeters ?: 250,
                                                )
                                            } else {
                                                onShowMessage("Lokasi GPS belum tersedia. Aktifkan GPS lalu coba lagi.")
                                            }
                                            isSavingOffice = false
                                        }
                                    } else {
                                        officePermLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.ACCESS_COARSE_LOCATION,
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                            )
                                        )
                                    }
                                },
                                enabled = !isSavingOffice,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("save_office_location_button"),
                            ) {
                                Text(
                                    when {
                                        isSavingOffice -> "Mengambil GPS…"
                                        office != null -> "Perbarui Titik"
                                        else -> "Simpan Posisi Saat Ini"
                                    }
                                )
                            }
                            if (office != null) {
                                TextButton(
                                    onClick = onClearOfficeArea,
                                    modifier = Modifier.testTag("clear_office_location_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Hapus area kantor",
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Hapus")
                                }
                            }
                        }
                    }
                }
            }

            // Sign Out Card
            item {
                Button(
                    onClick = { showSignOutDialog = true },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("sign_out_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.profile_sign_out),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (showEditSheet && profile != null) {
        EditProfileBottomSheet(
            profile = profile,
            isMutating = isMutating,
            onDismiss = { showEditSheet = false },
            onSave = { name, empId, dept, pos, start, end, mode ->
                onUpdateProfile(name, empId, dept, pos, start, end, mode) {
                    showEditSheet = false
                }
            },
        )
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text(stringResource(R.string.profile_sign_out_confirm_title)) },
            text = { Text(stringResource(R.string.profile_sign_out_confirm_desc)) },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutDialog = false
                        onSignOut()
                    },
                    modifier = Modifier.testTag("confirm_sign_out_button"),
                ) {
                    Text(stringResource(R.string.profile_sign_out))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun ProfileRowItem(
    icon: ImageVector,
    label: String,
    value: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditProfileBottomSheet(
    profile: EmployeeProfile,
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, WorkMode) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var fullName by remember(profile) { mutableStateOf(profile.fullName) }
    var employeeId by remember(profile) { mutableStateOf(profile.employeeId) }
    var department by remember(profile) { mutableStateOf(profile.department) }
    var position by remember(profile) { mutableStateOf(profile.position) }
    var workStart by remember(profile) { mutableStateOf(profile.workStartTime) }
    var workEnd by remember(profile) { mutableStateOf(profile.workEndTime) }
    var workMode by remember(profile) { mutableStateOf(profile.defaultModeEnum) }
    var errorText by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.profile_edit),
                style = MaterialTheme.typography.titleLarge,
            )
            if (errorText != null) {
                ErrorBanner(message = errorText!!)
            }

            OutlinedTextField(
                value = fullName,
                onValueChange = { if (it.length <= 80) fullName = it },
                label = { Text("Nama Lengkap") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_name_input"),
            )
            OutlinedTextField(
                value = employeeId,
                onValueChange = { if (it.length <= 32) employeeId = it },
                label = { Text("ID Karyawan") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_emp_id_input"),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = department,
                    onValueChange = { if (it.length <= 60) department = it },
                    label = { Text("Departemen") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = position,
                    onValueChange = { if (it.length <= 60) position = it },
                    label = { Text("Jabatan") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = workStart,
                    onValueChange = { if (it.length <= 5) workStart = it },
                    label = { Text("Shift Masuk (HH:mm)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = workEnd,
                    onValueChange = { if (it.length <= 5) workEnd = it },
                    label = { Text("Shift Pulang (HH:mm)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                )
            }
            Text(
                text = "Mode Kerja Bawaan",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WorkMode.entries.forEach { mode ->
                    FilterChip(
                        selected = workMode == mode,
                        onClick = { workMode = mode },
                        label = { Text(mode.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = {
                    when {
                        fullName.trim().isEmpty() -> errorText = "Nama lengkap wajib diisi."
                        employeeId.trim().isEmpty() -> errorText = "ID Karyawan wajib diisi."
                        department.trim().isEmpty() -> errorText = "Departemen wajib diisi."
                        position.trim().isEmpty() -> errorText = "Jabatan wajib diisi."
                        !AttendanceDateUtils.isValidClockTimeFormat(workStart.trim()) ->
                            errorText = "Format jam masuk harus HH:mm (contoh 08:00)."
                        !AttendanceDateUtils.isValidClockTimeFormat(workEnd.trim()) ->
                            errorText = "Format jam pulang harus HH:mm (contoh 17:00)."
                        else -> {
                            errorText = null
                            onSave(
                                fullName.trim(),
                                employeeId.trim(),
                                department.trim(),
                                position.trim(),
                                workStart.trim(),
                                workEnd.trim(),
                                workMode,
                            )
                        }
                    }
                },
                enabled = !isMutating,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_profile_button"),
            ) {
                Text(
                    text = if (isMutating) "Menyimpan…" else stringResource(R.string.action_save),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}
