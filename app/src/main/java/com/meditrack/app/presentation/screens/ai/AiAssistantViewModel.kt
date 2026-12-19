package com.meditrack.app.presentation.screens.ai

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meditrack.app.data.local.dao.ChatDao
import com.meditrack.app.data.local.dao.UserDao
import com.meditrack.app.data.local.entity.ChatMessageEntity
import com.meditrack.app.data.local.entity.ChatSessionEntity
import com.meditrack.app.data.remote.AiIntentAction
import com.meditrack.app.data.remote.GroqAiService
import com.meditrack.app.data.remote.MedicalRagService
import com.meditrack.app.data.remote.MedicalSourceLink
import com.meditrack.app.data.remote.SupabaseSyncRepository
import com.meditrack.app.data.repository.AuthRepository
import com.meditrack.app.domain.model.DoseLog
import com.meditrack.app.domain.model.DoseStatus
import com.meditrack.app.domain.model.Medicine
import com.meditrack.app.domain.usecase.AddMedicineUseCase
import com.meditrack.app.domain.usecase.GetAllMedicinesUseCase
import com.meditrack.app.domain.usecase.GetDoseHistoryUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

data class ChatMessage(
    val id: Long = 0L,
    val text: String,
    val isUser: Boolean,
    val sources: List<MedicalSourceLink> = emptyList(),
    val actionSummary: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AiAssistantViewModel @Inject constructor(
    private val getAllMedicinesUseCase: GetAllMedicinesUseCase,
    private val addMedicineUseCase: AddMedicineUseCase,
    private val getDoseHistoryUseCase: GetDoseHistoryUseCase,
    private val authRepository: AuthRepository,
    private val userDao: UserDao,
    private val chatDao: ChatDao,
    private val medicalRagService: MedicalRagService,
    private val groqService: GroqAiService,
    private val supabaseSyncRepository: SupabaseSyncRepository
) : ViewModel() {

    private val jsonParser = Json { ignoreUnknownKeys = true }

    private val _sessions = MutableStateFlow<List<ChatSessionEntity>>(emptyList())
    val sessions: StateFlow<List<ChatSessionEntity>> = _sessions.asStateFlow()

    private val _activeSessionId = MutableStateFlow<Long?>(null)
    val activeSessionId: StateFlow<Long?> = _activeSessionId.asStateFlow()

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _liveContextLabel = MutableStateFlow("Live Context")
    val liveContextLabel: StateFlow<String> = _liveContextLabel.asStateFlow()

    private val paletteColors = listOf(
        0xFF006D77.toInt(),
        0xFF0D9488.toInt(),
        0xFFE29578.toInt(),
        0xFF2563EB.toInt(),
        0xFF059669.toInt()
    )

    init {
        observeSessions()
        observeActiveMessages()
        observeLiveContext()
    }

    private fun observeLiveContext() {
        viewModelScope.launch {
            getAllMedicinesUseCase(includeInactive = false).collect { meds ->
                _liveContextLabel.value = if (meds.isEmpty()) {
                    "Live Context"
                } else {
                    "Live • ${meds.size} Med${if (meds.size == 1) "" else "s"}"
                }
            }
        }
    }

    private fun observeSessions() {
        viewModelScope.launch {
            authRepository.loggedInEmailFlow.flatMapLatest { email ->
                if (!email.isNullOrBlank()) {
                    chatDao.getSessionsForUser(email)
                } else {
                    chatDao.getAllSessions()
                }
            }.collect { sessionList ->
                _sessions.value = sessionList
                val currentId = _activeSessionId.value
                if (sessionList.isEmpty()) {
                    createWelcomeSession()
                } else if (currentId == null || sessionList.none { it.id == currentId }) {
                    _activeSessionId.value = sessionList.first().id
                }
            }
        }
    }

    private fun observeActiveMessages() {
        viewModelScope.launch {
            _activeSessionId.flatMapLatest { sessionId ->
                if (sessionId == null) flowOf(emptyList())
                else chatDao.getMessagesForSession(sessionId)
            }.collect { entities ->
                _messages.value = entities.map { entity ->
                    ChatMessage(
                        id = entity.id,
                        text = entity.text,
                        isUser = entity.isUser,
                        sources = decodeSources(entity.sourcesJson),
                        actionSummary = entity.actionSummary,
                        createdAt = entity.createdAt
                    )
                }
            }
        }
    }

    fun startNewChat() {
        viewModelScope.launch {
            createWelcomeSession()
        }
    }

    fun selectSession(sessionId: Long) {
        _activeSessionId.value = sessionId
    }

    fun deleteSession(sessionId: Long) {
        viewModelScope.launch {
            chatDao.deleteSession(sessionId)
            supabaseSyncRepository.deleteChatSessionRemote(sessionId)
            if (_activeSessionId.value == sessionId) {
                _activeSessionId.value = null
            }
        }
    }

    fun sendMessage(query: String) {
        val trimmed = query.trim()
        if (trimmed.isBlank() || _isLoading.value) return

        viewModelScope.launch {
            _isLoading.value = true
            try {
                val sessionId = ensureActiveSession(trimmed)
                val now = System.currentTimeMillis()
                val userMsgEntity = ChatMessageEntity(
                    sessionId = sessionId,
                    text = trimmed,
                    isUser = true,
                    createdAt = now
                )
                val userMsgId = chatDao.insertMessage(userMsgEntity)

                val existingSession = chatDao.getSessionById(sessionId)
                if (existingSession != null && existingSession.title == DEFAULT_CHAT_TITLE) {
                    val newTitle = trimmed.take(44)
                    chatDao.updateSessionMeta(sessionId, newTitle, now)
                    supabaseSyncRepository.syncChatSession(existingSession.copy(title = newTitle, updatedAt = now))
                } else {
                    chatDao.touchSession(sessionId, now)
                    existingSession?.let { supabaseSyncRepository.syncChatSession(it.copy(updatedAt = now)) }
                }
                supabaseSyncRepository.syncChatMessage(userMsgEntity.copy(id = userMsgId), existingSession?.ownerEmail)

                val medicines = runCatching {
                    getAllMedicinesUseCase(includeInactive = false).first()
                }.getOrDefault(emptyList())
                val doseLogs = runCatching {
                    getDoseHistoryUseCase.all().first()
                }.getOrDefault(emptyList())
                val userName = runCatching {
                    userDao.getUser().first()?.displayName
                }.getOrNull().orEmpty()

                val recentTurns = chatDao.getMessagesForSessionList(sessionId)
                    .dropLast(1)
                    .takeLast(8)
                    .map { it.isUser to it.text }

                val ragResult = medicalRagService.retrieveContext(
                    query = trimmed,
                    medicines = medicines,
                    doseLogs = doseLogs,
                    userName = userName
                )

                val aiResult = groqService.chatWithRag(
                    userQuery = trimmed,
                    recentHistory = recentTurns,
                    patientContext = ragResult.patientContext,
                    medicalKnowledgeContext = ragResult.medicalKnowledgeContext
                )

                val (finalReply, actionSummary) = executeActionIfNeeded(
                    action = aiResult.action,
                    baseReply = aiResult.replyText,
                    medicines = medicines,
                    doseLogs = doseLogs
                )

                val responseTime = System.currentTimeMillis()
                val aiMsgEntity = ChatMessageEntity(
                    sessionId = sessionId,
                    text = finalReply,
                    isUser = false,
                    sourcesJson = encodeSources(ragResult.sources),
                    actionSummary = actionSummary,
                    createdAt = responseTime
                )
                val aiMsgId = chatDao.insertMessage(aiMsgEntity)
                chatDao.touchSession(sessionId, responseTime)
                chatDao.getSessionById(sessionId)?.let { supabaseSyncRepository.syncChatSession(it) }
                supabaseSyncRepository.syncChatMessage(aiMsgEntity.copy(id = aiMsgId), existingSession?.ownerEmail)
            } finally {
                _isLoading.value = false
            }
        }
    }

    private suspend fun executeActionIfNeeded(
        action: AiIntentAction,
        baseReply: String,
        medicines: List<Medicine>,
        doseLogs: List<DoseLog>
    ): Pair<String, String?> {
        return when (action) {
            is AiIntentAction.AddMedicine -> {
                val ownerEmail = authRepository.currentEmailSync()
                val startMillis = LocalDate.now()
                    .atStartOfDay(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
                val endMillis = startMillis + action.durationDays * 86_400_000L
                val color = paletteColors[medicines.size % paletteColors.size]
                val medicine = Medicine(
                    name = action.name,
                    dosage = action.dosage,
                    frequency = action.frequency,
                    scheduledTimes = action.scheduledTimes,
                    startDate = startMillis,
                    endDate = endMillis,
                    totalStock = action.totalStock,
                    remainingStock = action.totalStock,
                    refillThreshold = action.refillThreshold,
                    notes = action.notes.ifBlank { null },
                    color = color,
                    isActive = true,
                    ownerEmail = ownerEmail
                )
                val saveResult = addMedicineUseCase(medicine)
                saveResult.fold(
                    onSuccess = {
                        val badge = "[ACTION:ADDED]\n" +
                            "Added Medicine: ${medicine.name} (${medicine.dosage})\n" +
                            "Schedule: ${medicine.frequency.displayName} at ${medicine.scheduledTimes.joinToString(", ")} • Stock: ${medicine.totalStock}"
                        baseReply to badge
                    },
                    onFailure = { err ->
                        val failText = "$baseReply\n\nI tried saving ${action.name}, but hit a snag: ${err.message ?: "invalid fields"}."
                        failText to null
                    }
                )
            }

            is AiIntentAction.ShowMedicines -> {
                val filtered = when (action.filter) {
                    "LOW_STOCK" -> medicines.filter { it.remainingStock <= it.refillThreshold }
                    else -> medicines
                }
                val summary = if (filtered.isEmpty()) {
                    if (action.filter == "LOW_STOCK") "[ACTION:MEDICINES]\nLow-Stock Medicines\n• No low-stock medicines right now."
                    else "[ACTION:MEDICINES]\nYour Medicines\n• No medicines saved yet."
                } else {
                    val header = if (action.filter == "LOW_STOCK") {
                        "Low / Out-of-Stock Medicines (${filtered.size})"
                    } else {
                        "Your Medicines (${filtered.size})"
                    }
                    val lines = filtered.take(8).joinToString("\n") { med ->
                        "• ${med.name} (${med.dosage}) — ${med.scheduledTimes.joinToString(", ")} | Stock: ${med.remainingStock}/${med.totalStock}"
                    }
                    "[ACTION:MEDICINES]\n$header\n$lines"
                }
                baseReply to summary
            }

            is AiIntentAction.ShowDoseLogs -> {
                val zone = ZoneId.systemDefault()
                val cutoff = System.currentTimeMillis() - action.days * 86_400_000L
                val fmt = DateTimeFormatter.ofPattern("MMM d, HH:mm", Locale.getDefault())
                val filtered = doseLogs
                    .filter { it.scheduledTime >= cutoff }
                    .filter { log ->
                        val filterName = action.filterMedicine
                        filterName.isNullOrBlank() || log.medicineName.contains(filterName, ignoreCase = true)
                    }
                    .sortedByDescending { it.scheduledTime }

                val summary = if (filtered.isEmpty()) {
                    "[ACTION:LOGS]\nDose Logs (Last ${action.days}d)\n• No matching logs recorded yet."
                } else {
                    val taken = filtered.count { it.status == DoseStatus.TAKEN }
                    val missed = filtered.count { it.status == DoseStatus.MISSED }
                    val lines = filtered.take(8).joinToString("\n") { log ->
                        val timeStr = Instant.ofEpochMilli(log.scheduledTime).atZone(zone).format(fmt)
                        "• $timeStr — ${log.medicineName}: ${log.status.name}"
                    }
                    "[ACTION:LOGS]\nDose Logs (Last ${action.days}d • Taken: $taken, Missed: $missed)\n$lines"
                }
                baseReply to summary
            }

            AiIntentAction.None -> baseReply to null
        }
    }

    private suspend fun ensureActiveSession(seedTitle: String): Long {
        _activeSessionId.value?.let { return it }
        return createWelcomeSession(seedTitle.take(44))
    }

    private suspend fun createWelcomeSession(title: String = DEFAULT_CHAT_TITLE): Long {
        val email = authRepository.currentEmailSync()
        val now = System.currentTimeMillis()
        val session = ChatSessionEntity(
            title = title,
            ownerEmail = email,
            createdAt = now,
            updatedAt = now
        )
        val sessionId = chatDao.insertSession(session)
        val welcomeMsg = ChatMessageEntity(
            sessionId = sessionId,
            text = "Hey friend! I'm your CarePulse AI companion. Ask me anything about your medicines, interactions, or side effects — or just say \"Add Vitamin D3 1000 IU once daily\", \"Show my medicines\", or \"Show my dose logs\"!",
            isUser = false,
            sourcesJson = encodeSources(
                listOf(
                    MedicalSourceLink(
                        title = "NIH MedlinePlus Drug Information",
                        url = "https://medlineplus.gov/druginformation.html",
                        provider = "NIH MedlinePlus"
                    ),
                    MedicalSourceLink(
                        title = "U.S. FDA Drugs",
                        url = "https://www.fda.gov/drugs",
                        provider = "U.S. FDA"
                    )
                )
            ),
            createdAt = now
        )
        val welcomeId = chatDao.insertMessage(welcomeMsg)
        supabaseSyncRepository.syncChatSession(session.copy(id = sessionId))
        supabaseSyncRepository.syncChatMessage(welcomeMsg.copy(id = welcomeId), email)
        _activeSessionId.value = sessionId
        return sessionId
    }

    private fun encodeSources(sources: List<MedicalSourceLink>): String =
        runCatching { jsonParser.encodeToString(sources) }.getOrDefault("[]")

    private fun decodeSources(raw: String): List<MedicalSourceLink> =
        runCatching { jsonParser.decodeFromString<List<MedicalSourceLink>>(raw) }.getOrDefault(emptyList())

    companion object {
        private const val DEFAULT_CHAT_TITLE = "New Health Chat"
    }
}
