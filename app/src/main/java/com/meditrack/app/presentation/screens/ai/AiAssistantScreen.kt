package com.meditrack.app.presentation.screens.ai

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.meditrack.app.presentation.components.CarePulseBackground
import com.meditrack.app.presentation.components.CarePulsePageHeader
import com.meditrack.app.presentation.components.isCarePulseDark
import com.meditrack.app.presentation.theme.CarePulseCyan
import com.meditrack.app.presentation.theme.CarePulseNavy
import com.meditrack.app.presentation.theme.CarePulseTeal

private val quickPrompts = listOf(
    "Refill check?",
    "Missed dose tips",
    "Best time for my meds"
)

@Composable
fun AiAssistantScreen(
    viewModel: AiAssistantViewModel = hiltViewModel()
) {
    val messages by viewModel.messages.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    var inputQuery by remember { mutableStateOf("") }
    val isDark = isCarePulseDark()
    val accentTeal = if (isDark) CarePulseCyan else CarePulseTeal

    Scaffold(containerColor = Color.Transparent) { padding ->
        CarePulseBackground {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                CarePulsePageHeader(
                    title = "CarePulse AI",
                    subtitle = "Personalized medication insights",
                    rightActionLabel = "Live Context",
                    rightActionIcon = Icons.Filled.AutoAwesome
                )

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 12.dp)
                ) {
                    items(messages) { message ->
                        ChatBubble(message = message, isDark = isDark)
                    }
                    if (isLoading) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(26.dp),
                                    color = accentTeal,
                                    strokeWidth = 3.dp
                                )
                            }
                        }
                    }
                }

                // Quick prompt chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickPrompts.forEach { prompt ->
                        val chipBg = if (isDark) CarePulseCyan.copy(alpha = 0.14f) else CarePulseTeal.copy(alpha = 0.10f)
                        val chipBorder = if (isDark) CarePulseCyan.copy(alpha = 0.30f) else CarePulseTeal.copy(alpha = 0.24f)
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 38.dp)
                                .clip(RoundedCornerShape(50))
                                .background(chipBg)
                                .border(1.dp, chipBorder, RoundedCornerShape(50))
                                .clickable(enabled = !isLoading) { viewModel.sendMessage(prompt) }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                                .semantics { contentDescription = "Quick prompt $prompt" },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = prompt,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = accentTeal
                            )
                        }
                    }
                }

                // Floating input bar
                val inputCardBg = if (isDark) Color(0xFF132F4C) else Color.White.copy(alpha = 0.98f)
                val inputBorder = if (isDark) CarePulseCyan.copy(alpha = 0.24f) else CarePulseTeal.copy(alpha = 0.18f)

                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = inputCardBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                        .shadow(6.dp, RoundedCornerShape(28.dp), spotColor = CarePulseTeal.copy(alpha = 0.16f))
                        .border(1.dp, inputBorder, RoundedCornerShape(28.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = inputQuery,
                            onValueChange = { inputQuery = it },
                            placeholder = { Text("Ask about your schedule or doses...") },
                            modifier = Modifier
                                .weight(1f)
                                .semantics { contentDescription = "AI question input" },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                disabledBorderColor = Color.Transparent
                            ),
                            singleLine = true
                        )

                        IconButton(
                            onClick = {
                                if (inputQuery.isNotBlank() && !isLoading) {
                                    viewModel.sendMessage(inputQuery.trim())
                                    inputQuery = ""
                                }
                            },
                            enabled = inputQuery.isNotBlank() && !isLoading,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(
                                    if (inputQuery.isNotBlank() && !isLoading) CarePulseTeal
                                    else CarePulseTeal.copy(alpha = 0.35f)
                                )
                                .semantics { contentDescription = "Send message" }
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChatBubble(
    message: ChatMessage,
    isDark: Boolean = isCarePulseDark()
) {
    val accentTeal = if (isDark) CarePulseCyan else CarePulseTeal
    val bubbleColor = if (message.isUser) {
        CarePulseTeal
    } else {
        if (isDark) Color(0xFF132F4C) else Color.White.copy(alpha = 0.96f)
    }
    val textColor = if (message.isUser) {
        Color.White
    } else {
        if (isDark) Color(0xFFEDF2F4) else CarePulseNavy
    }
    val borderCol = if (message.isUser) {
        Color.Transparent
    } else {
        if (isDark) CarePulseCyan.copy(alpha = 0.22f) else CarePulseTeal.copy(alpha = 0.14f)
    }
    val alignment = if (message.isUser) Alignment.End else Alignment.Start

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = bubbleColor,
            shadowElevation = if (message.isUser) 2.dp else 3.dp,
            modifier = Modifier
                .widthIn(max = 310.dp)
                .border(1.dp, borderCol, RoundedCornerShape(22.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                if (!message.isUser) {
                    Text(
                        text = "CarePulse AI",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accentTeal
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
                Text(
                    text = message.text,
                    color = textColor,
                    fontSize = 15.sp,
                    lineHeight = 22.sp
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun AiAssistantScreenPreview() {
    AiAssistantScreen()
}
