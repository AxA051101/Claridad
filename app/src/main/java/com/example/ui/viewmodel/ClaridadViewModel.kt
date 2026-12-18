package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.FinanceAiRepository
import com.example.data.repository.FinanceRepository
import com.example.model.AiMonthlyInsight
import com.example.model.AiPurchaseResult
import com.example.model.CategoryBreakdownItem
import com.example.model.CurrencyOption
import com.example.model.FinanceCategory
import com.example.model.FinanceFormatters
import com.example.model.MoneyTransaction
import com.example.model.MonthlySummary
import com.example.model.PurchaseDecision
import com.example.model.PurchaseEvaluation
import com.example.model.PurchaseUrgency
import com.example.model.TransactionType
import com.example.model.UserFinancePreferences
import com.example.model.YearMonthKey
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "ClaridadViewModel"
private const val STOP_TIMEOUT_MS = 5_000L

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

sealed interface AdvisorUiState {
    data object Idle : AdvisorUiState
    data object Loading : AdvisorUiState
    data class ResultReady(
        val evaluationId: String?,
        val itemName: String,
        val amountCents: Long,
        val category: FinanceCategory,
        val urgency: PurchaseUrgency,
        val result: AiPurchaseResult,
        val decision: PurchaseDecision = PurchaseDecision.PENDING
    ) : AdvisorUiState

    data class Error(val message: String) : AdvisorUiState
}

sealed interface InsightUiState {
    data object Idle : InsightUiState
    data object Loading : InsightUiState
    data class Success(val monthKey: YearMonthKey, val insight: AiMonthlyInsight) : InsightUiState
    data class Error(val message: String) : InsightUiState
}

enum class TransactionFilter {
    ALL, INCOME, EXPENSE
}

