package com.meditrack.app.presentation.screens.splash

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.meditrack.app.presentation.theme.DancingScriptFontFamily
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    onSplashFinished: () -> Unit
) {
    val line1Full = "CarePulse"
    val line2Full = "Health"

    var line1Count by remember { mutableIntStateOf(0) }
    var line2Count by remember { mutableIntStateOf(0) }
    var activeLine by remember { mutableIntStateOf(1) }
    var typingFinished by remember { mutableStateOf(false) }
    var showUnderline by remember { mutableStateOf(false) }
    var fadingOut by remember { mutableStateOf(false) }

    val infiniteTransition = rememberInfiniteTransition(label = "splashAmbient")
    val cursorAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 420),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cursorAlpha"
    )
    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowPulse"
    )

    val underlineProgress by animateFloatAsState(
        targetValue = if (showUnderline) 1f else 0f,
        animationSpec = tween(durationMillis = 620, easing = FastOutSlowInEasing),
        label = "underlineProgress"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (fadingOut) 0f else 1f,
        animationSpec = tween(durationMillis = 240),
        label = "contentAlpha"
    )
    val cursorFadeOut by animateFloatAsState(
        targetValue = if (typingFinished) 0f else 1f,
        animationSpec = tween(durationMillis = 260),
        label = "cursorFadeOut"
    )

    LaunchedEffect(Unit) {
        delay(140)
        for (i in 1..line1Full.length) {
            line1Count = i
            delay(72)
        }
        delay(140)
        activeLine = 2
        for (i in 1..line2Full.length) {
            line2Count = i
            delay(78)
        }
        typingFinished = true
        delay(100)
        showUnderline = true
        delay(780)
        fadingOut = true
        delay(240)
        onSplashFinished()
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    val bgBrush = if (isDark) {
        Brush.verticalGradient(
            listOf(Color(0xFF071929), Color(0xFF0A2338), Color(0xFF102A3C))
        )
    } else {
        Brush.verticalGradient(
            listOf(Color(0xFFEAF4F4), Color(0xFFF8F9FA), Color(0xFFFDF6F3))
        )
    }

    val topGlowColor = if (isDark) Color(0xFF006D77) else Color(0xFF83C5BE)
    val bottomGlowColor = Color(0xFFE29578)
    val line1Color = if (isDark) Color(0xFF83C5BE) else Color(0xFF006D77)
    val line2Color = if (isDark) Color(0xFFEDF2F4) else Color(0xFF0A2338)
    val coralAccent = Color(0xFFE29578)
    val underlineEndColor = if (isDark) Color(0xFF83C5BE) else Color(0xFF006D77)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
            .semantics { contentDescription = "CarePulse Health" },
        contentAlignment = Alignment.Center
    ) {
        // Subtle corner radial glows matching Option 3 (pure atmosphere, no icons)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val topRadius = size.minDimension * 0.62f * glowPulse
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        topGlowColor.copy(alpha = if (isDark) 0.30f else 0.26f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.10f, size.height * 0.12f),
                    radius = topRadius
                ),
                radius = topRadius,
                center = Offset(size.width * 0.10f, size.height * 0.12f)
            )

            val bottomRadius = size.minDimension * 0.66f * glowPulse
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        bottomGlowColor.copy(alpha = if (isDark) 0.16f else 0.22f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.90f, size.height * 0.88f),
                    radius = bottomRadius
                ),
                radius = bottomRadius,
                center = Offset(size.width * 0.90f, size.height * 0.88f)
            )
        }

        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .alpha(contentAlpha),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            TypingScriptLine(
                text = line1Full.take(line1Count),
                showCursor = activeLine == 1,
                cursorAlpha = cursorAlpha,
                cursorHeight = 42.dp,
                cursorColor = coralAccent
            ) {
                Text(
                    text = it,
                    fontFamily = DancingScriptFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 54.sp,
                    lineHeight = 62.sp,
                    color = line1Color,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            TypingScriptLine(
                text = line2Full.take(line2Count),
                showCursor = activeLine == 2,
                cursorAlpha = cursorAlpha * cursorFadeOut,
                cursorHeight = 28.dp,
                cursorColor = coralAccent
            ) {
                Text(
                    text = it,
                    fontFamily = DancingScriptFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 34.sp,
                    lineHeight = 40.sp,
                    color = line2Color,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Tapered coral-to-teal flourish underline
            val fullBarWidth = 132.dp
            Box(
                modifier = Modifier
                    .width(fullBarWidth * underlineProgress)
                    .height(3.dp)
                    .background(
                        brush = Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                coralAccent,
                                underlineEndColor,
                                Color.Transparent
                            )
                        ),
                        shape = RoundedCornerShape(50)
                    )
            )
        }
    }
}

@Composable
private fun TypingScriptLine(
    text: String,
    showCursor: Boolean,
    cursorAlpha: Float,
    cursorHeight: Dp,
    cursorColor: Color,
    content: @Composable (String) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Spacer(modifier = Modifier.width(7.dp))
        content(text)
        Spacer(modifier = Modifier.width(4.dp))
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(cursorHeight)
                .alpha(if (showCursor) cursorAlpha else 0f)
                .background(cursorColor, RoundedCornerShape(50))
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SplashScreenPreview() {
    SplashScreen(onSplashFinished = {})
}
