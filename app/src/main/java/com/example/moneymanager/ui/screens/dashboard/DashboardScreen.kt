package com.example.moneymanager.ui.screens.dashboard

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.res.stringResource // [QUAN TRỌNG]
import com.example.moneymanager.R // [QUAN TRỌNG]
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.moneymanager.domain.model.NudgeActionTarget
import com.example.moneymanager.domain.model.Transaction
import com.example.moneymanager.ui.screens.dashboard.components.ProactiveCoachBanner
import com.example.moneymanager.ui.screens.dashboard.components.SavingsChallengeCard
import com.example.moneymanager.ui.screens.dashboard.components.SpendingCalendarCard
import com.example.moneymanager.ui.screens.dashboard.components.SubscriptionDetectorBottomSheet
import com.example.moneymanager.ui.screens.dashboard.components.SubscriptionHunterBanner
import com.example.moneymanager.ui.screens.dashboard.components.WeeklyDigestBottomSheet
import com.example.moneymanager.ui.screens.dashboard.components.WeeklyDigestEntryCard
import com.example.moneymanager.ui.theme.MoneyTheme
import com.example.moneymanager.ui.viewmodel.TransactionViewModel
import com.example.moneymanager.ui.viewmodel.BudgetViewModel
import com.example.moneymanager.ui.viewmodel.AiInsightViewModel
import com.example.moneymanager.ui.viewmodel.InsightUiState
import com.example.moneymanager.ui.viewmodel.ProactiveCoachViewModel
import com.example.moneymanager.ui.viewmodel.NotificationsViewModel
import com.example.moneymanager.ui.viewmodel.SavingsAndSubscriptionViewModel
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.AutoAwesome
import com.example.moneymanager.ui.viewmodel.AuthViewModel
import com.example.moneymanager.util.toCurrencyString
import com.example.moneymanager.util.toDate
import com.valentinilk.shimmer.shimmer
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun DashboardScreen(
    onNavigateToAddTransaction: () -> Unit,
    onNavigateToStatistics: () -> Unit,
    onNavigateToTransactions: () -> Unit,
    onNavigateToCategories: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToBudgets: () -> Unit,
    onNavigateToChat: () -> Unit,
    onNavigateToFinancialDna: () -> Unit = {},
    onNavigateToBankAccounts: () -> Unit = {},
    onNavigateToNotifications: () -> Unit = {},
    onTransactionClick: (String) -> Unit,
    openWeeklyDigestOnStart: Boolean = false,
    onConsumeWeeklyDigestFlag: () -> Unit = {},
    authViewModel: AuthViewModel = hiltViewModel(),
    transactionViewModel: TransactionViewModel = hiltViewModel(),
    budgetViewModel: BudgetViewModel = hiltViewModel(),
    aiInsightViewModel: AiInsightViewModel = hiltViewModel(),
    proactiveCoachViewModel: ProactiveCoachViewModel = hiltViewModel(),
    savingsAndSubscriptionViewModel: SavingsAndSubscriptionViewModel = hiltViewModel(),
    notificationsViewModel: NotificationsViewModel = hiltViewModel()
) {
    val currentUser by authViewModel.currentUser.collectAsState(initial = null)
    val transactionsState by transactionViewModel.transactionsState.collectAsState()
    val insightState by aiInsightViewModel.insightState.collectAsState()
    val activeNudge by proactiveCoachViewModel.activeNudge.collectAsStateWithLifecycle()
    val weeklyDigestState by proactiveCoachViewModel.digestState.collectAsStateWithLifecycle()
    val isRefreshingDigest by proactiveCoachViewModel.isRefreshingDigest.collectAsStateWithLifecycle()
    var showWeeklyDigestSheet by remember { mutableStateOf(false) }

    val activeChallenge by savingsAndSubscriptionViewModel.activeChallenge.collectAsStateWithLifecycle()
    val suggestedChallenges by savingsAndSubscriptionViewModel.suggestedChallenges.collectAsStateWithLifecycle()
    val detectedSubscriptions by savingsAndSubscriptionViewModel.detectedSubscriptions.collectAsStateWithLifecycle()
    val actionMessage by savingsAndSubscriptionViewModel.actionMessage.collectAsStateWithLifecycle()
    var showSubscriptionSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(currentUser) {
        currentUser?.id?.let { uid ->
            savingsAndSubscriptionViewModel.loadData(uid)
        }
    }

    LaunchedEffect(actionMessage) {
        actionMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            savingsAndSubscriptionViewModel.clearActionMessage()
        }
    }

    LaunchedEffect(openWeeklyDigestOnStart) {
        if (openWeeklyDigestOnStart) {
            showWeeklyDigestSheet = true
            proactiveCoachViewModel.loadWeeklyDigest(forceRefresh = false)
            onConsumeWeeklyDigestFlag()
        }
    }
    val currentLanguage by authViewModel.currentLanguage.collectAsState()
    val dashboardWidgetsOrder by authViewModel.dashboardWidgetsOrder.collectAsState()
    val dailyVelocityReport by budgetViewModel.dailyVelocityReport.collectAsState()
    val unreadNotificationCount by notificationsViewModel.unreadCount.collectAsStateWithLifecycle()
    val currencyCode by authViewModel.selectedCurrency.collectAsState()

    LaunchedEffect(Unit) {
        transactionViewModel.loadAllTransactions()
        budgetViewModel.loadBudgets()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 840.dp)
                    .fillMaxSize()
            ) {
            // 1. Emerald Header with Balance (Đã bỏ nút Chat ở đây)
            item {
                DashboardHeader(
                    user = currentUser,
                    transactionsState = transactionsState,
                    onProfileClick = onNavigateToProfile,
                    onNotificationsClick = onNavigateToNotifications,
                    unreadNotificationCount = unreadNotificationCount,
                    currencyCode = currencyCode
                )
            }
            // Phase 5.3: Dismissable Proactive AI Coach Nudge Banner
            item {
                activeNudge?.let { nudge ->
                    ProactiveCoachBanner(
                        nudge = nudge,
                        onActionClick = {
                            when (nudge.actionTarget) {
                                NudgeActionTarget.OPEN_CHAT -> onNavigateToChat()
                                NudgeActionTarget.OPEN_BUDGETS -> onNavigateToBudgets()
                                NudgeActionTarget.ADD_TRANSACTION -> onNavigateToAddTransaction()
                                NudgeActionTarget.OPEN_WEEKLY_DIGEST -> showWeeklyDigestSheet = true
                            }
                        },
                        onDismissClick = { proactiveCoachViewModel.dismissNudge(nudge.id) }
                    )
                }
            }
            item {
                dailyVelocityReport?.let { report ->
                    if (report.isHighVelocity) {
                        SpendingVelocityCard(
                            report = report,
                            currencyCode = currencyCode
                        )
                    }
                }
            }
            // 2. Quick Actions
            item {
                Spacer(modifier = Modifier.height(12.dp))
                QuickActionsSection(
                    onNavigateToStatistics = onNavigateToStatistics,
                    onNavigateToCategories = onNavigateToCategories,
                    onNavigateToChat = onNavigateToChat,
                    onNavigateToFinancialDna = onNavigateToFinancialDna,
                    onNavigateToBankAccounts = onNavigateToBankAccounts
                )
            }

            // Daily Expense Calendar Card
            item {
                val allTransactions = (transactionsState as? TransactionViewModel.TransactionsState.Success)
                    ?.transactions.orEmpty()
                SpendingCalendarCard(
                    transactions = allTransactions,
                    currencyCode = currencyCode,
                    languageCode = currentLanguage,
                    onTransactionClick = onTransactionClick,
                    onAddTransactionClick = onNavigateToAddTransaction
                )
            }

            // Phase 5.3: Weekly AI Digest entry strip
            item {
                Spacer(modifier = Modifier.height(8.dp))
                WeeklyDigestEntryCard(
                    digestState = weeklyDigestState,
                    currencyCode = currencyCode,
                    onOpenClick = { showWeeklyDigestSheet = true }
                )
            }

            // Phase 5.4: Gamified Savings Challenge Card
            item {
                SavingsChallengeCard(
                    activeChallenge = activeChallenge,
                    suggestedChallenges = suggestedChallenges,
                    currencyCode = currencyCode,
                    onAcceptChallenge = { challenge ->
                        savingsAndSubscriptionViewModel.acceptChallenge(challenge)
                    },
                    onAbandonChallenge = { id ->
                        savingsAndSubscriptionViewModel.abandonChallenge(id)
                    }
                )
            }

            // Phase 5.4: Smart Subscription Hunter Banner
            item {
                SubscriptionHunterBanner(
                    subscriptions = detectedSubscriptions,
                    currencyCode = currencyCode,
                    onClick = { showSubscriptionSheet = true }
                )
            }

            // Settings-driven Dynamic Widgets
            dashboardWidgetsOrder.forEach { widgetKey ->
                when (widgetKey) {
                    "AiInsight" -> {
                        item { AiInsightSection(insightState = insightState) }
                    }
                    "Overview" -> {
                        item {
                            SpendingOverviewSection(
                                transactionsState = transactionsState,
                                onNavigateToStatistics = onNavigateToStatistics,
                                currencyCode = currencyCode
                            )
                        }
                    }
                    "RecentTransactions" -> {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.recent_transactions),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.see_all),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.clickable { onNavigateToTransactions() }
                                )
                            }
                        }

                        when (val state = transactionsState) {
                            is TransactionViewModel.TransactionsState.Loading -> {
                                item {
                                    Box(modifier = Modifier
                                        .fillMaxWidth()
                                        .height(100.dp), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                            is TransactionViewModel.TransactionsState.Error -> {
                                item {
                                    Text(
                                        text = state.message,
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.padding(24.dp)
                                    )
                                }
                            }
                            is TransactionViewModel.TransactionsState.Success -> {
                                val recentTransactions = state.transactions.take(5)
                                if (recentTransactions.isEmpty()) {
                                    item { EmptyStateCard(onNavigateToAddTransaction) }
                                } else {
                                    items(recentTransactions, key = { it.id }) { transaction ->
                                        TransactionListItem(transaction, onTransactionClick, currencyCode)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(80.dp)) }
        }
        }
    }

    if (showWeeklyDigestSheet) {
        WeeklyDigestBottomSheet(
            digestState = weeklyDigestState,
            isRefreshing = isRefreshingDigest,
            currencyCode = currencyCode,
            onDismiss = { showWeeklyDigestSheet = false },
            onRefreshClick = { proactiveCoachViewModel.loadWeeklyDigest(forceRefresh = true) },
            onAskCoachClick = {
                showWeeklyDigestSheet = false
                onNavigateToChat()
            }
        )
    }

    if (showSubscriptionSheet) {
        SubscriptionDetectorBottomSheet(
            subscriptions = detectedSubscriptions,
            currencyCode = currencyCode,
            onConvertToRecurring = { sub ->
                currentUser?.id?.let { uid ->
                    savingsAndSubscriptionViewModel.convertSubscriptionToRecurring(sub, uid)
                }
            },
            onDismiss = { showSubscriptionSheet = false }
        )
    }
}

@Composable
fun DashboardHeader(
    user: com.example.moneymanager.data.model.User?,
    transactionsState: TransactionViewModel.TransactionsState,
    onProfileClick: () -> Unit,
    currencyCode: String,
    onNotificationsClick: () -> Unit = {},
    unreadNotificationCount: Int = 0
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val sharedPrefs = remember { context.getSharedPreferences("dashboard_settings", android.content.Context.MODE_PRIVATE) }
    var isMonthlyView by remember { mutableStateOf(sharedPrefs.getBoolean("balance_monthly_view", true)) }

    val now = remember { java.util.Calendar.getInstance() }
    val curMonth = now.get(java.util.Calendar.MONTH) + 1
    val curYear = now.get(java.util.Calendar.YEAR)

    val displayTransactions = remember(transactionsState, isMonthlyView) {
        if (transactionsState is TransactionViewModel.TransactionsState.Success) {
            if (isMonthlyView) {
                transactionsState.transactions.filter {
                    val txYear = if (it.year != 0) it.year else {
                        val c = java.util.Calendar.getInstance().apply { timeInMillis = it.date }
                        c.get(java.util.Calendar.YEAR)
                    }
                    val txMonth = if (it.month != 0) it.month else {
                        val c = java.util.Calendar.getInstance().apply { timeInMillis = it.date }
                        c.get(java.util.Calendar.MONTH) + 1
                    }
                    txYear == curYear && txMonth == curMonth
                }
            } else {
                transactionsState.transactions
            }
        } else emptyList()
    }

    Box(
        modifier = Modifier.fillMaxWidth()
    ) {
        // Curved Green Background adapts automatically with Balance Card height
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(bottom = 56.dp)
                .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
                .background(MoneyTheme.colors.headerBackground)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 12.dp, start = 20.dp, end = 20.dp, bottom = 4.dp)
        ) {
            // Top Row: Greeting & Profile
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.welcome_back),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                    Text(
                        text = user?.displayName ?: stringResource(R.string.no_name),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BadgedBox(
                        badge = {
                            if (unreadNotificationCount > 0) {
                                Badge(
                                    containerColor = MoneyTheme.colors.expenseColor,
                                    contentColor = Color.White
                                ) {
                                    Text(
                                        text = if (unreadNotificationCount > 99) "99+" else "$unreadNotificationCount",
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.2f))
                                .clickable { onNotificationsClick() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Notifications,
                                contentDescription = stringResource(R.string.notifications_title),
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.2f))
                            .clickable { onProfileClick() },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = user?.displayName?.firstOrNull()?.toString()?.uppercase() ?: "U",
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            fontSize = 20.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Balance Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Mode Selector Pill: [Tháng này] | [Toàn thời gian]
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(MoneyTheme.colors.subtleSurface)
                            .padding(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isMonthlyView) MaterialTheme.colorScheme.primary else Color.Transparent)
                                .clickable {
                                    isMonthlyView = true
                                    sharedPrefs.edit().putBoolean("balance_monthly_view", true).apply()
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.view_this_month),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isMonthlyView) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isMonthlyView) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (!isMonthlyView) MaterialTheme.colorScheme.primary else Color.Transparent)
                                .clickable {
                                    isMonthlyView = false
                                    sharedPrefs.edit().putBoolean("balance_monthly_view", false).apply()
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.view_all_time),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (!isMonthlyView) FontWeight.Bold else FontWeight.Medium,
                                    color = if (!isMonthlyView) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = stringResource(if (isMonthlyView) R.string.balance_this_month else R.string.balance_all_time),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    val income = displayTransactions.filter { it.type == "income" }.sumOf { it.amount }
                    val expense = displayTransactions.filter { it.type == "expense" }.sumOf { it.amount }
                    val balanceAmount = income - expense

                    Text(
                        text = balanceAmount.toCurrencyString(currencyCode),
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    // Income vs Expense Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        FinanceIndicator(
                            label = stringResource(R.string.income),
                            amount = income.toCurrencyString(currencyCode),
                            icon = Icons.Default.ArrowUpward,
                            color = MoneyTheme.colors.incomeColor,
                            bgColor = MoneyTheme.colors.incomeContainer,
                            modifier = Modifier.weight(1f)
                        )

                        FinanceIndicator(
                            label = stringResource(R.string.expenses),
                            amount = expense.toCurrencyString(currencyCode),
                            icon = Icons.Default.ArrowDownward,
                            color = MoneyTheme.colors.expenseColor,
                            bgColor = MoneyTheme.colors.expenseContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FinanceIndicator(
    label: String,
    amount: String,
    icon: ImageVector,
    color: Color,
    bgColor: Color,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(bgColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = amount,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun QuickActionsSection(
    onNavigateToStatistics: () -> Unit,
    onNavigateToCategories: () -> Unit,
    onNavigateToChat: () -> Unit,
    onNavigateToFinancialDna: () -> Unit = {},
    onNavigateToBankAccounts: () -> Unit = {}
) {
    Column(modifier = Modifier.padding(top = 16.dp)) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { QuickActionItem(stringResource(R.string.action_category), Icons.Default.Category, Color(0xFFEF5350), onNavigateToCategories) }
            item { QuickActionItem(stringResource(R.string.nav_statistics), Icons.Default.BarChart, Color(0xFFFFA000), onNavigateToStatistics) }
            item { QuickActionItem(stringResource(R.string.action_chat), Icons.Default.SmartToy, Color(0xFF9C27B0), onNavigateToChat) }
            item { QuickActionItem(stringResource(R.string.financial_dna_short), Icons.Default.Fingerprint, Color(0xFF00796B), onNavigateToFinancialDna) }
            item { QuickActionItem(stringResource(R.string.dashboard_bank_link), Icons.Default.AccountBalance, Color(0xFF1E88E5), onNavigateToBankAccounts) }
        }
    }
}

@Composable
fun QuickActionItem(text: String, icon: ImageVector, color: Color, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onClick() }) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(color.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = text, tint = color, modifier = Modifier.size(28.dp))
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
    }
}

