package com.meditrack.app.presentation.screens.report

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.meditrack.app.presentation.components.CarePulsePrimaryButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.meditrack.app.presentation.components.AdherenceChart
import com.meditrack.app.presentation.components.CarePulseBackground
import com.meditrack.app.presentation.components.CarePulseGlassCard
import com.meditrack.app.presentation.components.CarePulsePageHeader
import com.meditrack.app.presentation.components.isCarePulseDark
import com.meditrack.app.presentation.theme.CarePulseCyan
import com.meditrack.app.presentation.theme.CarePulseEmerald
import com.meditrack.app.presentation.theme.CarePulseNavy
import com.meditrack.app.presentation.theme.CarePulseTeal
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@Composable
fun ReportScreen(
    viewModel: ReportViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val monthFormatter = DateTimeFormatter.ofPattern("MMMM yyyy")
    val isDark = isCarePulseDark()
    val accentTeal = if (isDark) CarePulseCyan else CarePulseTeal
    val titleCol = if (isDark) Color(0xFFEDF2F4) else CarePulseNavy
    val subCol = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)

    val totalTaken = uiState.dailyBarData.sumOf { it.taken }
    val totalMissed = uiState.dailyBarData.sumOf { it.missed }
    val totalDoses = totalTaken + totalMissed
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.emailFeedback.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        CarePulseBackground {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                CarePulsePageHeader(
                    title = "Adherence Report",
                    rightActionLabel = "Share",
                    rightActionIcon = Icons.Default.Share,
                    onRightAction = { viewModel.exportReport() }
                )

                if (uiState.isLoading) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = accentTeal)
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Month selector card
                        val selectorBg = if (isDark) Color(0xFF132F4C) else Color.White.copy(alpha = 0.96f)
                        val borderCol = if (isDark) CarePulseCyan.copy(alpha = 0.22f) else CarePulseTeal.copy(alpha = 0.14f)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .shadow(3.dp, RoundedCornerShape(20.dp), spotColor = CarePulseTeal.copy(alpha = 0.12f))
                                .border(1.dp, borderCol, RoundedCornerShape(20.dp)),
                            shape = RoundedCornerShape(20.dp),
                            color = selectorBg
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { viewModel.previousMonth() },
                                    modifier = Modifier.semantics { contentDescription = "Previous month" }
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                        contentDescription = "Previous",
                                        tint = titleCol
                                    )
                                }
                                Text(
                                    text = uiState.selectedMonth.format(monthFormatter),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = titleCol
                                )
                                IconButton(
                                    onClick = { viewModel.nextMonth() },
                                    enabled = uiState.selectedMonth < YearMonth.now(),
                                    modifier = Modifier.semantics { contentDescription = "Next month" }
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = "Next",
                                        tint = if (uiState.selectedMonth < YearMonth.now()) titleCol else subCol.copy(alpha = 0.4f)
                                    )
                                }
                            }
                        }

                        CarePulsePrimaryButton(
                            text = "Email Weekly Report",
                            onClick = { viewModel.sendWeeklyReportEmail() },
                            leadingIcon = Icons.Default.Email,
                            isLoading = uiState.isSendingEmail
                        )

                        // Monthly Adherence Ring Card
                        CarePulseGlassCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier.size(86.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val trackColor = if (isDark) CarePulseCyan.copy(alpha = 0.18f) else Color(0xFFE2EEF0)
                                    val pctFraction = (uiState.weeklyAdherencePercent / 100f).coerceIn(0f, 1f)
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val stroke = 9.dp.toPx()
                                        drawArc(
                                            color = trackColor,
                                            startAngle = 0f,
                                            sweepAngle = 360f,
                                            useCenter = false,
                                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                                        )
                                        if (pctFraction > 0f) {
                                            drawArc(
                                                color = accentTeal,
                                                startAngle = -90f,
                                                sweepAngle = 360f * pctFraction,
                                                useCenter = false,
                                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${"%.1f".format(uiState.weeklyAdherencePercent)}%",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = titleCol
                                    )
                                }

                                Spacer(modifier = Modifier.width(18.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Monthly Adherence",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = titleCol
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "$totalTaken Taken • $totalMissed Missed • $totalDoses Total",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = subCol
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = when {
                                            totalDoses == 0 -> "No completed doses yet"
                                            uiState.weeklyAdherencePercent >= 80f -> "On track with CarePulse target"
                                            else -> "Room to improve consistency"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (uiState.weeklyAdherencePercent >= 80f && totalDoses > 0) CarePulseEmerald else accentTeal
                                    )
                                }
                            }
                        }

                        // Daily Breakdown Chart Card
                        CarePulseGlassCard {
                            Text(
                                text = "Daily Breakdown",
                                style = MaterialTheme.typography.titleMedium,
                                color = accentTeal,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(14.dp))

                            if (uiState.dailyBarData.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(180.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Box(
                                            modifier = Modifier
                                                .size(72.dp)
                                                .background(accentTeal.copy(alpha = 0.12f), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Default.BarChart,
                                                contentDescription = null,
                                                modifier = Modifier.size(36.dp),
                                                tint = accentTeal
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Text(
                                            text = "No data available",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = titleCol,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Logged doses will populate your chart.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = subCol
                                        )
                                    }
                                }
                            } else {
                                AdherenceChart(
                                    dailyData = uiState.dailyBarData,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        // Per-Medicine Progress Bars
                        if (uiState.perMedicineBreakdown.isNotEmpty()) {
                            CarePulseGlassCard {
                                Text(
                                    text = "Per Medicine",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = accentTeal,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(14.dp))

                                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                    uiState.perMedicineBreakdown.forEach { med ->
                                        val fraction = (med.adherencePercent / 100f).coerceIn(0f, 1f)
                                        val trackBg = if (isDark) CarePulseCyan.copy(alpha = 0.16f) else Color(0xFFE2E8F0)

                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = med.name,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = titleCol
                                                    )
                                                    Text(
                                                        text = "${med.taken} / ${med.total} taken",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = subCol
                                                    )
                                                }
                                                Text(
                                                    text = "${"%.0f".format(med.adherencePercent)}%",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = accentTeal
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(7.dp)
                                                    .clip(RoundedCornerShape(50))
                                                    .background(trackBg)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth(fraction)
                                                        .height(7.dp)
                                                        .clip(RoundedCornerShape(50))
                                                        .background(accentTeal)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(100.dp))
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ReportScreenPreview() {
    ReportScreen()
}
