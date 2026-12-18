package com.meditrack.app.presentation.screens.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.pullrefresh.PullRefreshIndicator
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.meditrack.app.domain.model.DoseStatus
import com.meditrack.app.presentation.components.CarePulseBackground
import com.meditrack.app.presentation.components.CarePulsePageHeader
import com.meditrack.app.presentation.components.DoseLogItem
import com.meditrack.app.presentation.components.isCarePulseDark
import com.meditrack.app.presentation.theme.CarePulseCyan
import com.meditrack.app.presentation.theme.CarePulseNavy
import com.meditrack.app.presentation.theme.CarePulseTeal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterialApi::class)
@Composable
fun HistoryScreen(
    viewModel: HistoryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val dateFormat = SimpleDateFormat("EEEE, MMM dd", Locale.getDefault())
    val pullRefreshState = rememberPullRefreshState(
        refreshing = uiState.isLoading,
        onRefresh = { viewModel.refresh() }
    )
    val isDark = isCarePulseDark()
    val accentTeal = if (isDark) CarePulseCyan else CarePulseTeal
    val titleCol = if (isDark) Color(0xFFEDF2F4) else CarePulseNavy
    val subCol = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)

    val takenCount = uiState.doseLogs.count { it.status == DoseStatus.TAKEN }
    val missedCount = uiState.doseLogs.count { it.status == DoseStatus.MISSED }
    val denom = takenCount + missedCount
    val pct = if (denom > 0) (takenCount * 100) / denom else 0

    Scaffold(containerColor = Color.Transparent) { padding ->
        CarePulseBackground {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .pullRefresh(pullRefreshState)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    CarePulsePageHeader(title = "Dose History")

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Summary Banner
                        val bannerBg = if (isDark) CarePulseCyan.copy(alpha = 0.14f) else CarePulseTeal.copy(alpha = 0.10f)
                        val bannerBorder = if (isDark) CarePulseCyan.copy(alpha = 0.28f) else CarePulseTeal.copy(alpha = 0.24f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(bannerBg)
                                .border(1.dp, bannerBorder, RoundedCornerShape(16.dp))
                                .padding(horizontal = 14.dp, vertical = 11.dp)
                        ) {
                            Text(
                                text = "${uiState.dateRange.displayName}: $takenCount Taken • $missedCount Missed ($pct%)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = accentTeal
                            )
                        }

                        // Date range filter pills
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DateRange.entries.forEach { range ->
                                val selected = uiState.dateRange == range
                                val bg = if (selected) accentTeal else if (isDark) Color(0xFF132F4C) else Color.White
                                val fg = if (selected) {
                                    if (isDark) CarePulseNavy else Color.White
                                } else subCol
                                val border = if (selected) accentTeal else if (isDark) CarePulseCyan.copy(alpha = 0.22f) else CarePulseTeal.copy(alpha = 0.18f)

                                Box(
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 40.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(bg)
                                        .border(1.dp, border, RoundedCornerShape(50))
                                        .clickable { viewModel.onDateRangeChanged(range) }
                                        .padding(horizontal = 16.dp, vertical = 9.dp)
                                        .semantics { contentDescription = "${range.displayName} filter" },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = range.displayName,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = fg
                                    )
                                }
                            }
                        }

                        // Status filter pills
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                label = "All",
                                selected = uiState.statusFilter == null,
                                isDark = isDark,
                                onClick = { viewModel.onStatusFilterChanged(null) },
                                contentDesc = "Show all doses"
                            )
                            DoseStatus.entries.forEach { status ->
                                StatusPill(
                                    label = status.name.lowercase().replaceFirstChar { it.uppercase() },
                                    selected = uiState.statusFilter == status,
                                    isDark = isDark,
                                    onClick = { viewModel.onStatusFilterChanged(status) },
                                    contentDesc = "Filter ${status.name.lowercase()}"
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    when {
                        uiState.isLoading -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = accentTeal)
                            }
                        }

                        uiState.doseLogs.isEmpty() -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(bottom = 80.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(32.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(96.dp)
                                            .background(accentTeal.copy(alpha = 0.12f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.History,
                                            contentDescription = null,
                                            modifier = Modifier.size(48.dp),
                                            tint = accentTeal
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(20.dp))
                                    Text(
                                        text = "No history yet",
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = titleCol,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Tracked doses will appear here.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = subCol,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }

                        else -> {
                            val groupedLogs = uiState.doseLogs.groupBy { log ->
                                dateFormat.format(Date(log.scheduledTime)).uppercase(Locale.getDefault())
                            }

                            LazyColumn(
                                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 110.dp, top = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                groupedLogs.forEach { (dateString, logs) ->
                                    item(key = "header_$dateString") {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .background(accentTeal, CircleShape)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = dateString,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.8.sp,
                                                color = subCol
                                            )
                                        }
                                    }
                                    items(logs, key = { it.id }) { log ->
                                        Row(modifier = Modifier.fillMaxWidth()) {
                                            Box(
                                                modifier = Modifier
                                                    .padding(start = 4.dp, end = 12.dp)
                                                    .width(2.dp)
                                                    .height(72.dp)
                                                    .background(
                                                        if (isDark) Color(0xFF1E3A5F) else Color(0xFFCBD5E1)
                                                    )
                                            )
                                            DoseLogItem(
                                                doseLog = log,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                PullRefreshIndicator(
                    refreshing = uiState.isLoading,
                    state = pullRefreshState,
                    modifier = Modifier.align(Alignment.TopCenter),
                    contentColor = accentTeal
                )
            }
        }
    }
}

@Composable
private fun StatusPill(
    label: String,
    selected: Boolean,
    isDark: Boolean,
    onClick: () -> Unit,
    contentDesc: String
) {
    val bg = if (selected) {
        if (isDark) CarePulseCyan else CarePulseNavy
    } else {
        if (isDark) Color(0xFF132F4C) else Color(0xFFF1F5F9)
    }
    val fg = if (selected) {
        if (isDark) CarePulseNavy else Color.White
    } else {
        if (isDark) Color(0xFF94A3B8) else Color(0xFF475569)
    }

    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = 38.dp)
            .clip(RoundedCornerShape(50))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .semantics { contentDescription = contentDesc },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = fg
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HistoryScreenPreview() {
    HistoryScreen()
}
