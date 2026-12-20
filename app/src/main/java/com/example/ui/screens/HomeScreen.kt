package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.AttendanceDateUtils
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.CapturedLocation
import com.example.data.EmployeeProfile
import com.example.data.LeaveRequest
import com.example.data.LeaveStatus
import com.example.data.LocationHelper
import com.example.data.OfficeAreaConfig
import com.example.data.UiState
import com.example.data.WorkMode
import com.example.ui.components.AttendanceStatusPill
import com.example.ui.components.EmployeeAvatar
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LoadingCard
import com.example.ui.components.WorkModePill
import com.example.ui.theme.HeroGradientBottomDark
import com.example.ui.theme.HeroGradientBottomLight
import com.example.ui.theme.HeroGradientTopDark
import com.example.ui.theme.HeroGradientTopLight
import com.example.ui.theme.JetBrainsMono
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    profileState: UiState<EmployeeProfile?>,
    attendanceState: UiState<List<AttendanceRecord>>,
    leaveState: UiState<List<LeaveRequest>>,
    nowEpochMs: Long,
    isMutating: Boolean,
    capturedLocation: CapturedLocation?,
    officeArea: OfficeAreaConfig?,
    fallbackName: String,
    fallbackPhotoUrl: String?,
    onLocationFetched: (CapturedLocation?) -> Unit,
    onCheckIn: (WorkMode, String, String) -> Unit,
    onCheckOut: (AttendanceRecord, String, String) -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToLeave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isDark = isSystemInDarkTheme()

    val profile = (profileState as? UiState.Success)?.data
    val displayName = profile?.fullName?.takeIf { it.isNotBlank() } ?: fallbackName
    val photoUrl = profile?.photoUrl ?: fallbackPhotoUrl
    val shiftStart = profile?.workStartTime ?: "08:00"
    val shiftEnd = profile?.workEndTime ?: "17:00"
    val department = profile?.department ?: "Umum"
    val employeeId = profile?.employeeId ?: "EMP-001"

    var selectedMode by remember { mutableStateOf(WorkMode.WFO) }
    var noteInput by remember { mutableStateOf("") }
    var isLocating by remember { mutableStateOf(false) }

    LaunchedEffect(profile?.workModeDefault) {
        if (profile != null) {
            selectedMode = profile.defaultModeEnum
        }
    }

    val records = (attendanceState as? UiState.Success)?.data.orEmpty()
    val leaves = (leaveState as? UiState.Success)?.data.orEmpty()
    val todayKey = remember(nowEpochMs / 60_000L) { AttendanceDateUtils.todayDateKey(nowEpochMs) }
    val monthKey = remember(todayKey) { todayKey.take(7) }

    val todayRecord = remember(records, todayKey) {
        records.firstOrNull { it.dateKey == todayKey || it.id == todayKey }
    }
    val monthRecords = remember(records, monthKey) {
        records.filter { it.dateKey.startsWith(monthKey) }
    }
    val monthPresentCount = monthRecords.size
    val monthLateCount = monthRecords.count { it.statusEnum == AttendanceStatus.TERLAMBAT }
    val monthLeaveDays = remember(leaves, monthKey) {
        leaves.filter { it.statusEnum != LeaveStatus.DITOLAK && it.startDate.startsWith(monthKey) }
            .sumOf { it.daysCount }
    }

    fun fetchLocation() {
        isLocating = true
        scope.launch {
            val captured = LocationHelper.getCurrentLocation(context)
            onLocationFetched(captured)
            isLocating = false
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            fetchLocation()
        } else {
            onLocationFetched(null)
        }
    }

    val greetingText = when (AttendanceDateUtils.greetingResId(AttendanceDateUtils.currentHourOfDay(nowEpochMs))) {
        "pagi" -> stringResource(R.string.home_greeting_morning)
        "siang" -> stringResource(R.string.home_greeting_afternoon)
        "sore" -> stringResource(R.string.home_greeting_evening)
        else -> stringResource(R.string.home_greeting_night)
    }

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
            contentPadding = PaddingValues(bottom = 28.dp),
        ) {
            // Gradient Header + Overlapping Clock Card
            item {
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = if (isDark) {
                                        listOf(HeroGradientTopDark, HeroGradientBottomDark)
                                    } else {
                                        listOf(HeroGradientTopLight, HeroGradientBottomLight)
                                    }
                                )
                            )
                            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 58.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = greetingText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.85f),
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(
                                    color = Color.White.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(100.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = "$employeeId • $department",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            EmployeeAvatar(
                                name = displayName,
                                photoUrl = photoUrl,
                                size = 52.dp,
                                containerColor = Color.White.copy(alpha = 0.22f),
                                contentColor = Color.White,
                            )
                        }
                    }

                    // Overlapping Clock & Action Card
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .offset(y = (-40).dp),
                        shape = RoundedCornerShape(26.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 6.dp,
                        tonalElevation = 1.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            // Date & Shift Pill
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = AttendanceDateUtils.formatIndonesianFullDate(nowEpochMs),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(100.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Schedule,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(13.dp),
                                        )
                                        Text(
                                            text = "$shiftStart – $shiftEnd",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = JetBrainsMono,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // Live Digital Clock
                            Text(
                                text = AttendanceDateUtils.formatClockWithSeconds(nowEpochMs),
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontFamily = JetBrainsMono,
                                    fontSize = 40.sp,
                                    letterSpacing = 1.5.sp,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            val statusHeadline = when {
                                todayRecord == null -> "Siap memulai hari kerja Anda"
                                !todayRecord.hasCheckedOut ->
                                    "Bekerja sejak ${todayRecord.checkInTime.take(5)} • ${
                                        AttendanceDateUtils.formatLiveElapsed(todayRecord.checkInEpochMs, nowEpochMs)
                                    }"
                                else -> "Kehadiran hari ini telah tercatat lengkap"
                            }
                            Text(
                                text = statusHeadline,
                                style = MaterialTheme.typography.bodySmall,
                                color = when {
                                    todayRecord == null -> MaterialTheme.colorScheme.onSurfaceVariant
                                    !todayRecord.hasCheckedOut -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.tertiary
                                },
                                fontWeight = FontWeight.Medium,
                            )

                            if (todayRecord == null || !todayRecord.hasCheckedOut) {
                                Spacer(modifier = Modifier.height(18.dp))

                                // Work mode selector (visible before Check-In)
                                if (todayRecord == null) {
                                    Text(
                                        text = stringResource(R.string.home_work_mode),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.align(Alignment.Start),
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        WorkMode.entries.forEach { mode ->
                                            val isSelected = selectedMode == mode
                                            FilterChip(
                                                selected = isSelected,
                                                onClick = { selectedMode = mode },
                                                label = {
                                                    Text(
                                                        text = mode.label,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                    )
                                                },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("mode_chip_${mode.name.lowercase()}"),
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                }

                                // Optional Real GPS location tag row
                                Surface(
                                    onClick = {
                                        val hasFine = ContextCompat.checkSelfPermission(
                                            context, Manifest.permission.ACCESS_FINE_LOCATION
                                        ) == PackageManager.PERMISSION_GRANTED
                                        val hasCoarse = ContextCompat.checkSelfPermission(
                                            context, Manifest.permission.ACCESS_COARSE_LOCATION
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (hasFine || hasCoarse) {
                                            fetchLocation()
                                        } else {
                                            locationPermissionLauncher.launch(
                                                arrayOf(
                                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                                )
                                            )
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("attach_location_button"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (isLocating) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        } else {
                                            Icon(
                                                imageVector = if (capturedLocation != null) Icons.Rounded.LocationOn else Icons.Rounded.MyLocation,
                                                contentDescription = "Lokasi GPS",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = when {
                                                isLocating -> stringResource(R.string.home_location_updating)
                                                !capturedLocation?.label.isNullOrBlank() -> capturedLocation!!.label
                                                else -> stringResource(R.string.home_location_attach)
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = if (capturedLocation != null) "Perbarui" else "Opsional",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }

                                if (officeArea != null && capturedLocation != null) {
                                    val distance = officeArea.distanceMetersTo(
                                        capturedLocation.latitude,
                                        capturedLocation.longitude,
                                    )
                                    val inside = distance <= officeArea.radiusMeters.toFloat()
                                    val formatted = OfficeAreaConfig.formatDistance(distance)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Surface(
                                        color = if (inside) {
                                            MaterialTheme.colorScheme.tertiaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.secondaryContainer
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = if (inside) {
                                                "Dalam area ${officeArea.label} ($formatted • batas ${officeArea.radiusMeters} m)"
                                            } else {
                                                "Di luar area ${officeArea.label} ($formatted • batas ${officeArea.radiusMeters} m)"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (inside) {
                                                MaterialTheme.colorScheme.onTertiaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSecondaryContainer
                                            },
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                // Optional Note input
                                OutlinedTextField(
                                    value = noteInput,
                                    onValueChange = { if (it.length <= 300) noteInput = it },
                                    label = { Text(stringResource(R.string.home_note_label)) },
                                    placeholder = { Text(stringResource(R.string.home_note_placeholder)) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("attendance_note_input"),
                                )

                                Spacer(modifier = Modifier.height(18.dp))

                                // Pulsing Check-In / Check-Out Primary Button
                                val isClockedIn = todayRecord != null
                                val btnColor by animateColorAsState(
                                    targetValue = if (isClockedIn) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    label = "clockButtonColor",
                                )
                                val pulseTransition = rememberInfiniteTransition(label = "pulse")
                                val pulseScale by pulseTransition.animateFloat(
                                    initialValue = 1f,
                                    targetValue = 1.015f,
                                    animationSpec = infiniteRepeatable(
                                        animation = tween(1400),
                                        repeatMode = RepeatMode.Reverse,
                                    ),
                                    label = "pulseScale",
                                )

                                Button(
                                    onClick = {
                                        if (todayRecord == null) {
                                            onCheckIn(selectedMode, shiftStart, noteInput)
                                            noteInput = ""
                                        } else {
                                            onCheckOut(todayRecord, shiftEnd, noteInput)
                                            noteInput = ""
                                        }
                                    },
                                    enabled = !isMutating && attendanceState is UiState.Success,
                                    shape = RoundedCornerShape(18.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = btnColor,
                                        contentColor = if (isClockedIn) {
                                            MaterialTheme.colorScheme.onSecondary
                                        } else {
                                            MaterialTheme.colorScheme.onPrimary
                                        },
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(58.dp)
                                        .scale(if (!isMutating) pulseScale else 1f)
                                        .testTag(if (isClockedIn) "check_out_button" else "check_in_button"),
                                ) {
                                    if (isMutating) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(22.dp),
                                            strokeWidth = 2.5.dp,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text("Menyimpan…", style = MaterialTheme.typography.titleMedium)
                                    } else {
                                        Icon(
                                            imageVector = if (isClockedIn) {
                                                Icons.AutoMirrored.Rounded.Logout
                                            } else {
                                                Icons.AutoMirrored.Rounded.Login
                                            },
                                            contentDescription = null,
                                            modifier = Modifier.size(22.dp),
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = if (isClockedIn) {
                                                stringResource(R.string.home_check_out)
                                            } else {
                                                stringResource(R.string.home_check_in)
                                            },
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.height(18.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.size(22.dp),
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = stringResource(R.string.home_completed_today),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            // Today's Summary Row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                    .padding(vertical = 12.dp, horizontal = 8.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                            ) {
                                MiniTimeSlot(
                                    label = stringResource(R.string.home_time_in),
                                    value = todayRecord?.checkInTime?.take(5) ?: "--:--",
                                    accentColor = MaterialTheme.colorScheme.primary,
                                )
                                MiniTimeSlot(
                                    label = stringResource(R.string.home_time_out),
                                    value = todayRecord?.checkOutTime?.take(5) ?: "--:--",
                                    accentColor = MaterialTheme.colorScheme.secondary,
                                )
                                MiniTimeSlot(
                                    label = stringResource(R.string.home_duration),
                                    value = when {
                                        todayRecord?.durationMinutes != null ->
                                            AttendanceDateUtils.formatDuration(todayRecord.durationMinutes)
                                        todayRecord != null ->
                                            AttendanceDateUtils.formatDuration(
                                                AttendanceDateUtils.computeDurationMinutes(
                                                    todayRecord.checkInEpochMs,
                                                    nowEpochMs,
                                                )
                                            )
                                        else -> "--"
                                    },
                                    accentColor = MaterialTheme.colorScheme.tertiary,
                                )
                            }
                        }
                    }
                }
            }

            // Pull content slightly up to compensate for -40dp overlap visually
            item {
                if (attendanceState is UiState.Error) {
                    ErrorBanner(
                        message = attendanceState.message,
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .offset(y = (-24).dp),
                    )
                } else if (attendanceState is UiState.Loading) {
                    LoadingCard(
                        message = "Menyinkronkan data kehadiran…",
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .offset(y = (-24).dp),
                    )
                }
            }

            // Monthly Quick Stats
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .offset(y = (-18).dp),
                ) {
                    Text(
                        text = stringResource(R.string.home_monthly_summary),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        StatTile(
                            label = stringResource(R.string.home_stat_present),
                            value = "$monthPresentCount",
                            icon = Icons.Rounded.CheckCircle,
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            onClick = onNavigateToHistory,
                            modifier = Modifier.weight(1f),
                        )
                        StatTile(
                            label = stringResource(R.string.home_stat_late),
                            value = "$monthLateCount",
                            icon = Icons.Rounded.Timer,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            onClick = onNavigateToHistory,
                            modifier = Modifier.weight(1f),
                        )
                        StatTile(
                            label = stringResource(R.string.home_stat_leave),
                            value = "$monthLeaveDays hr",
                            icon = Icons.Rounded.EventBusy,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            onClick = onNavigateToLeave,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Recent Activity Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.home_recent_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    TextButton(
                        onClick = onNavigateToHistory,
                        modifier = Modifier.testTag("see_all_history_button"),
                    ) {
                        Text(stringResource(R.string.home_see_all))
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            val recentRecords = records.take(3)
            if (recentRecords.isEmpty() && attendanceState is UiState.Success) {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "Belum ada aktivitas absensi",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Tekan Check-In di atas untuk mulai mencatat kehadiran hari ini.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(recentRecords, key = { it.dateKey.ifBlank { it.id } }) { record ->
                    AttendanceCompactRow(
                        record = record,
                        onClick = onNavigateToHistory,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniTimeSlot(
    label: String,
    value: String,
    accentColor: Color,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
            fontWeight = FontWeight.Bold,
            color = accentColor,
        )
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = contentColor,
                maxLines = 1,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun AttendanceCompactRow(
    record: AttendanceRecord,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Date badge
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                modifier = Modifier.size(50.dp),
            ) {
                Column(
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = AttendanceDateUtils.formatDayNumber(record.dateKey),
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = AttendanceDateUtils.formatDayOfWeek(record.dateKey),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "${record.checkInTime.take(5)} – ${record.checkOutTime?.take(5) ?: "Aktif"}",
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    WorkModePill(mode = record.modeEnum)
                }
                Spacer(modifier = Modifier.height(4.dp))
                val metaText = buildList {
                    record.durationMinutes?.let { add(AttendanceDateUtils.formatDuration(it)) }
                    record.locationLabel?.takeIf { it.isNotBlank() }?.let { add(it) }
                    record.note?.takeIf { it.isNotBlank() }?.let { add(it) }
                }.joinToString(" • ").ifEmpty { AttendanceDateUtils.formatShortDisplayDate(record.dateKey) }
                Text(
                    text = metaText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            AttendanceStatusPill(status = record.statusEnum)
        }
    }
}
