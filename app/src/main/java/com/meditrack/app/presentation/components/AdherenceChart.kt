package com.meditrack.app.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.meditrack.app.domain.usecase.DailyAdherence
import com.meditrack.app.presentation.theme.CarePulseCoral
import com.meditrack.app.presentation.theme.CarePulseCyan
import com.meditrack.app.presentation.theme.CarePulseTeal
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun AdherenceChart(
    dailyData: List<DailyAdherence>,
    modifier: Modifier = Modifier
) {
    if (dailyData.isEmpty()) {
        Text(
            text = "No data available for chart",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.padding(16.dp)
        )
        return
    }

    val isDark = isCarePulseDark()
    val takenColor = if (isDark) CarePulseCyan else CarePulseTeal
    val missedColor = CarePulseCoral
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()

    val displayData = if (dailyData.size > 10) dailyData.takeLast(10) else dailyData
    val maxValue = displayData.maxOf { (it.taken + it.missed).coerceAtLeast(1) }.toFloat()
    val formatter = DateTimeFormatter.ofPattern("EEE")

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Adherence bar chart" }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(takenColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Taken", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.width(16.dp))
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(missedColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Missed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Spacer(modifier = Modifier.height(14.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
        ) {
            val slotWidth = (size.width - 24.dp.toPx()) / displayData.size.coerceAtLeast(1)
            val barWidth = (slotWidth * 0.28f).coerceIn(6.dp.toPx(), 16.dp.toPx())
            val gap = 3.dp.toPx()
            val chartHeight = size.height - 26.dp.toPx()
            val startX = 12.dp.toPx()
            val radius = CornerRadius(4.dp.toPx(), 4.dp.toPx())

            displayData.forEachIndexed { index, day ->
                val centerX = startX + index * slotWidth + slotWidth / 2f
                val takenX = centerX - barWidth - gap / 2f
                val missedX = centerX + gap / 2f

                val takenHeight = if (maxValue > 0f) (day.taken / maxValue) * chartHeight else 0f
                if (takenHeight > 0f) {
                    drawRoundRect(
                        color = takenColor,
                        topLeft = Offset(takenX, chartHeight - takenHeight),
                        size = Size(barWidth, takenHeight),
                        cornerRadius = radius
                    )
                }

                val missedHeight = if (maxValue > 0f) (day.missed / maxValue) * chartHeight else 0f
                if (missedHeight > 0f) {
                    drawRoundRect(
                        color = missedColor,
                        topLeft = Offset(missedX, chartHeight - missedHeight),
                        size = Size(barWidth, missedHeight),
                        cornerRadius = radius
                    )
                }

                drawContext.canvas.nativeCanvas.drawText(
                    day.date.format(formatter),
                    centerX,
                    size.height - 2.dp.toPx(),
                    android.graphics.Paint().apply {
                        textSize = 10.dp.toPx()
                        textAlign = android.graphics.Paint.Align.CENTER
                        color = labelColor
                        isAntiAlias = true
                    }
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun AdherenceChartPreview() {
    val data = listOf(
        DailyAdherence(LocalDate.now().minusDays(6), taken = 3, missed = 1),
        DailyAdherence(LocalDate.now().minusDays(5), taken = 4, missed = 0),
        DailyAdherence(LocalDate.now().minusDays(4), taken = 2, missed = 2),
        DailyAdherence(LocalDate.now().minusDays(3), taken = 4, missed = 0),
        DailyAdherence(LocalDate.now().minusDays(2), taken = 3, missed = 1),
        DailyAdherence(LocalDate.now().minusDays(1), taken = 1, missed = 3),
        DailyAdherence(LocalDate.now(), taken = 2, missed = 0)
    )
    AdherenceChart(dailyData = data, modifier = Modifier.padding(16.dp))
}
