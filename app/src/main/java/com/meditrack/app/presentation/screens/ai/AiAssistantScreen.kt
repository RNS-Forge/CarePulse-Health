package com.meditrack.app.presentation.screens.ai

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.meditrack.app.data.local.entity.ChatSessionEntity
import com.meditrack.app.data.remote.MedicalSourceLink
import com.meditrack.app.presentation.components.CarePulseBackground
import com.meditrack.app.presentation.components.CarePulseGlassCard
import com.meditrack.app.presentation.components.isCarePulseDark
import com.meditrack.app.presentation.theme.CarePulseAmber
import com.meditrack.app.presentation.theme.CarePulseCyan
import com.meditrack.app.presentation.theme.CarePulseEmerald
import com.meditrack.app.presentation.theme.CarePulseNavy
import com.meditrack.app.presentation.theme.CarePulseRose
import com.meditrack.app.presentation.theme.CarePulseTeal
import com.meditrack.app.presentation.theme.DancingScriptFontFamily
import com.meditrack.app.presentation.theme.MediTrackTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val quickPrompts = listOf(
    "Refill check?",
    "Missed dose tips",
    "Show my medicines",
    "Show my dose logs",
    "Add Paracetamol 500mg twice daily"
)

@Composable
fun AiAssistantScreen(
    viewModel: AiAssistantViewModel = hiltViewModel()
) {
    val messages by viewModel.messages.collectAsState()
    val sessions by viewModel.sessions.collectAsState()
    val activeSessionId by viewModel.activeSessionId.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val liveContextLabel by viewModel.liveContextLabel.collectAsState()

    AiAssistantContent(
        messages = messages,
        sessions = sessions,
        activeSessionId = activeSessionId,
        isLoading = isLoading,
        liveContextLabel = liveContextLabel,
        onSendMessage = viewModel::sendMessage,
        onStartNewChat = viewModel::startNewChat,
        onSelectSession = viewModel::selectSession,
        onDeleteSession = viewModel::deleteSession
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AiAssistantContent(
    messages: List<ChatMessage>,
    sessions: List<ChatSessionEntity>,
    activeSessionId: Long?,
    isLoading: Boolean,
    liveContextLabel: String,
    onSendMessage: (String) -> Unit,
    onStartNewChat: () -> Unit,
    onSelectSession: (Long) -> Unit,
    onDeleteSession: (Long) -> Unit
) {
    var inputQuery by remember { mutableStateOf("") }
    var showHistorySheet by remember { mutableStateOf(false) }
    var copiedMessageId by remember { mutableStateOf<Long?>(null) }

    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current

    val isDark = isCarePulseDark()
    val accentTeal = if (isDark) CarePulseCyan else CarePulseTeal
    val titleCol = if (isDark) Color(0xFFEDF2F4) else CarePulseNavy
    val subCol = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)

    LaunchedEffect(messages.size, isLoading) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    LaunchedEffect(copiedMessageId) {
        if (copiedMessageId != null) {
            delay(2_000)
            copiedMessageId = null
        }
    }

    fun copyMessageText(message: ChatMessage) {
        val cleanAction = message.actionSummary
            ?.replace(Regex("""^\[ACTION:[A-Z_]+\]\n?"""), "")
            ?.trim()
        val fullText = buildString {
            append(message.text)
            if (!cleanAction.isNullOrBlank()) {
                append("\n\n")
                append(cleanAction)
            }
            if (message.sources.isNotEmpty()) {
                append("\n\nVerified Medical Sources:\n")
                message.sources.forEach { append("• ${it.title} (${it.provider}): ${it.url}\n") }
            }
        }.trim()
        clipboardManager.setText(AnnotatedString(fullText))
        copiedMessageId = message.id
        coroutineScope.launch {
            snackbarHostState.showSnackbar("Copied response to clipboard")
        }
    }

    fun openMedicalSource(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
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
                // Header matching CarePulse Option A + compact companion toolbar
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
                                fontSize = 28.sp,
                                color = accentTeal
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

                        HeaderPillButton(
                            label = liveContextLabel,
                            icon = Icons.Filled.AutoAwesome,
                            accentTeal = accentTeal,
                            isDark = isDark,
                            contentDescriptionText = "View active medicines context",
                            onClick = { if (!isLoading) onSendMessage("Show my medicines") }
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "CarePulse AI",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = titleCol
                    )
                    Text(
                        text = "Your clinical friend • RAG-grounded medical answers & schedule actions",
                        style = MaterialTheme.typography.bodySmall,
                        color = subCol
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HeaderPillButton(
                            label = "History (${sessions.size})",
                            icon = Icons.Filled.History,
                            accentTeal = accentTeal,
                            isDark = isDark,
                            contentDescriptionText = "Open chat history",
                            onClick = { showHistorySheet = true }
                        )
                        HeaderPillButton(
                            label = "New Chat",
                            icon = Icons.Filled.AddComment,
                            accentTeal = accentTeal,
                            isDark = isDark,
                            contentDescriptionText = "Start new chat",
                            onClick = onStartNewChat
                        )
                        HeaderPillButton(
                            label = "My Meds",
                            icon = Icons.Filled.Medication,
                            accentTeal = accentTeal,
                            isDark = isDark,
                            contentDescriptionText = "See my medicines in chat",
                            onClick = { if (!isLoading) onSendMessage("Show my medicines") }
                        )
                        HeaderPillButton(
                            label = "Dose Logs",
                            icon = Icons.Filled.EventNote,
                            accentTeal = accentTeal,
                            isDark = isDark,
                            contentDescriptionText = "See my dose logs in chat",
                            onClick = { if (!isLoading) onSendMessage("Show my dose logs") }
                        )
                        HeaderPillButton(
                            label = "Add Med",
                            icon = Icons.Filled.AddCircleOutline,
                            accentTeal = accentTeal,
                            isDark = isDark,
                            contentDescriptionText = "Prefill add medicine prompt",
                            onClick = {
                                inputQuery = "Add "
                            }
                        )
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(top = 2.dp, bottom = 12.dp)
                ) {
                    items(
                        items = messages,
                        key = { "${it.id}_${it.createdAt}_${it.isUser}" }
                    ) { message ->
                        ChatBubble(
                            message = message,
                            isDark = isDark,
                            isCopied = copiedMessageId == message.id,
                            onCopyClick = { copyMessageText(message) },
                            onSourceClick = { openMedicalSource(it.url) }
                        )
                    }
                    if (isLoading) {
                        item(key = "loading_indicator") {
                            TypingIndicatorBubble(isDark = isDark, accentTeal = accentTeal, subCol = subCol)
                        }
                    }
                }

                // Quick prompt chips matching Option A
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
                                .clickable(enabled = !isLoading) { onSendMessage(prompt) }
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

                // Floating glass input bar matching Option A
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
                            placeholder = { Text("Ask about meds, add one, or check logs...") },
                            modifier = Modifier
                                .weight(1f)
                                .semantics { contentDescription = "AI question input" },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                disabledBorderColor = Color.Transparent
                            ),
                            maxLines = 3
                        )

                        IconButton(
                            onClick = {
                                if (inputQuery.isNotBlank() && !isLoading) {
                                    onSendMessage(inputQuery.trim())
                                    inputQuery = ""
                                }
                            },
                            enabled = inputQuery.isNotBlank() && !isLoading,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    if (inputQuery.isNotBlank() && !isLoading) CarePulseTeal
                                    else CarePulseTeal.copy(alpha = 0.35f)
                                )
                                .semantics { contentDescription = "Send message" }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ArrowUpward,
                                contentDescription = "Send",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showHistorySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val dateFmt = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }

        ModalBottomSheet(
            onDismissRequest = { showHistorySheet = false },
            sheetState = sheetState,
            containerColor = if (isDark) Color(0xFF0A2338) else Color(0xFFF8F9FA)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Chat History",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = titleCol
                        )
                        Text(
                            text = "Resume any past CarePulse AI conversation",
                            style = MaterialTheme.typography.bodySmall,
                            color = subCol
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            onStartNewChat()
                            showHistorySheet = false
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, accentTeal.copy(alpha = 0.45f)),
                        modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddComment,
                            contentDescription = null,
                            tint = accentTeal,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("New Chat", color = accentTeal, fontWeight = FontWeight.Bold)
                    }
                }

                if (sessions.isEmpty()) {
                    Text(
                        text = "No saved conversations yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = subCol
                    )
                } else {
                    sessions.forEach { session ->
                        val isActive = session.id == activeSessionId
                        CarePulseGlassCard(
                            modifier = Modifier.clickable {
                                onSelectSession(session.id)
                                showHistorySheet = false
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = session.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isActive) accentTeal else titleCol,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = (if (isActive) "Active • " else "") + dateFmt.format(Date(session.updatedAt)),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = subCol
                                    )
                                }

                                IconButton(
                                    onClick = { onDeleteSession(session.id) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .semantics { contentDescription = "Delete chat ${session.title}" }
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "Delete chat",
                                        tint = CarePulseRose
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TypingIndicatorBubble(
    isDark: Boolean,
    accentTeal: Color,
    subCol: Color
) {
    val transition = rememberInfiniteTransition(label = "ai_typing")
    val alpha1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(550), RepeatMode.Reverse),
        label = "dot1"
    )
    val alpha2 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(550, delayMillis = 160), RepeatMode.Reverse),
        label = "dot2"
    )
    val alpha3 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(550, delayMillis = 320), RepeatMode.Reverse),
        label = "dot3"
    )

    val cardBg = if (isDark) Color(0xFF132F4C) else Color.White.copy(alpha = 0.96f)
    val borderCol = if (isDark) CarePulseCyan.copy(alpha = 0.22f) else CarePulseTeal.copy(alpha = 0.14f)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = cardBg,
        shadowElevation = 3.dp,
        modifier = Modifier.border(1.dp, borderCol, RoundedCornerShape(22.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(alpha1, alpha2, alpha3).forEach { a ->
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .alpha(a)
                        .clip(CircleShape)
                        .background(accentTeal)
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Checking records & medical RAG...",
                style = MaterialTheme.typography.bodySmall,
                color = subCol
            )
        }
    }
}

