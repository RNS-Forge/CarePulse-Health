package com.meditrack.app.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.meditrack.app.domain.model.DoseLog
import com.meditrack.app.domain.model.DoseStatus
import com.meditrack.app.presentation.theme.CarePulseCyan
import com.meditrack.app.presentation.theme.CarePulseEmerald
import com.meditrack.app.presentation.theme.CarePulseNavy
import com.meditrack.app.presentation.theme.CarePulseRose
import com.meditrack.app.presentation.theme.CarePulseTeal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DoseLogItem(
    doseLog: DoseLog,
    modifier: Modifier = Modifier
) {
    val isDark = isCarePulseDark()
    val cardBg = if (isDark) Color(0xFF132F4C) else Color.White.copy(alpha = 0.96f)
    val borderCol = if (isDark) CarePulseCyan.copy(alpha = 0.20f) else CarePulseTeal.copy(alpha = 0.14f)
    val titleCol = if (isDark) Color(0xFFEDF2F4) else CarePulseNavy
    val subCol = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)

    val statusColor = when (doseLog.status) {
        DoseStatus.TAKEN -> CarePulseEmerald
        DoseStatus.MISSED -> CarePulseRose
        DoseStatus.PENDING -> Color(0xFF94A3B8)
    }

    val statusIcon = when (doseLog.status) {
        DoseStatus.TAKEN -> Icons.Default.CheckCircle
        DoseStatus.MISSED -> Icons.Default.Close
        DoseStatus.PENDING -> Icons.Default.Schedule
    }

    val statusLabel = when (doseLog.status) {
        DoseStatus.TAKEN -> "Taken"
        DoseStatus.MISSED -> "Missed"
        DoseStatus.PENDING -> "Pending"
    }

    val timeFormat = SimpleDateFormat("hh:mm a", Locale.getDefault())
    val subtitleText = buildString {
        append(timeFormat.format(Date(doseLog.scheduledTime)))
        if (doseLog.loggedTime != null && doseLog.loggedTime > 0L) {
            append(" • Logged ")
            append(timeFormat.format(Date(doseLog.loggedTime)))
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(3.dp, RoundedCornerShape(20.dp), spotColor = CarePulseTeal.copy(alpha = 0.12f))
            .border(1.dp, borderCol, RoundedCornerShape(20.dp))
            .semantics { contentDescription = "${doseLog.medicineName} dose log" },
        shape = RoundedCornerShape(20.dp),
        color = cardBg
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(statusColor.copy(alpha = 0.14f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = statusLabel,
                        tint = statusColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = doseLog.medicineName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = titleCol
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodySmall,
                        color = subCol
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Box(
                modifier = Modifier
                    .background(statusColor.copy(alpha = 0.14f), RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = statusColor,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun DoseLogItemPreview() {
    DoseLogItem(
        doseLog = DoseLog(
            id = 1,
            medicineId = 1,
            medicineName = "Metformin 500mg",
            scheduledTime = System.currentTimeMillis(),
            loggedTime = System.currentTimeMillis(),
            status = DoseStatus.TAKEN
        ),
        modifier = Modifier.padding(16.dp)
    )
}
