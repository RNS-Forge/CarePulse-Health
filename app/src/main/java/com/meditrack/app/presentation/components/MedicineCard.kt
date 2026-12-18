package com.meditrack.app.presentation.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.meditrack.app.domain.model.DoseStatus
import com.meditrack.app.domain.model.Frequency
import com.meditrack.app.domain.model.Medicine
import com.meditrack.app.presentation.screens.home.DoseSlot
import com.meditrack.app.presentation.screens.home.TodayDoseItem
import com.meditrack.app.presentation.theme.CarePulseAmber
import com.meditrack.app.presentation.theme.CarePulseCoral
import com.meditrack.app.presentation.theme.CarePulseCyan
import com.meditrack.app.presentation.theme.CarePulseEmerald
import com.meditrack.app.presentation.theme.CarePulseNavy
import com.meditrack.app.presentation.theme.CarePulseRose
import com.meditrack.app.presentation.theme.CarePulseRoseLight
import com.meditrack.app.presentation.theme.CarePulseTeal
import com.meditrack.app.presentation.theme.CarePulseTealRich
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun formatSlotDisplayTime(time24: String): String {
    return runCatching {
        val input = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())
        val output = DateTimeFormatter.ofPattern("hh:mm a", Locale.getDefault())
        LocalTime.parse(time24, input).format(output)
    }.getOrElse { time24 }
}

@Composable
fun PendingDoseCard(
    medicine: Medicine,
    slot: DoseSlot,
    isHighlighted: Boolean,
    isReadOnly: Boolean,
    onTaken: () -> Unit,
    onMissed: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val cardBg = if (isDark) Color(0xFF132F4C) else Color.White
    val borderCol = when {
        isHighlighted -> if (isDark) CarePulseCyan else CarePulseTeal
        isDark -> CarePulseCyan.copy(alpha = 0.24f)
        else -> CarePulseTeal.copy(alpha = 0.22f)
    }
    val titleCol = if (isDark) Color(0xFFEDF2F4) else CarePulseNavy
    val subCol = if (isDark) Color(0xFF94A3B8) else Color(0xFF475569)

    val timeLabel = formatSlotDisplayTime(slot.timeString)
    val isLowStock = medicine.remainingStock <= medicine.refillThreshold
    val isOutOfStock = medicine.remainingStock <= 0

    Card(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (isHighlighted) 10.dp else 5.dp,
                shape = RoundedCornerShape(24.dp),
                spotColor = CarePulseTeal.copy(alpha = 0.16f)
            )
            .border(
                width = if (isHighlighted) 2.dp else 1.dp,
                color = borderCol,
                shape = RoundedCornerShape(24.dp)
            )
            .semantics { contentDescription = "${medicine.name} dose at $timeLabel" },
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val iconAccent = if (isDark) CarePulseCyan else CarePulseTeal
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .background(iconAccent.copy(alpha = 0.12f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Medication,
                            contentDescription = null,
                            tint = iconAccent,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = medicine.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = titleCol
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        val stockText = if (isOutOfStock) "Out of stock" else "${medicine.remainingStock} left in stock"
                        Text(
                            text = "${medicine.dosage} • $stockText",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isOutOfStock) CarePulseRose else if (isLowStock) CarePulseAmber else subCol
                        )
                    }
                }

                // Time badge + quick edit/delete icons
                Column(horizontalAlignment = Alignment.End) {
                    Box(
                        modifier = Modifier
                            .background(
                                CarePulseCoral.copy(alpha = if (isDark) 0.22f else 0.18f),
                                RoundedCornerShape(50)
                            )
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = timeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) CarePulseCoral else Color(0xFFB45309)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = medicine.notes?.takeIf { it.isNotBlank() }
                        ?: "${medicine.frequency.displayName} • Tap when taken",
                    style = MaterialTheme.typography.bodySmall,
                    color = subCol,
                    modifier = Modifier.weight(1f)
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .size(36.dp)
                            .semantics { contentDescription = "Edit ${medicine.name}" }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit medicine",
                            tint = subCol,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(36.dp)
                            .semantics { contentDescription = "Delete ${medicine.name}" }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = "Delete medicine",
                            tint = subCol,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (!isReadOnly) {
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val missBg = if (isDark) Color(0xFF3B1B22) else CarePulseRoseLight.copy(alpha = 0.7f)
                    val missFg = if (isDark) Color(0xFFFCA5A5) else CarePulseRose
                    val missBorder = if (isDark) Color(0xFF7F1D1D) else Color(0xFFFECACA)

                    OutlinedButton(
                        onClick = onMissed,
                        modifier = Modifier
                            .weight(0.38f)
                            .defaultMinSize(minHeight = 48.dp)
                            .semantics { contentDescription = "Mark ${medicine.name} as missed" },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = missBg,
                            contentColor = missFg
                        ),
                        border = BorderStroke(1.dp, missBorder),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Missed",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    val takeBrush = Brush.horizontalGradient(
                        if (isDark) listOf(CarePulseTealRich, Color(0xFF14B8A6))
                        else listOf(CarePulseTeal, CarePulseTealRich)
                    )

                    Box(
                        modifier = Modifier
                            .weight(0.62f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(takeBrush)
                            .clickable(onClick = onTaken)
                            .semantics { contentDescription = "Mark ${medicine.name} as taken" },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Mark as Taken",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CompletedDoseRow(
    medicine: Medicine,
    slot: DoseSlot,
    isHighlighted: Boolean,
    onRevert: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val cardBg = if (isDark) Color(0xFF132F4C).copy(alpha = 0.85f) else Color.White.copy(alpha = 0.94f)
    val titleCol = if (isDark) Color(0xFFEDF2F4) else CarePulseNavy
    val isTaken = slot.status == DoseStatus.TAKEN
    val statusColor = if (isTaken) CarePulseEmerald else CarePulseRose
    val statusLabel = if (isTaken) "Taken" else "Missed"
    val timeLabel = formatSlotDisplayTime(slot.timeString)
    val borderCol = when {
        isHighlighted -> if (isDark) CarePulseCyan else CarePulseTeal
        isDark -> CarePulseCyan.copy(alpha = 0.16f)
        else -> CarePulseTeal.copy(alpha = 0.12f)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = if (isHighlighted) 2.dp else 1.dp,
                color = borderCol,
                shape = RoundedCornerShape(20.dp)
            )
            .semantics { contentDescription = "${medicine.name} $statusLabel at $timeLabel" },
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .background(statusColor.copy(alpha = 0.14f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isTaken) Icons.Default.CheckCircle else Icons.Default.Close,
                        contentDescription = statusLabel,
                        tint = statusColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = medicine.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = titleCol
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "$timeLabel • $statusLabel",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = statusColor
                    )
                }
            }

            val undoBg = if (isDark) CarePulseCyan.copy(alpha = 0.16f) else CarePulseTeal.copy(alpha = 0.10f)
            val undoFg = if (isDark) CarePulseCyan else CarePulseTeal

            Box(
                modifier = Modifier
                    .defaultMinSize(minHeight = 40.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(undoBg)
                    .clickable(onClick = onRevert)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .semantics { contentDescription = "Undo $statusLabel for ${medicine.name}" },
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = null,
                        tint = undoFg,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Undo",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = undoFg
                    )
                }
            }
        }
    }
}

