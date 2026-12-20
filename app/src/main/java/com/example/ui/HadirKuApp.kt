package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.signOut
import com.example.data.AttendanceRepository
import com.example.data.DevicePreferences
import com.example.data.UiState
import com.example.notifications.ShiftReminderScheduler
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LeaveScreen
import com.example.ui.screens.ProfileScreen
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class HadirKuTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    HOME("home", R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    HISTORY("history", R.string.nav_history, Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_history"),
    LEAVE("leave", R.string.nav_leave, Icons.Rounded.EventBusy, Icons.Outlined.EventBusy, "nav_leave"),
    PROFILE("profile", R.string.nav_profile, Icons.Rounded.Person, Icons.Outlined.Person, "nav_profile"),
}

@Composable
fun HadirKuApp() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            AuthenticatedHadirKuShell(
                currentUserId = user.uid,
                userEmail = user.email.orEmpty(),
                displayName = user.displayName,
                photoUrl = user.photoUrl?.toString(),
            )
        }
    }
}

@Composable
private fun AuthenticatedHadirKuShell(
    currentUserId: String,
    userEmail: String,
    displayName: String?,
    photoUrl: String?,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: AttendanceViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                AttendanceViewModel(
                    repository = AttendanceRepository(db),
                    currentUserId = currentUserId,
                    userEmail = userEmail,
                    displayName = displayName,
                    photoUrl = photoUrl,
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val attendanceState by viewModel.attendanceState.collectAsStateWithLifecycle()
    val leaveState by viewModel.leaveState.collectAsStateWithLifecycle()
    val nowEpochMs by viewModel.nowEpochMs.collectAsStateWithLifecycle()
    val isMutating by viewModel.isMutating.collectAsStateWithLifecycle()
    val capturedLocation by viewModel.capturedLocation.collectAsStateWithLifecycle()

    val devicePrefs = remember(context) { DevicePreferences(context) }
    val localSettings by devicePrefs.settings.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(HadirKuTab.HOME) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Return to Home tab when pressing back on secondary tabs
    BackHandler(enabled = currentTab != HadirKuTab.HOME) {
        currentTab = HadirKuTab.HOME
    }

    val fallbackName = displayName?.takeIf { it.isNotBlank() }
        ?: userEmail.substringBefore("@").ifBlank { "Karyawan" }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                    ) {
                        HadirKuTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            val label = stringResource(tab.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label,
                                    )
                                },
                                label = { Text(label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                ),
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets(0, 0, 0, 0)),
                    ) {
                        HadirKuTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            val label = stringResource(tab.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label,
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }

                when (currentTab) {
                    HadirKuTab.HOME -> HomeScreen(
                        profileState = profileState,
                        attendanceState = attendanceState,
                        leaveState = leaveState,
                        nowEpochMs = nowEpochMs,
                        isMutating = isMutating,
                        capturedLocation = capturedLocation,
                        officeArea = localSettings.officeArea,
                        fallbackName = fallbackName,
                        fallbackPhotoUrl = photoUrl,
                        onLocationFetched = viewModel::setCapturedLocation,
                        onCheckIn = viewModel::performCheckIn,
                        onCheckOut = viewModel::performCheckOut,
                        onNavigateToHistory = { currentTab = HadirKuTab.HISTORY },
                        onNavigateToLeave = { currentTab = HadirKuTab.LEAVE },
                        modifier = Modifier.weight(1f),
                    )
                    HadirKuTab.HISTORY -> {
                        val profileData = (profileState as? UiState.Success)?.data
                        HistoryScreen(
                            attendanceState = attendanceState,
                            employeeName = profileData?.fullName?.takeIf { it.isNotBlank() } ?: fallbackName,
                            employeeId = profileData?.employeeId ?: "EMP-001",
                            isMutating = isMutating,
                            onUpdateNote = viewModel::updateAttendanceNote,
                            onShowMessage = viewModel::showMessage,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    HadirKuTab.LEAVE -> LeaveScreen(
                        leaveState = leaveState,
                        isMutating = isMutating,
                        onSubmitLeave = viewModel::submitLeaveRequest,
                        onUpdateLeave = viewModel::updateLeaveRequest,
                        onCancelLeave = viewModel::cancelLeaveRequest,
                        modifier = Modifier.weight(1f),
                    )
                    HadirKuTab.PROFILE -> ProfileScreen(
                        profileState = profileState,
                        localSettings = localSettings,
                        fallbackName = fallbackName,
                        fallbackEmail = userEmail,
                        fallbackPhotoUrl = photoUrl,
                        isMutating = isMutating,
                        onUpdateProfile = { name, empId, dept, pos, start, end, mode, onDone ->
                            viewModel.updateProfile(name, empId, dept, pos, start, end, mode) {
                                if (localSettings.reminderEnabled) {
                                    ShiftReminderScheduler.scheduleDailyReminders(
                                        context = context,
                                        shiftStart = start,
                                        shiftEnd = end,
                                        minutesBefore = localSettings.reminderMinutesBefore,
                                    )
                                }
                                onDone()
                            }
                        },
                        onSetReminder = { enabled, minutesBefore, shiftStart, shiftEnd ->
                            devicePrefs.setReminder(enabled, minutesBefore)
                            if (enabled) {
                                ShiftReminderScheduler.scheduleDailyReminders(
                                    context = context,
                                    shiftStart = shiftStart,
                                    shiftEnd = shiftEnd,
                                    minutesBefore = minutesBefore,
                                )
                                viewModel.showMessage("Pengingat shift aktif ($minutesBefore menit sebelumnya).")
                            } else {
                                ShiftReminderScheduler.cancelReminders(context)
                                viewModel.showMessage("Pengingat shift dinonaktifkan.")
                            }
                        },
                        onSaveOfficeArea = { label, lat, lng, radius ->
                            devicePrefs.saveOfficeArea(label, lat, lng, radius)
                            viewModel.showMessage("Area kantor tersimpan ($label • batas $radius m).")
                        },
                        onUpdateOfficeRadius = { radius ->
                            devicePrefs.updateOfficeRadius(radius)
                            viewModel.showMessage("Batas radius diperbarui ke $radius m.")
                        },
                        onClearOfficeArea = {
                            devicePrefs.clearOfficeArea()
                            viewModel.showMessage("Area kantor dihapus.")
                        },
                        onShowMessage = viewModel::showMessage,
                        onSignOut = {
                            signOut(
                                credentialManager = credentialManager,
                                scope = scope,
                            )
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
