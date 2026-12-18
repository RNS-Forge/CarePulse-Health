package com.meditrack.app.presentation.screens.ai

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meditrack.app.data.remote.GroqAiService
import com.meditrack.app.domain.usecase.GetAllMedicinesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ChatMessage(val text: String, val isUser: Boolean)

@HiltViewModel
class AiAssistantViewModel @Inject constructor(
    private val getAllMedicinesUseCase: GetAllMedicinesUseCase
) : ViewModel() {
    private val groqService = GroqAiService()

    private val _messages = MutableStateFlow<List<ChatMessage>>(
        listOf(ChatMessage("Hello! I am your CarePulse Health AI Assistant. How can I help you with your medications or schedule today?", false))
    )
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    fun sendMessage(query: String) {
        if (query.isBlank()) return
        val userMsg = ChatMessage(query, true)
        _messages.value = _messages.value + userMsg
        _isLoading.value = true

        viewModelScope.launch {
            val meds = try { getAllMedicinesUseCase().first() } catch (_: Exception) { emptyList() }
            val medContext = meds.joinToString(", ") { "${it.name} (${it.dosage}, frequency: ${it.frequency}, remaining stock: ${it.remainingStock})" }

            val aiReplyText = groqService.askGroq(query, medContext.ifEmpty { "No medicines currently added." })
            val aiMsg = ChatMessage(aiReplyText, false)
            _messages.value = _messages.value + aiMsg
            _isLoading.value = false
        }
    }
}
