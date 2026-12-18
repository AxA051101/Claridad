package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.PieChartOutline
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.firebase.authStateFlow
import com.example.data.firebase.signOutUser
import com.example.data.repository.FinanceAiRepository
import com.example.data.repository.FinanceRepository
import com.example.model.FinanceFormatters
import com.example.model.MoneyTransaction
import com.example.model.TransactionType
import com.example.ui.components.SettingsSheet
import com.example.ui.components.TransactionSheet
import com.example.ui.screens.AdvisorScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.viewmodel.ClaridadViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class ClaridadTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    OVERVIEW(R.string.nav_overview, Icons.Rounded.PieChart, Icons.Outlined.PieChartOutline),
    TRANSACTIONS(R.string.nav_transactions, Icons.AutoMirrored.Rounded.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong),
    ADVISOR(R.string.nav_advisor, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome)
}

@Composable
fun ClaridadRoot() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { /* AuthStateListener updates currentUser reactively */ })
    } else {
        key(user.uid) {
            ClaridadAuthenticatedShell(
                currentUserId = user.uid,
                userEmail = user.email
            )
        }
    }
}

@Composable
private fun ClaridadAuthenticatedShell(
    currentUserId: String,
    userEmail: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: ClaridadViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ClaridadViewModel(
                    financeRepository = FinanceRepository(db),
                    aiRepository = FinanceAiRepository(),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val selectedMonth by viewModel.selectedMonth.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val monthlyTransactions by viewModel.monthlyTransactions.collectAsStateWithLifecycle()
    val filteredTransactions by viewModel.filteredTransactions.collectAsStateWithLifecycle()
    val transactionFilter by viewModel.transactionFilter.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val summary by viewModel.monthlySummary.collectAsStateWithLifecycle()
    val preferences by viewModel.preferencesState.collectAsStateWithLifecycle()
    val advisorState by viewModel.advisorState.collectAsStateWithLifecycle()
    val evaluationsState by viewModel.evaluationsState.collectAsStateWithLifecycle()
    val insightState by viewModel.insightState.collectAsStateWithLifecycle()

    var currentTabName by rememberSaveable { mutableStateOf(ClaridadTab.OVERVIEW.name) }
    val currentTab = ClaridadTab.entries.firstOrNull { it.name == currentTabName } ?: ClaridadTab.OVERVIEW

    var showTransactionSheet by remember { mutableStateOf(false) }
    var sheetInitialType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var editingTransaction by remember { mutableStateOf<MoneyTransaction?>(null) }
    var showSettingsSheet by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Return to Overview tab on system back from secondary tabs
    BackHandler(enabled = currentTab != ClaridadTab.OVERVIEW) {
        currentTabName = ClaridadTab.OVERVIEW.name
    }

    val openNewTransaction: (TransactionType) -> Unit = { type ->
        editingTransaction = null
        sheetInitialType = type
        showTransactionSheet = true
    }

    val openEditTransaction: (MoneyTransaction) -> Unit = { tx ->
        editingTransaction = tx
        sheetInitialType = tx.resolvedType()
        showTransactionSheet = true
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavRail) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    ClaridadTab.entries.forEach { tab ->
                        val selected = currentTab == tab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { currentTabName = tab.name },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = stringResource(tab.labelRes)
                                )
                            },
                            label = { Text(stringResource(tab.labelRes)) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            ),
                            modifier = Modifier.testTag("nav_rail_${tab.name.lowercase()}")
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    ClaridadTopBar(
                        monthLabel = FinanceFormatters.formatYearMonth(selectedMonth),
                        showMonthControls = currentTab != ClaridadTab.ADVISOR,
                        onPrevMonth = { viewModel.selectPreviousMonth() },
                        onNextMonth = { viewModel.selectNextMonth() },
                        onOpenSettings = { showSettingsSheet = true }
                    )
                },
                bottomBar = {
                    if (!useNavRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp
                        ) {
                            ClaridadTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTabName = tab.name },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(tab.labelRes),
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                    ),
                                    modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                },
                floatingActionButton = {
                    if (currentTab != ClaridadTab.ADVISOR) {
                        FloatingActionButton(
                            onClick = { openNewTransaction(TransactionType.EXPENSE) },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.testTag("add_transaction_fab")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.action_add_transaction)
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    when (currentTab) {
                        ClaridadTab.OVERVIEW -> {
                            OverviewScreen(
                                selectedMonth = selectedMonth,
                                transactionsState = transactionsState,
                                monthlyTransactions = monthlyTransactions,
                                summary = summary,
                                preferences = preferences,
                                insightState = insightState,
                                onQuickAddIncome = { openNewTransaction(TransactionType.INCOME) },
                                onQuickAddExpense = { openNewTransaction(TransactionType.EXPENSE) },
                                onOpenAdvisor = { currentTabName = ClaridadTab.ADVISOR.name },
                                onRequestInsight = { viewModel.requestMonthlyInsight() },
                                onViewAllTransactions = { currentTabName = ClaridadTab.TRANSACTIONS.name },
                                onEditTransaction = openEditTransaction
                            )
                        }

                        ClaridadTab.TRANSACTIONS -> {
                            TransactionsScreen(
                                transactions = filteredTransactions,
                                filter = transactionFilter,
                                searchQuery = searchQuery,
                                currency = preferences.resolvedCurrency(),
                                onFilterChange = { viewModel.setTransactionFilter(it) },
                                onSearchQueryChange = { viewModel.setSearchQuery(it) },
                                onEditTransaction = openEditTransaction,
                                onDeleteTransaction = { viewModel.deleteTransaction(it) }
                            )
                        }

                        ClaridadTab.ADVISOR -> {
                            AdvisorScreen(
                                summary = summary,
                                currency = preferences.resolvedCurrency(),
                                advisorState = advisorState,
                                evaluationsState = evaluationsState,
                                onEvaluatePurchase = { name, cents, cat, urgency, reason ->
                                    viewModel.evaluatePurchase(name, cents, cat, urgency, reason)
                                },
                                onMarkDecision = { id, name, cents, cat, decision ->
                                    viewModel.markEvaluationDecision(id, name, cents, cat, decision)
                                },
                                onDeleteEvaluation = { viewModel.deleteEvaluation(it) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showTransactionSheet) {
        TransactionSheet(
            initialType = sheetInitialType,
            editingTransaction = editingTransaction,
            currency = preferences.resolvedCurrency(),
            onDismiss = { showTransactionSheet = false },
            onSave = { id, type, cents, title, cat, note, epochDay ->
                viewModel.saveTransaction(
                    existingId = id,
                    type = type,
                    amountCents = cents,
                    title = title,
                    category = cat,
                    note = note,
                    dateEpochDay = epochDay,
                    onComplete = { showTransactionSheet = false }
                )
            },
            onDelete = editingTransaction?.let { tx ->
                { viewModel.deleteTransaction(tx.id) }
            }
        )
    }

    if (showSettingsSheet) {
        SettingsSheet(
            userEmail = userEmail,
            preferences = preferences,
            onDismiss = { showSettingsSheet = false },
            onSavePreferences = { currency, goal, budget ->
                viewModel.savePreferences(
                    currency = currency,
                    savingsGoalPercent = goal,
                    monthlyBudgetCents = budget,
                    onComplete = { showSettingsSheet = false }
                )
            },
            onSignOut = {
                showSettingsSheet = false
                signOutUser(
                    credentialManager = credentialManager,
                    scope = scope
                )
            }
        )
    }
}

@Composable
private fun ClaridadTopBar(
    monthLabel: String,
    showMonthControls: Boolean,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.background
    ) {
        Row(
            modifier = Modifier
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            if (showMonthControls) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onPrevMonth,
                        modifier = Modifier.testTag("prev_month_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.action_prev_month),
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = monthLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    IconButton(
                        onClick = onNextMonth,
                        modifier = Modifier.testTag("next_month_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.action_next_month),
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("open_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = stringResource(R.string.action_settings),
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
