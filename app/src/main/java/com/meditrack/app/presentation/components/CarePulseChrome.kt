package com.meditrack.app.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.meditrack.app.presentation.theme.CarePulseCoral
import com.meditrack.app.presentation.theme.CarePulseCyan
import com.meditrack.app.presentation.theme.CarePulseNavy
import com.meditrack.app.presentation.theme.CarePulseTeal
import com.meditrack.app.presentation.theme.CarePulseTealRich
import com.meditrack.app.presentation.theme.DancingScriptFontFamily

@Composable
fun isCarePulseDark(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

@Composable
fun CarePulseBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = isCarePulseDark()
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

    Box(
        modifier = modifier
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
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        CarePulseCoral.copy(alpha = if (isDark) 0.12f else 0.15f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.12f, size.height * 0.90f),
                    radius = size.minDimension * 0.50f
                ),
                radius = size.minDimension * 0.50f,
                center = Offset(size.width * 0.12f, size.height * 0.90f)
            )
        }
        content()
    }
}

@Composable
fun CarePulsePageHeader(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    rightActionLabel: String? = null,
    rightActionIcon: ImageVector? = null,
    onRightAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isDark = isCarePulseDark()
    val brandTeal = if (isDark) CarePulseCyan else CarePulseTeal
    val titleCol = if (isDark) Color(0xFFEDF2F4) else CarePulseNavy
    val subCol = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        if (onBack != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                val backBg = if (isDark) Color(0xFF132F4C) else Color.White
                val backBorder = if (isDark) CarePulseCyan.copy(alpha = 0.24f) else CarePulseTeal.copy(alpha = 0.16f)
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .shadow(4.dp, RoundedCornerShape(16.dp), spotColor = CarePulseTeal.copy(alpha = 0.15f))
                        .clip(RoundedCornerShape(16.dp))
                        .background(backBg)
                        .border(1.dp, backBorder, RoundedCornerShape(16.dp))
                        .semantics { contentDescription = "Go back" }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = titleCol
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = titleCol
                    )
                    Text(
                        text = "CarePulse Health",
                        fontFamily = DancingScriptFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 20.sp,
                        color = brandTeal
                    )
                }
            }
        } else {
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
                        fontSize = 28.sp,
                        color = brandTeal
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Health",
                        fontFamily = DancingScriptFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 21.sp,
                        color = titleCol,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }

                if (rightActionLabel != null) {
                    val pillBg = if (isDark) CarePulseCyan.copy(alpha = 0.14f) else CarePulseTeal.copy(alpha = 0.10f)
                    val pillBorder = if (isDark) CarePulseCyan.copy(alpha = 0.30f) else CarePulseTeal.copy(alpha = 0.25f)
                    Row(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 36.dp)
                            .clip(RoundedCornerShape(50))
                            .background(pillBg)
                            .border(1.dp, pillBorder, RoundedCornerShape(50))
                            .then(
                                if (onRightAction != null) Modifier.clickable(onClick = onRightAction) else Modifier
                            )
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                            .semantics { contentDescription = rightActionLabel },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (rightActionIcon != null) {
                            Icon(
                                imageVector = rightActionIcon,
                                contentDescription = null,
                                tint = brandTeal,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = rightActionLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = brandTeal
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = titleCol
            )
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = subCol
                )
            }
        }
    }
}

@Composable
fun CarePulseGlassCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val isDark = isCarePulseDark()
    val cardBg = if (isDark) Color(0xFF132F4C) else Color.White.copy(alpha = 0.96f)
    val borderCol = if (isDark) CarePulseCyan.copy(alpha = 0.22f) else CarePulseTeal.copy(alpha = 0.14f)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 4.dp,
                shape = RoundedCornerShape(24.dp),
                spotColor = CarePulseTeal.copy(alpha = 0.14f)
            )
            .border(1.dp, borderCol, RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            content()
        }
    }
}

@Composable
fun CarePulsePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    isLoading: Boolean = false
) {
    val isDark = isCarePulseDark()
    val brush = Brush.horizontalGradient(
        if (!enabled) listOf(Color(0xFF94A3B8), Color(0xFF94A3B8))
        else if (isDark) listOf(CarePulseTealRich, Color(0xFF14B8A6))
        else listOf(CarePulseTeal, CarePulseTealRich)
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 54.dp)
            .shadow(6.dp, RoundedCornerShape(18.dp), spotColor = CarePulseTeal.copy(alpha = 0.28f))
            .clip(RoundedCornerShape(18.dp))
            .background(brush)
            .clickable(enabled = enabled && !isLoading, onClick = onClick)
            .semantics { contentDescription = text },
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            androidx.compose.material3.CircularProgressIndicator(
                strokeWidth = 3.dp,
                color = Color.White,
                modifier = Modifier.size(24.dp)
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}