class ClaridadViewModel(
    private val financeRepository: FinanceRepository,
    private val aiRepository: FinanceAiRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _selectedMonth = MutableStateFlow(FinanceFormatters.currentYearMonth())
    val selectedMonth: StateFlow<YearMonthKey> = _selectedMonth.asStateFlow()

    private val _transactionFilter = MutableStateFlow(TransactionFilter.ALL)
    val transactionFilter: StateFlow<TransactionFilter> = _transactionFilter.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _advisorState = MutableStateFlow<AdvisorUiState>(AdvisorUiState.Idle)
    val advisorState: StateFlow<AdvisorUiState> = _advisorState.asStateFlow()

    private val _insightState = MutableStateFlow<InsightUiState>(InsightUiState.Idle)
    val insightState: StateFlow<InsightUiState> = _insightState.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    val transactionsState: StateFlow<DataUiState<List<MoneyTransaction>>> =
        financeRepository.observeTransactions(currentUserId)
            .map<List<MoneyTransaction>, DataUiState<List<MoneyTransaction>>> {
                DataUiState.Success(it)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing transactions", rootError)
                emit(DataUiState.Error(rootError.localizedMessage ?: "Error al cargar movimientos"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = DataUiState.Loading
            )

    val evaluationsState: StateFlow<DataUiState<List<PurchaseEvaluation>>> =
        financeRepository.observeEvaluations(currentUserId)
            .map<List<PurchaseEvaluation>, DataUiState<List<PurchaseEvaluation>>> {
                DataUiState.Success(it)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing evaluations", rootError)
                emit(DataUiState.Error(rootError.localizedMessage ?: "Error al cargar evaluaciones"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = DataUiState.Loading
            )

    val preferencesState: StateFlow<UserFinancePreferences> =
        financeRepository.observePreferences(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing preferences", firestoreError ?: error)
                emit(UserFinancePreferences(userId = currentUserId))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UserFinancePreferences(userId = currentUserId)
            )

    val monthlyTransactions: StateFlow<List<MoneyTransaction>> =
        combine(transactionsState, selectedMonth) { state, month ->
            val all = (state as? DataUiState.Success)?.data.orEmpty()
            all.filter { FinanceFormatters.yearMonthOfEpochDay(it.dateEpochDay) == month }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = emptyList()
        )

    val filteredTransactions: StateFlow<List<MoneyTransaction>> =
        combine(
            monthlyTransactions,
            transactionFilter,
            searchQuery
        ) { list, filter, query ->
            val normalizedQuery = query.trim().lowercase()
            list.filter { tx ->
                val matchesType = when (filter) {
                    TransactionFilter.ALL -> true
                    TransactionFilter.INCOME -> tx.resolvedType() == TransactionType.INCOME
                    TransactionFilter.EXPENSE -> tx.resolvedType() == TransactionType.EXPENSE
                }
                val matchesQuery = normalizedQuery.isEmpty() ||
                    tx.title.lowercase().contains(normalizedQuery) ||
                    tx.resolvedCategory().displayNameEs.lowercase().contains(normalizedQuery) ||
                    tx.note.orEmpty().lowercase().contains(normalizedQuery)
                matchesType && matchesQuery
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = emptyList()
        )

    val monthlySummary: StateFlow<MonthlySummary> =
        combine(monthlyTransactions, evaluationsState) { monthTxs, evalState ->
            var income = 0L
            var expense = 0L
            val expenseMap = mutableMapOf<FinanceCategory, Long>()

            for (tx in monthTxs) {
                if (tx.resolvedType() == TransactionType.INCOME) {
                    income += tx.amountCents
                } else {
                    expense += tx.amountCents
                    val cat = tx.resolvedCategory()
                    expenseMap[cat] = (expenseMap[cat] ?: 0L) + tx.amountCents
                }
            }

            val net = income - expense
            val savingsRate = if (income > 0L) {
                (((income - expense).toDouble() / income.toDouble()) * 100.0).toInt().coerceIn(-999, 100)
            } else {
                0
            }

            val breakdown = if (expense > 0L) {
                expenseMap.entries
                    .sortedByDescending { it.value }
                    .map { (cat, amt) ->
                        CategoryBreakdownItem(
                            category = cat,
                            amountCents = amt,
                            fraction = (amt.toFloat() / expense.toFloat()).coerceIn(0f, 1f)
                        )
                    }
            } else {
                emptyList()
            }

            val savedByAdvisor = (evalState as? DataUiState.Success)?.data
                .orEmpty()
                .filter { it.resolvedDecision() == PurchaseDecision.SAVED }
                .sumOf { it.amountCents }

            MonthlySummary(
                totalIncomeCents = income,
                totalExpenseCents = expense,
                netBalanceCents = net,
                savingsRatePercent = savingsRate,
                expenseByCategory = breakdown,
                savedByAdvisorCents = savedByAdvisor,
                transactionCount = monthTxs.size
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = MonthlySummary()
        )

    fun selectPreviousMonth() {
        _selectedMonth.value = _selectedMonth.value.previous()
        _insightState.value = InsightUiState.Idle
    }

    fun selectNextMonth() {
        _selectedMonth.value = _selectedMonth.value.next()
        _insightState.value = InsightUiState.Idle
    }

    fun setTransactionFilter(filter: TransactionFilter) {
        _transactionFilter.value = filter
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun saveTransaction(
        existingId: String?,
        type: TransactionType,
        amountCents: Long,
        title: String,
        category: FinanceCategory,
        note: String?,
        dateEpochDay: Long,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = if (existingId.isNullOrBlank()) {
                financeRepository.addTransaction(
                    userId = currentUserId,
                    type = type,
                    amountCents = amountCents,
                    title = title,
                    category = category,
                    note = note,
                    dateEpochDay = dateEpochDay
                ).map { Unit }
            } else {
                financeRepository.updateTransaction(
                    userId = currentUserId,
                    transactionId = existingId,
                    type = type,
                    amountCents = amountCents,
                    title = title,
                    category = category,
                    note = note,
                    dateEpochDay = dateEpochDay
                )
            }

            result.onSuccess {
                _snackbarMessages.tryEmit("Movimiento guardado")
                onComplete()
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.localizedMessage ?: "No se pudo guardar el movimiento")
            }
        }
    }

    fun deleteTransaction(transactionId: String) {
        viewModelScope.launch {
            financeRepository.deleteTransaction(currentUserId, transactionId)
                .onSuccess { _snackbarMessages.tryEmit("Movimiento eliminado") }
                .onFailure { err ->
                    _snackbarMessages.tryEmit(err.localizedMessage ?: "No se pudo eliminar")
                }
        }
    }

    fun evaluatePurchase(
        itemName: String,
        amountCents: Long,
        category: FinanceCategory,
        urgency: PurchaseUrgency,
        reason: String
    ) {
        viewModelScope.launch {
            _advisorState.value = AdvisorUiState.Loading
            try {
                val monthLabel = FinanceFormatters.formatYearMonth(_selectedMonth.value)
                val summary = monthlySummary.value
                val prefs = preferencesState.value

                val aiResult = aiRepository.evaluatePurchase(
                    itemName = itemName.trim(),
                    amountCents = amountCents,
                    category = category,
                    urgency = urgency,
                    reason = reason.trim(),
                    monthLabel = monthLabel,
                    summary = summary,
                    preferences = prefs
                )

                val savedId = financeRepository.saveEvaluation(
                    userId = currentUserId,
                    itemName = itemName.trim(),
                    amountCents = amountCents,
                    category = category,
                    urgency = urgency,
                    verdict = aiResult.verdict,
                    score = aiResult.score,
                    headline = aiResult.headline,
                    reasoning = aiResult.reasoning,
                    impactSummary = aiResult.impactSummary,
                    smartTip = aiResult.smartTip
                ).getOrNull()

                _advisorState.value = AdvisorUiState.ResultReady(
                    evaluationId = savedId,
                    itemName = itemName.trim(),
                    amountCents = amountCents,
                    category = category,
                    urgency = urgency,
                    result = aiResult,
                    decision = PurchaseDecision.PENDING
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI purchase evaluation timed out", e)
                _advisorState.value = AdvisorUiState.Error(
                    "El análisis tardó demasiado. Intenta de nuevo en unos segundos."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI purchase evaluation failed", e)
                _advisorState.value = AdvisorUiState.Error(
                    e.localizedMessage ?: "No se pudo completar el análisis con IA."
                )
            }
        }
    }

    fun clearAdvisorResult() {
        _advisorState.value = AdvisorUiState.Idle
    }

    fun markEvaluationDecision(
        evaluationId: String,
        itemName: String,
        amountCents: Long,
        category: FinanceCategory,
        decision: PurchaseDecision
    ) {
        viewModelScope.launch {
            val updateRes = financeRepository.updateEvaluationDecision(
                userId = currentUserId,
                evaluationId = evaluationId,
                decision = decision
            )
            updateRes.onSuccess {
                val currentAdvisor = _advisorState.value
                if (currentAdvisor is AdvisorUiState.ResultReady && currentAdvisor.evaluationId == evaluationId) {
                    _advisorState.value = currentAdvisor.copy(decision = decision)
                }

                if (decision == PurchaseDecision.BOUGHT) {
                    financeRepository.addTransaction(
                        userId = currentUserId,
                        type = TransactionType.EXPENSE,
                        amountCents = amountCents,
                        title = itemName.take(80),
                        category = category,
                        note = "Evaluado con Asesor IA",
                        dateEpochDay = FinanceFormatters.currentEpochDay()
                    )
                    _snackbarMessages.tryEmit("Compra registrada como gasto")
                } else {
                    _snackbarMessages.tryEmit("¡Bien hecho! Ahorro registrado")
                }
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.localizedMessage ?: "No se pudo actualizar la decisión")
            }
        }
    }

    fun deleteEvaluation(evaluationId: String) {
        viewModelScope.launch {
            financeRepository.deleteEvaluation(currentUserId, evaluationId)
                .onFailure { err ->
                    _snackbarMessages.tryEmit(err.localizedMessage ?: "No se pudo eliminar")
                }
        }
    }

    fun requestMonthlyInsight() {
        val currentMonth = _selectedMonth.value
        val summary = monthlySummary.value
        if (summary.transactionCount == 0) {
            _insightState.value = InsightUiState.Error(
                "Registra al menos un ingreso o gasto este mes para generar un análisis."
            )
            return
        }
        viewModelScope.launch {
            _insightState.value = InsightUiState.Loading
            try {
                val insight = aiRepository.generateMonthlyInsight(
                    monthLabel = FinanceFormatters.formatYearMonth(currentMonth),
                    summary = summary,
                    preferences = preferencesState.value
                )
                _insightState.value = InsightUiState.Success(currentMonth, insight)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Monthly insight timed out", e)
                _insightState.value = InsightUiState.Error(
                    "El análisis tardó demasiado. Intenta nuevamente."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Monthly insight failed", e)
                _insightState.value = InsightUiState.Error(
                    e.localizedMessage ?: "No se pudo generar el pulso mensual."
                )
            }
        }
    }

    fun savePreferences(
        currency: CurrencyOption,
        savingsGoalPercent: Int,
        monthlyBudgetCents: Long?,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            financeRepository.savePreferences(
                userId = currentUserId,
                currency = currency,
                savingsGoalPercent = savingsGoalPercent,
                monthlyBudgetCents = monthlyBudgetCents
            ).onSuccess {
                _snackbarMessages.tryEmit("Preferencias actualizadas")
                onComplete()
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.localizedMessage ?: "No se pudieron guardar los ajustes")
            }
        }
    }
}
