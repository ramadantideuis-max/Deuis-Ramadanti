package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AttendanceDateUtils
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.CsvExportHelper
import com.example.data.UiState
import com.example.data.WorkMode
import com.example.ui.components.AttendanceStatusPill
import com.example.ui.components.EmptyStateBlock
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LoadingCard
import com.example.ui.components.WorkModePill
import com.example.ui.theme.JetBrainsMono

private enum class HistoryFilter(val label: String) {
    ALL("Semua"),
    ON_TIME("Tepat Waktu"),
    LATE("Terlambat"),
    WFO("WFO"),
    WFH("WFH"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    attendanceState: UiState<List<AttendanceRecord>>,
    employeeName: String,
    employeeId: String,
    isMutating: Boolean,
    onUpdateNote: (String, String, () -> Unit) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var selectedMonth by remember { mutableStateOf(AttendanceDateUtils.currentMonthKey()) }
    var selectedFilter by remember { mutableStateOf(HistoryFilter.ALL) }
    var selectedRecord by remember { mutableStateOf<AttendanceRecord?>(null) }

    val allRecords = (attendanceState as? UiState.Success)?.data.orEmpty()
    val monthRecords = remember(allRecords, selectedMonth) {
        allRecords.filter { it.dateKey.startsWith(selectedMonth) }
    }
    val filteredRecords = remember(monthRecords, selectedFilter) {
        when (selectedFilter) {
            HistoryFilter.ALL -> monthRecords
            HistoryFilter.ON_TIME -> monthRecords.filter { it.statusEnum == AttendanceStatus.TEPAT_WAKTU }
            HistoryFilter.LATE -> monthRecords.filter { it.statusEnum == AttendanceStatus.TERLAMBAT }
            HistoryFilter.WFO -> monthRecords.filter { it.modeEnum == WorkMode.WFO }
            HistoryFilter.WFH -> monthRecords.filter { it.modeEnum == WorkMode.WFH }
        }
    }

    val totalCount = monthRecords.size
    val onTimeCount = monthRecords.count { it.statusEnum == AttendanceStatus.TEPAT_WAKTU }
    val onTimeRate = if (totalCount == 0) 0f else onTimeCount.toFloat() / totalCount.toFloat()
    val totalMinutes = monthRecords.sumOf { it.durationMinutes ?: 0L }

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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.history_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    FilledTonalButton(
                        onClick = {
                            CsvExportHelper.exportAndShareAttendanceCsv(
                                context = context,
                                monthKey = selectedMonth,
                                employeeName = employeeName,
                                employeeId = employeeId,
                                records = monthRecords,
                            ).onFailure {
                                onShowMessage("Gagal mengekspor CSV: ${it.localizedMessage ?: "terjadi kesalahan"}")
                            }
                        },
                        enabled = monthRecords.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("export_csv_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FileDownload,
                            contentDescription = "Ekspor CSV",
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("CSV", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // Month Switcher
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        IconButton(
                            onClick = { selectedMonth = AttendanceDateUtils.shiftMonth(selectedMonth, -1) },
                            modifier = Modifier.testTag("history_prev_month"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = "Bulan sebelumnya",
                            )
                        }
                        Text(
                            text = AttendanceDateUtils.formatMonthLabel(selectedMonth),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        IconButton(
                            onClick = { selectedMonth = AttendanceDateUtils.shiftMonth(selectedMonth, 1) },
                            modifier = Modifier.testTag("history_next_month"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "Bulan berikutnya",
                            )
                        }
                    }
                }
            }

            // Monthly Summary Progress Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    text = stringResource(R.string.history_on_time_rate),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                )
                                Text(
                                    text = "${(onTimeRate * 100).toInt()}%",
                                    style = MaterialTheme.typography.headlineLarge.copy(fontFamily = JetBrainsMono),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = stringResource(R.string.history_total_hours),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                )
                                Text(
                                    text = AttendanceDateUtils.formatDuration(totalMinutes),
                                    style = MaterialTheme.typography.headlineLarge.copy(fontFamily = JetBrainsMono),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { onTimeRate },
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(100.dp)),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "$onTimeCount dari $totalCount hari hadir tepat waktu",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        )
                    }
                }
            }

            // Filter chips
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HistoryFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            label = { Text(filter.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier.testTag("history_filter_${filter.name.lowercase()}"),
                        )
                    }
                }
            }

            when (attendanceState) {
                is UiState.Loading -> item { LoadingCard("Memuat riwayat absensi…") }
                is UiState.Error -> item { ErrorBanner(message = attendanceState.message) }
                is UiState.Success -> {
                    if (filteredRecords.isEmpty()) {
                        item {
                            EmptyStateBlock(
                                title = stringResource(R.string.history_empty_title),
                                description = stringResource(R.string.history_empty_desc),
                            )
                        }
                    } else {
                        items(filteredRecords, key = { it.dateKey.ifBlank { it.id } }) { record ->
                            AttendanceCompactRow(
                                record = record,
                                onClick = { selectedRecord = record },
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }

    if (selectedRecord != null) {
        val record = selectedRecord!!
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var noteDraft by remember(record.dateKey, record.note) { mutableStateOf(record.note.orEmpty()) }

        ModalBottomSheet(
            onDismissRequest = { selectedRecord = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.history_detail_title),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = AttendanceDateUtils.formatShortDisplayDate(record.dateKey),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        WorkModePill(mode = record.modeEnum)
                        AttendanceStatusPill(status = record.statusEnum)
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                DetailInfoLine(
                    icon = Icons.Rounded.Schedule,
                    label = "Jam Masuk / Keluar",
                    value = "${record.checkInTime}  →  ${record.checkOutTime ?: "Belum Check-Out"}",
                )
                if (record.durationMinutes != null) {
                    DetailInfoLine(
                        icon = Icons.Rounded.Schedule,
                        label = "Total Durasi",
                        value = AttendanceDateUtils.formatDuration(record.durationMinutes),
                    )
                }
                if (!record.locationLabel.isNullOrBlank()) {
                    DetailInfoLine(
                        icon = Icons.Rounded.LocationOn,
                        label = "Lokasi Check-In",
                        value = record.locationLabel,
                    )
                }
                if (!record.checkOutLocationLabel.isNullOrBlank()) {
                    DetailInfoLine(
                        icon = Icons.Rounded.LocationOn,
                        label = "Lokasi Check-Out",
                        value = record.checkOutLocationLabel,
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { if (it.length <= 300) noteDraft = it },
                    label = { Text(stringResource(R.string.history_edit_note)) },
                    leadingIcon = { Icon(Icons.Rounded.Notes, contentDescription = null) },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("history_note_input"),
                )

                Button(
                    onClick = {
                        onUpdateNote(record.dateKey, noteDraft) {
                            selectedRecord = null
                        }
                    },
                    enabled = !isMutating,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("history_save_note_button"),
                ) {
                    Text(
                        text = if (isMutating) "Menyimpan…" else stringResource(R.string.history_save_note),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailInfoLine(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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
            tint = MaterialTheme.colorScheme.primary,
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