@Composable
fun MedicineCard(
    item: TodayDoseItem,
    onTaken: (DoseSlot) -> Unit,
    onMissed: (DoseSlot) -> Unit,
    onRevert: (DoseSlot) -> Unit,
    onDelete: (Medicine) -> Unit,
    onEdit: (Medicine) -> Unit = {},
    isHighlighted: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item.slots.forEach { slot ->
            if (slot.status == DoseStatus.PENDING) {
                PendingDoseCard(
                    medicine = item.medicine,
                    slot = slot,
                    isHighlighted = isHighlighted,
                    isReadOnly = false,
                    onTaken = { onTaken(slot) },
                    onMissed = { onMissed(slot) },
                    onEdit = { onEdit(item.medicine) },
                    onDelete = { onDelete(item.medicine) }
                )
            } else {
                CompletedDoseRow(
                    medicine = item.medicine,
                    slot = slot,
                    isHighlighted = isHighlighted,
                    onRevert = { onRevert(slot) }
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MedicineCardPreview() {
    val item = TodayDoseItem(
        medicine = Medicine(
            id = 1,
            name = "Metformin 500mg",
            dosage = "1 tablet",
            frequency = Frequency.TWICE_DAILY,
            scheduledTimes = listOf("08:00", "20:00"),
            startDate = System.currentTimeMillis(),
            totalStock = 30,
            remainingStock = 24,
            color = 0xFF006D77.toInt()
        ),
        slots = listOf(
            DoseSlot(scheduledTimeMillis = 0L, status = DoseStatus.PENDING, timeString = "20:00"),
            DoseSlot(scheduledTimeMillis = 1L, status = DoseStatus.TAKEN, timeString = "08:00")
        )
    )
    MedicineCard(
        item = item,
        onTaken = {},
        onMissed = {},
        onRevert = {},
        onDelete = {},
        modifier = Modifier.padding(16.dp)
    )
}
