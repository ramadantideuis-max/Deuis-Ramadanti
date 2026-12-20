package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AttendanceDateUtils
import com.example.data.LeaveRequest
import com.example.data.LeaveStatus
import com.example.data.LeaveType
import com.example.data.UiState
import com.example.ui.components.EmptyStateBlock
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LeaveStatusPill
import com.example.ui.components.LoadingCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMono

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeaveScreen(
    leaveState: UiState<List<LeaveRequest>>,
    isMutating: Boolean,
    onSubmitLeave: (LeaveType, String, String, String, () -> Unit) -> Unit,
    onUpdateLeave: (String, LeaveType, String, String, String, () -> Unit) -> Unit,
    onCancelLeave: (String, () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showFormSheet by remember { mutableStateOf(false) }
    var editingRequest by remember { mutableStateOf<LeaveRequest?>(null) }
    var deleteCandidate by remember { mutableStateOf<LeaveRequest?>(null) }

    val requests = (leaveState as? UiState.Success)?.data.orEmpty()
    val pendingCount = requests.count { it.statusEnum == LeaveStatus.MENUNGGU }
    val approvedCount = requests.count { it.statusEnum == LeaveStatus.DISETUJUI }
    val totalDays = requests.filter { it.statusEnum != LeaveStatus.DITOLAK }.sumOf { it.daysCount }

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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    text = stringResource(R.string.leave_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            // Summary Pills Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LeaveStatCard(
                        label = "Menunggu",
                        value = "$pendingCount",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    LeaveStatCard(
                        label = "Disetujui",
                        value = "$approvedCount",
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    LeaveStatCard(
                        label = "Total Hari",
                        value = "$totalDays",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            when (leaveState) {
                is UiState.Loading -> item { LoadingCard("Memuat pengajuan izin…") }
                is UiState.Error -> item { ErrorBanner(message = leaveState.message) }
                is UiState.Success -> {
                    if (requests.isEmpty()) {
                        item {
                            EmptyStateBlock(
                                title = stringResource(R.string.leave_empty_title),
                                description = stringResource(R.string.leave_empty_desc),
                            )
                        }
                    } else {
                        items(requests, key = { it.id.ifBlank { "${it.startDate}_${it.type}" } }) { req ->
                            LeaveRequestCard(
                                request = req,
                                onEdit = {
                                    editingRequest = req
                                    showFormSheet = true
                                },
                                onDelete = { deleteCandidate = req },
                            )
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = {
                editingRequest = null
                showFormSheet = true
            },
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text(stringResource(R.string.leave_add)) },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_leave_fab"),
        )
    }

    if (showFormSheet) {
        LeaveFormBottomSheet(
            editing = editingRequest,
            isMutating = isMutating,
            onDismiss = {
                showFormSheet = false
                editingRequest = null
            },
            onSave = { type, start, end, reason ->
                val current = editingRequest
                if (current == null) {
                    onSubmitLeave(type, start, end, reason) {
                        showFormSheet = false
                    }
                } else {
                    onUpdateLeave(current.id, type, start, end, reason) {
                        showFormSheet = false
                        editingRequest = null
                    }
                }
            },
        )
    }

    if (deleteCandidate != null) {
        val candidate = deleteCandidate!!
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text(stringResource(R.string.leave_delete_confirm_title)) },
            text = { Text(stringResource(R.string.leave_delete_confirm_desc)) },
            confirmButton = {
                Button(
                    onClick = {
                        onCancelLeave(candidate.id) { deleteCandidate = null }
                    },
                    enabled = !isMutating,
                    modifier = Modifier.testTag("confirm_cancel_leave_button"),
                ) {
                    Text(stringResource(R.string.leave_cancel_request))
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun LeaveStatCard(
    label: String,
    value: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMono),
                fontWeight = FontWeight.Bold,
                color = contentColor,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.85f),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun LeaveRequestCard(
    request: LeaveRequest,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatusPill(
                        label = request.typeEnum.label,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = "${request.daysCount} hari",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                LeaveStatusPill(status = request.statusEnum)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                val dateLabel = if (request.startDate == request.endDate) {
                    AttendanceDateUtils.formatShortDisplayDate(request.startDate)
                } else {
                    "${AttendanceDateUtils.formatShortDisplayDate(request.startDate)} – ${
                        AttendanceDateUtils.formatShortDisplayDate(request.endDate)
                    }"
                }
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = request.reason,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            if (request.canModify) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("edit_leave_${request.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit pengajuan",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("cancel_leave_${request.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Batalkan pengajuan",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LeaveFormBottomSheet(
    editing: LeaveRequest?,
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onSave: (LeaveType, String, String, String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val today = remember { AttendanceDateUtils.todayDateKey() }

    var selectedType by remember(editing) { mutableStateOf(editing?.typeEnum ?: LeaveType.IZIN) }
    var startDate by remember(editing) { mutableStateOf(editing?.startDate ?: today) }
    var endDate by remember(editing) { mutableStateOf(editing?.endDate ?: today) }
    var reason by remember(editing) { mutableStateOf(editing?.reason ?: "") }
    var errorText by remember { mutableStateOf<String?>(null) }

    var pickingStartDate by remember { mutableStateOf(false) }
    var pickingEndDate by remember { mutableStateOf(false) }

    val daysCount = remember(startDate, endDate) {
        AttendanceDateUtils.calculateDaysInclusive(startDate, endDate)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = if (editing == null) {
                    stringResource(R.string.leave_form_title)
                } else {
                    stringResource(R.string.leave_form_edit_title)
                },
                style = MaterialTheme.typography.titleLarge,
            )

            Text(
                text = stringResource(R.string.leave_type_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LeaveType.entries.forEach { type ->
                    FilterChip(
                        selected = selectedType == type,
                        onClick = { selectedType = type },
                        label = { Text(type.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("leave_type_${type.name.lowercase()}"),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DatePickerField(
                    label = stringResource(R.string.leave_start_date),
                    value = AttendanceDateUtils.formatShortDisplayDate(startDate),
                    onClick = { pickingStartDate = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("leave_start_date_button"),
                )
                DatePickerField(
                    label = stringResource(R.string.leave_end_date),
                    value = AttendanceDateUtils.formatShortDisplayDate(endDate),
                    onClick = { pickingEndDate = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("leave_end_date_button"),
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(
                    text = "Total durasi pengajuan: $daysCount hari",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }

            OutlinedTextField(
                value = reason,
                onValueChange = {
                    if (it.length <= 300) {
                        reason = it
                        errorText = null
                    }
                },
                label = { Text(stringResource(R.string.leave_reason_label)) },
                placeholder = { Text(stringResource(R.string.leave_reason_placeholder)) },
                minLines = 3,
                maxLines = 5,
                isError = errorText != null,
                supportingText = {
                    Text(
                        text = errorText ?: "${reason.length}/300 karakter",
                    )
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("leave_reason_input"),
            )

            Button(
                onClick = {
                    val clean = reason.trim()
                    when {
                        clean.length < 3 -> errorText = "Alasan minimal 3 karakter."
                        endDate < startDate -> errorText = "Tanggal selesai tidak valid."
                        else -> onSave(selectedType, startDate, endDate, clean)
                    }
                },
                enabled = !isMutating,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("submit_leave_button"),
            ) {
                Text(
                    text = when {
                        isMutating -> "Menyimpan…"
                        editing == null -> stringResource(R.string.leave_submit)
                        else -> stringResource(R.string.leave_save_changes)
                    },
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }

    if (pickingStartDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = AttendanceDateUtils.parseDateKey(startDate)?.time
                ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { pickingStartDate = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { millis ->
                            val formatted = AttendanceDateUtils.formatDateKey(millis)
                            startDate = formatted
                            if (endDate < formatted) endDate = formatted
                        }
                        pickingStartDate = false
                    }
                ) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { pickingStartDate = false }) { Text("Batal") }
            },
        ) {
            DatePicker(state = state)
        }
    }

    if (pickingEndDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = AttendanceDateUtils.parseDateKey(endDate)?.time
                ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { pickingEndDate = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { millis ->
                            val formatted = AttendanceDateUtils.formatDateKey(millis)
                            if (formatted >= startDate) {
                                endDate = formatted
                                errorText = null
                            } else {
                                errorText = "Tanggal selesai harus setelah tanggal mulai."
                            }
                        }
                        pickingEndDate = false
                    }
                ) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { pickingEndDate = false }) { Text("Batal") }
            },
        ) {
            DatePicker(state = state)
        }
    }
}

@Composable
private fun DatePickerField(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.height(56.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.Start,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}