@Composable
private fun HeaderPillButton(
    label: String,
    icon: ImageVector,
    accentTeal: Color,
    isDark: Boolean,
    contentDescriptionText: String,
    onClick: () -> Unit
) {
    val pillBg = if (isDark) CarePulseCyan.copy(alpha = 0.14f) else CarePulseTeal.copy(alpha = 0.10f)
    val pillBorder = if (isDark) CarePulseCyan.copy(alpha = 0.30f) else CarePulseTeal.copy(alpha = 0.25f)
    Row(
        modifier = Modifier
            .defaultMinSize(minHeight = 36.dp)
            .clip(RoundedCornerShape(50))
            .background(pillBg)
            .border(1.dp, pillBorder, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .semantics { contentDescription = contentDescriptionText },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentTeal,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = accentTeal
        )
    }
}

@Composable
fun ChatBubble(
    message: ChatMessage,
    isDark: Boolean = isCarePulseDark(),
    isCopied: Boolean = false,
    onCopyClick: () -> Unit = {},
    onSourceClick: (MedicalSourceLink) -> Unit = {}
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
    val subCol = if (message.isUser) {
        Color.White.copy(alpha = 0.85f)
    } else if (isDark) {
        Color(0xFF94A3B8)
    } else {
        Color(0xFF64748B)
    }
    val alignment = if (message.isUser) Alignment.End else Alignment.Start

    val roleSubtitle = when {
        message.isUser -> "You"
        message.actionSummary?.startsWith("[ACTION:ADDED]") == true -> "CarePulse AI • Added to Schedule"
        message.actionSummary?.startsWith("[ACTION:MEDICINES]") == true -> "CarePulse AI • Inventory Insight"
        message.actionSummary?.startsWith("[ACTION:LOGS]") == true -> "CarePulse AI • Dose Logs"
        else -> "CarePulse AI • Clinical Friend"
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = bubbleColor,
            shadowElevation = if (message.isUser) 2.dp else 3.dp,
            modifier = Modifier
                .widthIn(max = 330.dp)
                .border(1.dp, borderCol, RoundedCornerShape(22.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (!message.isUser) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(accentTeal.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = accentTeal,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = roleSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (message.isUser) Color.White.copy(alpha = 0.92f) else accentTeal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    val copyBg = if (message.isUser) {
                        Color.White.copy(alpha = 0.16f)
                    } else if (isDark) {
                        Color(0xFF0A2338)
                    } else {
                        Color(0xFFF1F5F9)
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(copyBg)
                            .clickable(onClick = onCopyClick)
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                            .semantics { contentDescription = "Copy message" },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isCopied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                            contentDescription = "Copy",
                            tint = if (isCopied) CarePulseEmerald else subCol,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isCopied) "Copied" else "Copy",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isCopied) CarePulseEmerald else subCol
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = message.text,
                    color = textColor,
                    fontSize = 15.sp,
                    lineHeight = 22.sp
                )

                if (!message.actionSummary.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    ActionSummaryCard(
                        rawSummary = message.actionSummary,
                        isDark = isDark,
                        accentTeal = accentTeal,
                        textColor = textColor
                    )
                }

                if (!message.isUser && message.sources.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            tint = accentTeal,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Trusted Medical References",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accentTeal
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        message.sources.forEach { source ->
                            val linkBg = if (isDark) Color(0xFF0A2338) else Color(0xFFF1F5F9)
                            val linkBorder = if (isDark) CarePulseCyan.copy(alpha = 0.2f) else CarePulseTeal.copy(alpha = 0.14f)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(linkBg)
                                    .border(1.dp, linkBorder, RoundedCornerShape(12.dp))
                                    .clickable { onSourceClick(source) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                                    .semantics { contentDescription = "Open ${source.title}" },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${source.provider}: ${source.title}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = accentTeal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Filled.OpenInNew,
                                    contentDescription = null,
                                    tint = accentTeal,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionSummaryCard(
    rawSummary: String,
    isDark: Boolean,
    accentTeal: Color,
    textColor: Color
) {
    val lines = rawSummary.lines().filter { it.isNotBlank() }
    val tag = lines.firstOrNull()?.takeIf { it.startsWith("[ACTION:") }
    val bodyLines = if (tag != null) lines.drop(1) else lines
    val header = bodyLines.firstOrNull().orEmpty()
    val items = bodyLines.drop(1)

    val isAdded = tag == "[ACTION:ADDED]"
    val cardAccent = if (isAdded) CarePulseEmerald else accentTeal
    val bg = cardAccent.copy(alpha = if (isDark) 0.14f else 0.08f)
    val border = cardAccent.copy(alpha = if (isDark) 0.34f else 0.24f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (header.isNotBlank()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = when (tag) {
                        "[ACTION:ADDED]" -> Icons.Filled.CheckCircle
                        "[ACTION:MEDICINES]" -> Icons.Filled.Medication
                        "[ACTION:LOGS]" -> Icons.Filled.EventNote
                        else -> Icons.Filled.AutoAwesome
                    },
                    contentDescription = null,
                    tint = cardAccent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = header,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = cardAccent
                )
            }
        }

        items.forEach { line ->
            val itemColor = when {
                line.endsWith(": TAKEN") -> CarePulseEmerald
                line.endsWith(": MISSED") -> CarePulseRose
                line.endsWith(": SKIPPED") -> CarePulseAmber
                else -> textColor
            }
            Text(
                text = line,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = itemColor,
                lineHeight = 18.sp
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun AiAssistantScreenPreview() {
    MediTrackTheme {
        AiAssistantContent(
            messages = listOf(
                ChatMessage(
                    id = 1L,
                    text = "Hey friend! I've checked your 2 active medicines. How can I help today?",
                    isUser = false,
                    sources = listOf(
                        MedicalSourceLink(
                            title = "MedlinePlus Drug Information",
                            url = "https://medlineplus.gov/druginformation.html",
                            provider = "NIH MedlinePlus"
                        )
                    )
                ),
                ChatMessage(
                    id = 2L,
                    text = "Add Vitamin D3 1000 IU once daily at 9am",
                    isUser = true
                ),
                ChatMessage(
                    id = 3L,
                    text = "Done! I added Vitamin D3 to your morning schedule. Taking it with breakfast helps absorption.",
                    isUser = false,
                    actionSummary = "[ACTION:ADDED]\nAdded Medicine: Vitamin D3 (1000 IU)\nSchedule: Once Daily at 09:00 • Stock: 14"
                )
            ),
            sessions = listOf(
                ChatSessionEntity(id = 1L, title = "Vitamin D3 & Morning Meds")
            ),
            activeSessionId = 1L,
            isLoading = false,
            liveContextLabel = "Live • 2 Meds",
            onSendMessage = {},
            onStartNewChat = {},
            onSelectSession = {},
            onDeleteSession = {}
        )
    }
}
