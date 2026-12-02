package com.example.moneymanager.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.moneymanager.data.local.AnomalyPreferences
import com.example.moneymanager.domain.model.ChatMessage
import com.example.moneymanager.domain.model.ChatSession
import com.example.moneymanager.domain.model.SmartReplyChip
import com.example.moneymanager.domain.repository.AiServiceRepository
import com.example.moneymanager.domain.repository.AuthRepository
import com.example.moneymanager.domain.repository.ChatHistoryRepository
import com.example.moneymanager.domain.repository.SettingsRepository
import com.example.moneymanager.domain.usecase.ai.DetectTransactionAnomalyUseCase
import com.example.moneymanager.domain.usecase.ai.GenerateSmartRepliesUseCase
import com.example.moneymanager.domain.usecase.budget.GetBudgetsUseCase
import com.example.moneymanager.domain.usecase.transaction.GetAllTransactionsUseCase
import com.example.moneymanager.util.PromptUtils
import com.example.moneymanager.util.toCurrencyString
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val aiServiceRepository: AiServiceRepository,
    private val getAllTransactionsUseCase: GetAllTransactionsUseCase,
    private val getBudgetsUseCase: GetBudgetsUseCase,
    private val settingsRepository: SettingsRepository,
    private val chatHistoryRepository: ChatHistoryRepository,
    private val authRepository: AuthRepository,
    private val generateSmartRepliesUseCase: GenerateSmartRepliesUseCase,
    private val detectTransactionAnomalyUseCase: DetectTransactionAnomalyUseCase,
    private val anomalyPreferences: AnomalyPreferences
) : ViewModel() {

    // --- Sessions & Current Session ---
    private val _sessions = MutableStateFlow<List<ChatSession>>(emptyList())
    val sessions: StateFlow<List<ChatSession>> = _sessions.asStateFlow()

    private val _currentSession = MutableStateFlow<ChatSession?>(null)
    val currentSession: StateFlow<ChatSession?> = _currentSession.asStateFlow()

    // --- Messages in Active Session ---
    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _chatState = MutableStateFlow<ChatUiState>(ChatUiState.Loading)
    val chatState: StateFlow<ChatUiState> = _chatState.asStateFlow()

    // Phase 5.2: Context-Aware Smart Replies
    private val _smartReplies = MutableStateFlow<List<SmartReplyChip>>(emptyList())
    val smartReplies: StateFlow<List<SmartReplyChip>> = _smartReplies.asStateFlow()

    private var financialContextPrompt: String = ""
    private var currentUserId: String = "local_user"
    private var messageCollectionJob: Job? = null

    init {
        observeUserAndSessions()
    }

    private fun observeUserAndSessions() {
        viewModelScope.launch {
            authRepository.currentUser.collectLatest { user ->
                currentUserId = user?.id ?: "local_user"
                loadSessions(currentUserId)
                initializeFinancialContext()
            }
        }
    }

    private fun loadSessions(userId: String) {
        viewModelScope.launch {
            chatHistoryRepository.getSessions(userId).collectLatest { sessionsList ->
                _sessions.value = sessionsList
                val current = _currentSession.value

                if (sessionsList.isEmpty()) {
                    // Create default first session if none exists
                    val defaultTitle = getDefaultSessionTitle()
                    val newSession = chatHistoryRepository.createNewSession(userId, defaultTitle)
                    _currentSession.value = newSession
                    observeMessagesForSession(newSession.id)
                } else if (current == null || sessionsList.none { it.id == current.id }) {
                    // Pick the most recent session
                    val latest = sessionsList.first()
                    _currentSession.value = latest
                    observeMessagesForSession(latest.id)
                } else {
                    // Update currentSession object in case title changed
                    val updated = sessionsList.firstOrNull { it.id == current.id }
                    if (updated != null) {
                        _currentSession.value = updated
                    }
                }
            }
        }
    }

    private fun observeMessagesForSession(sessionId: String) {
        messageCollectionJob?.cancel()
        messageCollectionJob = viewModelScope.launch {
            chatHistoryRepository.getMessagesForSession(sessionId).collectLatest { persistedMessages ->
                if (persistedMessages.isEmpty()) {
                    val welcomeText = getWelcomeText()
                    val initialMessage = ChatMessage(
                        sessionId = sessionId,
                        content = welcomeText,
                        isFromUser = false
                    )
                    chatHistoryRepository.saveMessage(currentUserId, sessionId, initialMessage)
                } else {
                    _messages.value = persistedMessages
                }
            }
        }
    }

    fun startNewChat() {
        viewModelScope.launch {
            val defaultTitle = getDefaultSessionTitle()
            val newSession = chatHistoryRepository.createNewSession(currentUserId, defaultTitle)
            _currentSession.value = newSession
            observeMessagesForSession(newSession.id)
        }
    }

    fun selectSession(session: ChatSession) {
        if (_currentSession.value?.id == session.id) return
        _currentSession.value = session
        observeMessagesForSession(session.id)
    }

    fun deleteSession(session: ChatSession) {
        viewModelScope.launch {
            val isCurrent = _currentSession.value?.id == session.id
            chatHistoryRepository.deleteSession(session.id)
            if (isCurrent) {
                val remaining = _sessions.value.filter { it.id != session.id }
                if (remaining.isNotEmpty()) {
                    val nextSession = remaining.first()
                    _currentSession.value = nextSession
                    observeMessagesForSession(nextSession.id)
                } else {
                    startNewChat()
                }
            }
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            val session = _currentSession.value
            if (session != null) {
                chatHistoryRepository.clearSession(session.id)
                val welcomeText = getClearedWelcomeText()
                val initialMessage = ChatMessage(
                    sessionId = session.id,
                    content = welcomeText,
                    isFromUser = false
                )
                chatHistoryRepository.saveMessage(currentUserId, session.id, initialMessage)
            }
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            chatHistoryRepository.clearHistory(currentUserId)
            startNewChat()
        }
    }

    fun sendSmartReply(chip: SmartReplyChip) {
        _smartReplies.value = _smartReplies.value.filterNot { it.id == chip.id }
        sendMessage(chip.promptText)
    }

    fun sendMessage(messageContent: String) {
        if (messageContent.isBlank()) return

        val session = _currentSession.value ?: run {
            viewModelScope.launch {
                val newSession = chatHistoryRepository.createNewSession(currentUserId, getDefaultSessionTitle())
                _currentSession.value = newSession
                observeMessagesForSession(newSession.id)
                sendMessage(messageContent)
            }
            return
        }

        // Auto-update session title from first user prompt if it's currently default
        val defaultTitles = listOf("Cuộc trò chuyện mới", "New Chat", "Trò chuyện mới")
        if (defaultTitles.contains(session.title)) {
            val smartTitle = messageContent.trim().take(32)
            if (smartTitle.isNotBlank()) {
                viewModelScope.launch {
                    chatHistoryRepository.updateSessionTitle(session.id, smartTitle)
                    _currentSession.value = session.copy(title = smartTitle)
                }
            }
        }

        val userMessage = ChatMessage(
            sessionId = session.id,
            content = messageContent,
            isFromUser = true
        )
        viewModelScope.launch {
            chatHistoryRepository.saveMessage(currentUserId, session.id, userMessage)
        }

        val loadingMessageId = UUID.randomUUID().toString()
        val tempMessages = _messages.value + ChatMessage(
            id = loadingMessageId,
            sessionId = session.id,
            content = "",
            isFromUser = false,
            isLoading = true
        )
        _messages.value = tempMessages

        viewModelScope.launch {
            try {
                val currentLanguage = settingsRepository.currentLanguage.value
                val prompt = PromptUtils.getChatAdvisorPrompt(
                    financialContextPrompt, messageContent, languageCode = currentLanguage
                )

                val result = aiServiceRepository.queryAi(prompt, jsonMode = false)

                removeLoadingMessage(loadingMessageId)
                result.fold(
                    onSuccess = { responseText ->
                        val aiMessage = ChatMessage(
                            sessionId = session.id,
                            content = responseText.trim(),
                            isFromUser = false
                        )
                        chatHistoryRepository.saveMessage(currentUserId, session.id, aiMessage)
                    },
                    onFailure = { error ->
                        val errMessage = ChatMessage(
                            sessionId = session.id,
                            content = "Connection error: ${error.message}",
                            isFromUser = false,
                            isError = true
                        )
                        chatHistoryRepository.saveMessage(currentUserId, session.id, errMessage)
                    }
                )
            } catch (e: Exception) {
                removeLoadingMessage(loadingMessageId)
                val errMessage = ChatMessage(
                    sessionId = session.id,
                    content = "Error: ${e.message}",
                    isFromUser = false,
                    isError = true
                )
                chatHistoryRepository.saveMessage(currentUserId, session.id, errMessage)
            }
        }
    }

    private fun removeLoadingMessage(messageId: String) {
        _messages.value = _messages.value.filter { it.id != messageId }
    }

    private fun getDefaultSessionTitle(): String {
        return if (settingsRepository.currentLanguage.value == "vi") "Cuộc trò chuyện mới" else "New Chat"
    }

    private fun getWelcomeText(): String {
        val currentLanguage = settingsRepository.currentLanguage.value
        return if (currentLanguage == "vi")
            "Xin chào! Tôi là trợ lý tài chính của bạn. Dựa trên dữ liệu tháng này, tôi có thể giúp gì cho bạn?"
        else
            "Hello! I am your financial assistant. Based on this month's data, how can I help you?"
    }

    private fun getClearedWelcomeText(): String {
        val currentLanguage = settingsRepository.currentLanguage.value
        return if (currentLanguage == "vi")
            "Đã xóa nội dung cuộc trò chuyện. Tôi có thể giúp gì cho bạn?"
        else
            "Conversation cleared. How can I help you?"
    }

    private fun initializeFinancialContext() {
        viewModelScope.launch {
            _chatState.value = ChatUiState.Loading

            try {
                val allTransactions = withTimeoutOrNull(3000) {
                    getAllTransactionsUseCase().first()
                } ?: emptyList()
                val allBudgets = withTimeoutOrNull(3000) {
                    getBudgetsUseCase(System.currentTimeMillis()).first()
                } ?: emptyList()

                val today = LocalDate.now()
                val thisMonthTransactions = allTransactions.filter {
                    val txDate = java.time.Instant.ofEpochMilli(it.date)
                        .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                    txDate.month == today.month && txDate.year == today.year
                }

                val totalIncome = thisMonthTransactions.filter { it.type == "income" }.sumOf { it.amount }
                val totalExpense = thisMonthTransactions.filter { it.type == "expense" }.sumOf { it.amount }
                val balance = totalIncome - totalExpense

                val expenseByCategory = thisMonthTransactions.filter { it.type == "expense" }
                    .groupBy { it.category }
                    .mapValues { entry -> entry.value.sumOf { it.amount } }
                    .toList().sortedByDescending { it.second }.take(3)
                    .joinToString(", ") { "${it.first}: ${it.second.toCurrencyString()}" }

                val budgetAnalysis = if (allBudgets.isNotEmpty()) {
                    val details = allBudgets.joinToString("\n") { budget ->
                        val spentForBudget = allTransactions.filter { tx ->
                            tx.category == budget.category &&
                                    tx.type == "expense" &&
                                    tx.date >= budget.startDate &&
                                    tx.date <= budget.endDate
                        }.sumOf { it.amount }
                        val percent = if (budget.allocatedAmount > 0) (spentForBudget / budget.allocatedAmount * 100).toInt() else 0
                        val status = when {
                            percent >= 100 -> "OVER BUDGET"
                            percent >= 80  -> "Warning"
                            else           -> "Safe"
                        }
                        "- ${budget.category}: ${spentForBudget.toCurrencyString()}/${budget.allocatedAmount.toCurrencyString()} ($percent% - $status)"
                    }
                    "\nBUDGET STATUS:\n$details"
                } else {
                    "\nBUDGET STATUS: No budgets configured."
                }

                val currentLanguage = settingsRepository.currentLanguage.value
                val currencyCode = if (currentLanguage == "vi") "VND" else "USD"
                val anomalies = detectTransactionAnomalyUseCase(
                    allTransactions = allTransactions,
                    dismissedIds = anomalyPreferences.dismissedIds.value,
                    currencyCode = currencyCode
                )
                _smartReplies.value = generateSmartRepliesUseCase(
                    allTransactions = allTransactions,
                    activeBudgets = allBudgets,
                    anomalies = anomalies,
                    languageCode = currentLanguage
                )

                financialContextPrompt = PromptUtils.getFinancialAdvisorPrompt(
                    totalIncome, totalExpense, balance, expenseByCategory, budgetAnalysis,
                    languageCode = currentLanguage
                )

                _chatState.value = ChatUiState.Success

            } catch (e: Exception) {
                Log.e("ChatViewModel", "Context init error: ${e.message}", e)
                _chatState.value = ChatUiState.Success
            }
        }
    }
}

sealed interface ChatUiState {
    data object Loading : ChatUiState
    data object Success : ChatUiState
    data class Error(val message: String) : ChatUiState
}