// ... (Các phần còn lại của file giữ nguyên: SpendingOverviewSection, DonutChart, TransactionListItem, EmptyStateCard) ...

@Composable
fun AiInsightSection(insightState: InsightUiState) {
    var expanded by remember { mutableStateOf(false) }

    when (insightState) {
        is InsightUiState.Loading -> {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp)
                    .shimmer(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Box(modifier = Modifier
                        .width(150.dp)
                        .height(20.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp)))
                    Spacer(modifier = Modifier.height(16.dp))
                    Box(modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp)))
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(modifier = Modifier
                        .fillMaxWidth(0.8f)
                        .height(14.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp)))
                }
            }
        }
        is InsightUiState.Success -> {
            val insight = insightState.insight
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp)
                    .clickable { expanded = !expanded },
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "AI Sparkle",
                            tint = if (MoneyTheme.colors.isDark) Color(0xFFCE93D8) else Color(0xFF9C27B0), // Purple for AI
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.ai_monthly_insight),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Icon(
                            imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = insight.summaryText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = 22.sp
                    )

                    if (expanded && insight.actionableTip.isNotBlank()) {
                        val isDark = MoneyTheme.colors.isDark
                        Spacer(modifier = Modifier.height(12.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (isDark) Color(0xFF2B1C30) else Color(0xFFF3E5F5),
                                    RoundedCornerShape(12.dp)
                                )
                                .padding(12.dp)
                        ) {
                            Column {
                                Text(
                                    text = stringResource(R.string.ai_tip_for_you),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDark) Color(0xFFCE93D8) else Color(0xFF7B1FA2)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = insight.actionableTip,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
        else -> {
            // Unavailable or InsufficientData: gracefully hide the section to declutter UI
        }
    }
}

@Composable
fun SpendingOverviewSection(
    transactionsState: TransactionViewModel.TransactionsState,
    onNavigateToStatistics: () -> Unit,
    currencyCode: String
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp)
            .clickable { onNavigateToStatistics() },
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.expenses_breakdown),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(modifier = Modifier.height(20.dp))

            if (transactionsState is TransactionViewModel.TransactionsState.Success) {
                val expenses = transactionsState.transactions.filter { it.type == "expense" }
                if (expenses.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Donut Chart
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            DonutChart(
                                expenses = expenses,
                                modifier = Modifier
                                    .widthIn(max = 120.dp)
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                            )
                        }

                        // Legend (Top 3 Categories)
                        Column(modifier = Modifier.weight(1f)) {
                            val categories = expenses.groupBy { it.category }
                                .mapValues { it.value.sumOf { tx -> tx.amount } }
                                .toList()
                                .sortedByDescending { it.second }
                                .take(3)

                            categories.forEachIndexed { index, (cat, amount) ->
                                val color = getChartColor(index)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(color)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = cat,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = amount.toCurrencyString(currencyCode),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Text(stringResource(R.string.no_expense_data), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun DonutChart(
    expenses: List<Transaction>,
    modifier: Modifier = Modifier
) {
    val total = expenses.sumOf { it.amount }.toFloat()
    val grouped = expenses.groupBy { it.category }
        .mapValues { it.value.sumOf { tx -> tx.amount }.toFloat() }
        .toList()
        .sortedByDescending { it.second }

    val animationProgress = remember { Animatable(0f) }
    LaunchedEffect(expenses) {
        animationProgress.animateTo(1f, animationSpec = tween(durationMillis = 1000))
    }

    Canvas(modifier = modifier) {
        val strokeWidth = 12.dp.toPx()
        val radius = size.minDimension / 2 - strokeWidth / 2
        val center = Offset(size.width / 2, size.height / 2)

        var startAngle = -90f

        grouped.forEachIndexed { index, (_, amount) ->
            val sweepAngle = (amount / total) * 360f * animationProgress.value
            val color = getChartColor(index)

            drawArc(
                color = color,
                startAngle = startAngle,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2, radius * 2),
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            startAngle += sweepAngle
        }
    }
}

fun getChartColor(index: Int): Color {
    val colors = listOf(
        Color(0xFF00796B), // MediumGreen
        Color(0xFF00A79B), // LightGreen
        Color(0xFFFFC107), // Amber
        Color(0xFFEF5350), // Red
        Color(0xFF42A5F5)  // Blue
    )
    return colors[index % colors.size]
}

@Composable
fun TransactionListItem(
    transaction: Transaction,
    onClick: (String) -> Unit,
    currencyCode: String
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 6.dp)
            .clickable { transaction.id.let { onClick(it) } },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (transaction.type == "income") MoneyTheme.colors.incomeContainer else MoneyTheme.colors.expenseContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = com.example.moneymanager.ui.components.resolveTransactionIcon(
                        category = transaction.category,
                        description = transaction.description,
                        type = transaction.type
                    ),
                    contentDescription = null,
                    tint = if (transaction.type == "income") MoneyTheme.colors.incomeColor else MoneyTheme.colors.expenseColor,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = transaction.category,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(transaction.date.toDate()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = (if (transaction.type == "income") "+" else "-") +
                        transaction.amount.toCurrencyString(currencyCode),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (transaction.type == "income") MoneyTheme.colors.incomeColor else MoneyTheme.colors.expenseColor
            )
        }
    }
}

@Composable
fun EmptyStateCard(onAddClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(40.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier.size(64.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.no_transactions_yet),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))
        Button(
            onClick = onAddClick,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(stringResource(R.string.add_first_transaction))
        }
    }
}

@Composable
fun SpendingVelocityCard(
    report: com.example.moneymanager.domain.model.DailyVelocityReport,
    currencyCode: String
) {
    val isDark = MoneyTheme.colors.isDark
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MoneyTheme.colors.warningContainer),
        border = BorderStroke(1.dp, if (isDark) Color(0xFF664B1C) else Color(0xFFFFD54F)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (isDark) Color(0xFF4D3918) else Color(0xFFFFECB3)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = MoneyTheme.colors.warningColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.velocity_alert_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MoneyTheme.colors.warningColor
                )
                Spacer(modifier = Modifier.height(4.dp))
                val todayStr = report.todaySpent.toCurrencyString(currencyCode)
                val avgStr = report.dailyAverage.toCurrencyString(currencyCode)
                val projStr = report.projectedMonthTotal.toCurrencyString(currencyCode)
                val percentStr = String.format(Locale.getDefault(), "%.0f", report.percentOverAverage)
                Text(
                    text = stringResource(
                        R.string.velocity_alert_message,
                        todayStr,
                        percentStr,
                        avgStr,
                        projStr
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    lineHeight = 18.sp
                )
            }
        }
    }
}