package com.meditrack.app.presentation.screens.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.meditrack.app.domain.model.DoseStatus
import com.meditrack.app.domain.model.Medicine
import com.meditrack.app.presentation.components.CarePulseGlassCard
import com.meditrack.app.presentation.components.CompletedDoseRow
import com.meditrack.app.presentation.components.PendingDoseCard
import com.meditrack.app.presentation.components.RefillBuySheet
import com.meditrack.app.presentation.theme.CarePulseAmber
import com.meditrack.app.presentation.theme.CarePulseCoral
import com.meditrack.app.presentation.theme.CarePulseCyan
import com.meditrack.app.presentation.theme.CarePulseNavy
import com.meditrack.app.presentation.theme.CarePulseRose
import com.meditrack.app.presentation.theme.CarePulseTeal
import com.meditrack.app.presentation.theme.CarePulseTealRich
import com.meditrack.app.presentation.theme.DancingScriptFontFamily
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private data class DoseEntry(
    val medicine: Medicine,
    val slot: DoseSlot
)

@androidx.compose.material3.ExperimentalMaterial3Api
@Composable
fun HomeScreen(
    highlightMedicineId: Int? = null,
    onAddMedicine: () -> Unit,
    onEditMedicine: (Int) -> Unit,
    onScanPrescription: () -> Unit = {},
    onNavigateToLogin: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val buySheetState by viewModel.buySheetState.collectAsState()
    var medicineToDelete by remember { mutableStateOf<Medicine?>(null) }
    var showScanLoginPrompt by remember { mutableStateOf(false) }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    val bgBrush = if (isDark) {
        Brush.verticalGradient(
            listOf(Color(0xFF071929), Color(0xFF0A2338), Color(0xFF102A3C))
        )
    } else {
        Brush.verticalGradient(
            listOf(Color(0xFFEAF4F4), Color(0xFFF8F9FA), Color(0xFFFDF7F4))
        )
    }

    val topGlow = if (isDark) CarePulseTeal else CarePulseCyan
    val titleColor = if (isDark) Color(0xFFEDF2F4) else CarePulseNavy
    val subColor = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)
    val brandTeal = if (isDark) CarePulseCyan else CarePulseTeal

    val allEntries = uiState.todaySchedule.flatMap { item ->
        item.slots.map { slot -> DoseEntry(item.medicine, slot) }
    }.sortedBy { it.slot.timeString }

    val pendingEntries = allEntries.filter { it.slot.status == DoseStatus.PENDING }
    val completedEntries = allEntries.filter { it.slot.status != DoseStatus.PENDING }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            if (uiState.todaySchedule.isNotEmpty()) {
                val fabBrush = Brush.linearGradient(
                    if (isDark) listOf(CarePulseTealRich, Color(0xFF14B8A6))
                    else listOf(CarePulseTeal, CarePulseTealRich)
                )
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .shadow(10.dp, CircleShape, spotColor = CarePulseTeal.copy(alpha = 0.35f))
                        .clip(CircleShape)
                        .background(fabBrush)
                        .clickable(onClick = onAddMedicine)
                        .semantics { contentDescription = "Add medicine" },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add medicine",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgBrush)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            topGlow.copy(alpha = if (isDark) 0.24f else 0.22f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.88f, size.height * 0.08f),
                        radius = size.minDimension * 0.55f
                    ),
                    radius = size.minDimension * 0.55f,
                    center = Offset(size.width * 0.88f, size.height * 0.08f)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                // Header
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = "CarePulse",
                                fontFamily = DancingScriptFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 30.sp,
                                color = brandTeal
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Health",
                                fontFamily = DancingScriptFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 22.sp,
                                color = titleColor,
                                modifier = Modifier.padding(bottom = 2.dp)
                            )
                        }

                        val scanBg = if (isDark) CarePulseCyan.copy(alpha = 0.14f) else CarePulseTeal.copy(alpha = 0.10f)
                        val scanBorder = if (isDark) CarePulseCyan.copy(alpha = 0.30f) else CarePulseTeal.copy(alpha = 0.25f)
                        Row(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 38.dp)
                                .clip(RoundedCornerShape(50))
                                .background(scanBg)
                                .border(1.dp, scanBorder, RoundedCornerShape(50))
                                .clickable {
                                    if (uiState.isLoggedIn) onScanPrescription()
                                    else showScanLoginPrompt = true
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                                .semantics { contentDescription = "Scan prescription with AI" },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (uiState.isLoggedIn) Icons.Filled.DocumentScanner else Icons.Filled.Lock,
                                contentDescription = null,
                                tint = brandTeal,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Scan Rx",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = brandTeal
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    val isToday = uiState.selectedDate == LocalDate.now()
                    val headingText = if (isToday) {
                        "Daily Schedule"
                    } else {
                        uiState.selectedDate.format(DateTimeFormatter.ofPattern("EEEE, MMM d"))
                    }

                    Text(
                        text = headingText,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = titleColor
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // 7-Day Week Strip
                    WeekCalendarStrip(
                        weekDates = uiState.weekDates,
                        selectedDate = uiState.selectedDate,
                        isDark = isDark,
                        onDateSelected = viewModel::onDateSelected
                    )

                    if (uiState.totalCount > 0) {
                        Spacer(modifier = Modifier.height(12.dp))
                        val pct = (uiState.takenCount * 100) / uiState.totalCount
                        val bannerBg = if (isDark) CarePulseCyan.copy(alpha = 0.14f) else CarePulseTeal.copy(alpha = 0.10f)
                        val bannerBorder = if (isDark) CarePulseCyan.copy(alpha = 0.28f) else CarePulseTeal.copy(alpha = 0.24f)
                        val labelPrefix = if (isToday) "Today's Adherence" else "Day's Adherence"

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(bannerBg)
                                .border(1.dp, bannerBorder, RoundedCornerShape(16.dp))
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = brandTeal,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "$labelPrefix: ${uiState.takenCount} of ${uiState.totalCount} doses ($pct%)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = brandTeal
                            )
                        }
                    }
                }

                when {
                    uiState.isLoading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = brandTeal)
                        }
                    }

                    uiState.todaySchedule.isEmpty() && uiState.buyRecommendations.isEmpty() -> {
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
                                        .size(108.dp)
                                        .background(brandTeal.copy(alpha = 0.12f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Medication,
                                        contentDescription = null,
                                        modifier = Modifier.size(56.dp),
                                        tint = brandTeal
                                    )
                                }
                                Spacer(modifier = Modifier.height(20.dp))
                                Text(
                                    text = "You're all caught up!",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = titleColor,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Add your first medicine to start smart tracking with CarePulse Health.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = subColor,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(28.dp))
                                Button(
                                    onClick = onAddMedicine,
                                    shape = RoundedCornerShape(18.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CarePulseTeal,
                                        contentColor = Color.White
                                    ),
                                    contentPadding = PaddingValues(horizontal = 28.dp, vertical = 14.dp),
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Add Medicine",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedButton(
                                    onClick = {
                                        if (uiState.isLoggedIn) onScanPrescription()
                                        else showScanLoginPrompt = true
                                    },
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Icon(
                                        imageVector = if (uiState.isLoggedIn) Icons.Filled.DocumentScanner else Icons.Filled.Lock,
                                        contentDescription = null,
                                        tint = brandTeal,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (uiState.isLoggedIn) "Scan Prescription (AI)" else "Sign In to Scan Rx",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = brandTeal
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 110.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (pendingEntries.isNotEmpty()) {
                                item(key = "header_up_next") {
                                    Text(
                                        text = if (uiState.isFutureDate) "SCHEDULED" else "UP NEXT",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp,
                                        color = subColor,
                                        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                                    )
                                }

                                items(
                                    items = pendingEntries,
                                    key = { "pending_${it.medicine.id}_${it.slot.timeString}" }
                                ) { entry ->
                                    PendingDoseCard(
                                        medicine = entry.medicine,
                                        slot = entry.slot,
                                        isHighlighted = highlightMedicineId == entry.medicine.id,
                                        isReadOnly = uiState.isFutureDate,
                                        onTaken = {
                                            viewModel.markDose(
                                                entry.slot.logId,
                                                entry.medicine.id,
                                                entry.slot.scheduledTimeMillis,
                                                DoseStatus.TAKEN
                                            )
                                        },
                                        onMissed = {
                                            viewModel.markDose(
                                                entry.slot.logId,
                                                entry.medicine.id,
                                                entry.slot.scheduledTimeMillis,
                                                DoseStatus.MISSED
                                            )
                                        },
                                        onEdit = { onEditMedicine(entry.medicine.id) },
                                        onDelete = { medicineToDelete = entry.medicine }
                                    )
                                }
                            }

                            if (completedEntries.isNotEmpty()) {
                                item(key = "header_completed") {
                                    Text(
                                        text = if (uiState.selectedDate == LocalDate.now()) "COMPLETED TODAY" else "COMPLETED",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp,
                                        color = subColor,
                                        modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)
                                    )
                                }

                                items(
                                    items = completedEntries,
                                    key = { "done_${it.medicine.id}_${it.slot.timeString}" }
                                ) { entry ->
                                    CompletedDoseRow(
                                        medicine = entry.medicine,
                                        slot = entry.slot,
                                        isHighlighted = highlightMedicineId == entry.medicine.id,
                                        onRevert = {
                                            val logId = entry.slot.logId ?: return@CompletedDoseRow
                                            viewModel.revertDose(
                                                logId = logId,
                                                previousStatus = entry.slot.status,
                                                medicineId = entry.medicine.id
                                            )
                                        }
                                    )
                                }
                            }

                            if (uiState.buyRecommendations.isNotEmpty()) {
                                item(key = "header_buy_recommendations") {
                                    Text(
                                        text = "RECOMMENDED TO BUY",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp,
                                        color = brandTeal,
                                        modifier = Modifier.padding(top = 12.dp, bottom = 2.dp)
                                    )
                                }

                                items(
                                    items = uiState.buyRecommendations,
                                    key = { "buy_rec_${it.id}" }
                                ) { med ->
                                    val statusReason = when {
                                        med.remainingStock == 0 -> "Out of stock — Reorder now"
                                        med.remainingStock <= med.refillThreshold -> "Low stock (${med.remainingStock} left) — Refill soon"
                                        else -> "Completed course/doses — Reorder via Quick Commerce"
                                    }
                                    val reasonColor = when {
                                        med.remainingStock == 0 -> CarePulseRose
                                        med.remainingStock <= med.refillThreshold -> CarePulseAmber
                                        else -> brandTeal
                                    }
                                    CarePulseGlassCard {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = med.name,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = titleColor
                                                )
                                                Text(
                                                    text = med.dosage,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = subColor
                                                )
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = statusReason,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = reasonColor
                                                )
                                            }

                                            Button(
                                                onClick = { viewModel.openBuyRecommendations(med) },
                                                shape = RoundedCornerShape(14.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = CarePulseTeal,
                                                    contentColor = Color.White
                                                ),
                                                modifier = Modifier
                                                    .defaultMinSize(minHeight = 48.dp)
                                                    .semantics { contentDescription = "Buy ${med.name}" }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.ShoppingCart,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Buy", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    buySheetState.medicine?.let { med ->
        RefillBuySheet(
            medicine = med,
            selectedPlatform = buySheetState.selectedPlatform,
            isLoading = buySheetState.isLoading,
            searchResult = buySheetState.searchResult,
            onSelectPlatform = viewModel::selectBuyPlatform,
            onDismiss = viewModel::dismissBuySheet
        )
    }

    if (showScanLoginPrompt) {
        AlertDialog(
            onDismissRequest = { showScanLoginPrompt = false },
            title = { Text("Sign In Required", fontWeight = FontWeight.Bold) },
            text = {
                Text("AI Prescription Scanner is unlocked after signing in so extracted medicines sync to your CarePulse Health account.")
            },
            shape = RoundedCornerShape(24.dp),
            confirmButton = {
                TextButton(onClick = {
                    showScanLoginPrompt = false
                    onNavigateToLogin()
                }) {
                    Text("Sign In", color = brandTeal, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showScanLoginPrompt = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    medicineToDelete?.let { medicine ->
        AlertDialog(
            onDismissRequest = { medicineToDelete = null },
            title = { Text("Delete Medicine", fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to delete ${medicine.name}? This will cancel all scheduled reminders.") },
            shape = RoundedCornerShape(24.dp),
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteMedicine(medicine)
                    medicineToDelete = null
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { medicineToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun WeekCalendarStrip(
    weekDates: List<LocalDate>,
    selectedDate: LocalDate,
    isDark: Boolean,
    onDateSelected: (LocalDate) -> Unit
) {
    val today = LocalDate.now()
    val stripBg = if (isDark) Color(0xFF132F4C) else Color.White
    val borderCol = if (isDark) CarePulseCyan.copy(alpha = 0.22f) else CarePulseTeal.copy(alpha = 0.14f)
    val selectedBg = if (isDark) CarePulseCyan else CarePulseTeal
    val selectedText = if (isDark) CarePulseNavy else Color.White
    val dayLabelColor = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)
    val dayNumColor = if (isDark) Color(0xFFEDF2F4) else CarePulseNavy

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(4.dp, RoundedCornerShape(22.dp), spotColor = CarePulseTeal.copy(alpha = 0.12f))
            .border(1.dp, borderCol, RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        color = stripBg
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            weekDates.forEach { date ->
                val isSelected = date == selectedDate
                val isToday = date == today
                val dayShort = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isSelected) selectedBg else Color.Transparent)
                        .clickable { onDateSelected(date) }
                        .padding(vertical = 8.dp)
                        .semantics { contentDescription = "Select $dayShort ${date.dayOfMonth}" },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = dayShort,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) selectedText.copy(alpha = 0.9f) else dayLabelColor
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = date.dayOfMonth.toString(),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) selectedText else dayNumColor
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isToday && isSelected -> CarePulseCoral
                                    isToday -> if (isDark) CarePulseCyan else CarePulseTeal
                                    else -> Color.Transparent
                                }
                            )
                    )
                }
            }
        }
    }
}

@androidx.compose.material3.ExperimentalMaterial3Api
@Preview(showBackground = true)
@Composable
private fun HomeScreenPreview() {
    HomeScreen(onAddMedicine = {}, onEditMedicine = {})
}
