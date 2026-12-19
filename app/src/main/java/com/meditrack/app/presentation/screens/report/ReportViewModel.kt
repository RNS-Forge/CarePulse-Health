package com.meditrack.app.presentation.screens.report

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meditrack.app.data.local.dao.DoseLogDao
import com.meditrack.app.data.local.dao.UserDao
import com.meditrack.app.data.preferences.AppPreferences
import com.meditrack.app.data.remote.EmailService
import com.meditrack.app.data.repository.MedicineRepository
import com.meditrack.app.domain.usecase.DailyAdherence
import com.meditrack.app.domain.usecase.GetAdherenceReportUseCase
import com.meditrack.app.domain.usecase.MedicineAdherence
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class ReportUiState(
    val weeklyAdherencePercent: Float = 0f,
    val dailyBarData: List<DailyAdherence> = emptyList(),
    val perMedicineBreakdown: List<MedicineAdherence> = emptyList(),
    val selectedMonth: YearMonth = YearMonth.now(),
    val isSendingEmail: Boolean = false,
    val isLoading: Boolean = true
)

@HiltViewModel
class ReportViewModel @Inject constructor(
    private val getAdherenceReportUseCase: GetAdherenceReportUseCase,
    private val doseLogDao: DoseLogDao,
    private val medicineRepository: MedicineRepository,
    private val userDao: UserDao,
    private val appPreferences: AppPreferences,
    private val emailService: EmailService,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReportUiState())
    val uiState: StateFlow<ReportUiState> = _uiState.asStateFlow()

    private val _emailFeedback = MutableSharedFlow<String>()
    val emailFeedback: SharedFlow<String> = _emailFeedback.asSharedFlow()

    private var currentJob: Job? = null

    init {
        loadReport()
    }

    fun onMonthChanged(yearMonth: YearMonth) {
        _uiState.value = _uiState.value.copy(selectedMonth = yearMonth, isLoading = true)
        loadReport()
    }

    fun previousMonth() {
        onMonthChanged(_uiState.value.selectedMonth.minusMonths(1))
    }

    fun nextMonth() {
        onMonthChanged(_uiState.value.selectedMonth.plusMonths(1))
    }

    private fun loadReport() {
        currentJob?.cancel()
        currentJob = viewModelScope.launch {
            getAdherenceReportUseCase.forMonth(_uiState.value.selectedMonth).collect { report ->
                _uiState.value = _uiState.value.copy(
                    weeklyAdherencePercent = report.weeklyAdherencePercent,
                    dailyBarData = report.dailyBreakdown,
                    perMedicineBreakdown = report.perMedicineBreakdown,
                    isLoading = false
                )
            }
        }
    }

    fun sendWeeklyReportEmail() {
        viewModelScope.launch {
            val prefs = appPreferences.state.first()
            val user = userDao.getUserSync()
            val email = prefs.loggedInEmail ?: user?.email
            if (email.isNullOrBlank()) {
                _emailFeedback.emit("Sign in with an email address first to receive weekly reports.")
                return@launch
            }

            _uiState.value = _uiState.value.copy(isSendingEmail = true)
            val now = System.currentTimeMillis()
            val weekAgo = now - 7L * 24L * 60L * 60L * 1000L
            val allMeds = medicineRepository.getAllMedicines().first()
            val allowedIds = allMeds
                .filter { it.ownerEmail == null || it.ownerEmail.equals(email, ignoreCase = true) }
                .map { it.id }
                .toSet()
            val logs = doseLogDao.getDoseLogsBetweenList(weekAgo, now)
                .filter { it.medicineId in allowedIds }
            val completed = logs.filter { it.status == "TAKEN" || it.status == "MISSED" }
            val taken = completed.count { it.status == "TAKEN" }
            val missed = completed.count { it.status == "MISSED" }
            val pct = if (taken + missed > 0) (taken.toFloat() / (taken + missed)) * 100f else 0f
            val lines = completed.groupBy { it.medicineName }.map { (name, medLogs) ->
                val medTaken = medLogs.count { it.status == "TAKEN" }
                val medPct = if (medLogs.isNotEmpty()) (medTaken * 100) / medLogs.size else 0
                "$name: $medTaken/${medLogs.size} taken ($medPct%)"
            }

            val result = emailService.sendWeeklyReportEmail(
                toEmail = email,
                displayName = user?.displayName ?: "User",
                takenCount = taken,
                missedCount = missed,
                adherencePercent = pct,
                medicineLines = lines
            )
            _uiState.value = _uiState.value.copy(isSendingEmail = false)

            result.fold(
                onSuccess = {
                    appPreferences.setLastWeeklyReportSentAt(now)
                    _emailFeedback.emit("Weekly adherence report sent to $email")
                },
                onFailure = {
                    _emailFeedback.emit(it.message ?: "Failed to send weekly report email")
                }
            )
        }
    }

    fun exportReport() {
        val state = _uiState.value
        val formatter = DateTimeFormatter.ofPattern("MMMM yyyy")
        val monthStr = state.selectedMonth.format(formatter)

        val sb = StringBuilder()
        sb.appendLine("CarePulse Health Adherence Report — $monthStr")
        sb.appendLine("=".repeat(40))
        sb.appendLine()
        sb.appendLine("Overall Adherence: ${"%.1f".format(state.weeklyAdherencePercent)}%")
        sb.appendLine()
        sb.appendLine("Per Medicine Breakdown:")
        sb.appendLine("-".repeat(40))

        state.perMedicineBreakdown.forEach { med ->
            sb.appendLine("${med.name}: ${med.taken}/${med.total} taken (${"%.1f".format(med.adherencePercent)}%)")
        }

        sb.appendLine()
        sb.appendLine("Daily Breakdown:")
        sb.appendLine("-".repeat(40))

        state.dailyBarData.forEach { day ->
            sb.appendLine("${day.date}: Taken=${day.taken}, Missed=${day.missed}")
        }

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "CarePulse Health Report — $monthStr")
            putExtra(Intent.EXTRA_TEXT, sb.toString())
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(Intent.createChooser(shareIntent, "Export Report").apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        })
    }
}
