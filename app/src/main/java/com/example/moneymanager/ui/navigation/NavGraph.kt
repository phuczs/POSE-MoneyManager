package com.example.moneymanager.ui.navigation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.NavGraph.Companion.findStartDestination
import com.example.moneymanager.domain.model.NudgeActionTarget
import com.example.moneymanager.ui.components.AddTransactionMethodSheet
import com.example.moneymanager.ui.components.BottomNavTab
import com.example.moneymanager.ui.components.FloatingNavBar
import com.example.moneymanager.ui.screens.auth.AuthScreen
import com.example.moneymanager.ui.screens.bank.BankAccountsScreen
import com.example.moneymanager.ui.screens.bank.BankDetailScreen
import com.example.moneymanager.ui.screens.bank.BankSandboxScreen
import com.example.moneymanager.ui.screens.bank.BankSyncSettingsScreen
import com.example.moneymanager.ui.screens.budget.BudgetScreen
import com.example.moneymanager.ui.screens.category.CategoriesScreen
import com.example.moneymanager.ui.screens.dashboard.DashboardScreen
import com.example.moneymanager.ui.screens.dna.FinancialDNAScreen
import com.example.moneymanager.ui.screens.notification.NotificationsScreen
import com.example.moneymanager.ui.screens.onboarding.OnboardingScreen
import com.example.moneymanager.util.NotificationHelper
import com.example.moneymanager.ui.screens.profile.ProfileScreen
import com.example.moneymanager.ui.screens.statistics.StatisticsScreen
import com.example.moneymanager.ui.screens.transaction.AddEditTransactionScreen
import com.example.moneymanager.ui.screens.transaction.TransactionsScreen
import com.example.moneymanager.ui.viewmodel.AuthViewModel
import com.example.moneymanager.ui.screens.chat.ChatScreen
import com.example.moneymanager.ui.viewmodel.ChatViewModel // Đảm bảo đã import ViewModel này
import com.example.moneymanager.ui.viewmodel.TransactionViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainContainer(
    navController: NavHostController,
    authViewModel: AuthViewModel = hiltViewModel(),
    transactionViewModel: TransactionViewModel = hiltViewModel(),
    openWeeklyDigestOnStart: Boolean = false,
    onConsumeWeeklyDigestFlag: () -> Unit = {}
) {
    val isAuthenticated by authViewModel.isAuthenticated.collectAsState()
    val currentLanguage by authViewModel.currentLanguage.collectAsState()
    val quickAddState by transactionViewModel.quickAddState.collectAsState()
    val habitualSuggestion by transactionViewModel.habitualSuggestion.collectAsState()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    var showAddMethodSheet by remember { mutableStateOf(false) }
    var quickAddText by remember { mutableStateOf("") }
    var quickAddError by remember { mutableStateOf<String?>(null) }
    val mainSnackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(isAuthenticated, currentLanguage) {
        if (!isAuthenticated) return@LaunchedEffect
        NotificationHelper.liveBankAlertEvents.collect { alert ->
            val actionLabel = if (currentLanguage.equals("vi", ignoreCase = true)) {
                "Cập nhật GD"
            } else {
                "Update Tx"
            }
            val snackbarResult = mainSnackbarHostState.showSnackbar(
                message = "${alert.title} — ${alert.message}",
                actionLabel = actionLabel,
                duration = SnackbarDuration.Long
            )
            if (snackbarResult == SnackbarResult.ActionPerformed) {
                navigateForAppNotificationTarget(navController, alert.navTarget)
            }
        }
    }

    LaunchedEffect(quickAddState) {
        when (val state = quickAddState) {
            is TransactionViewModel.QuickAddState.Success -> {
                quickAddText = ""
                quickAddError = null
                showAddMethodSheet = false
                mainSnackbarHostState.showSnackbar(state.message)
            }
            is TransactionViewModel.QuickAddState.Error -> {
                quickAddError = state.message
            }
            is TransactionViewModel.QuickAddState.Loading -> {
                quickAddError = null
            }
            else -> {}
        }
    }

    val topLevelRoutes = remember {
        setOf(
            Screen.Dashboard.route,
            Screen.Transactions.route,
            Screen.Budgets.route,
            Screen.Profile.route
        )
    }
    val shouldShowBottomBar = isAuthenticated && currentRoute in topLevelRoutes

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(mainSnackbarHostState) },
        bottomBar = {
            if (shouldShowBottomBar) {
                val selectedTab = when {
                    currentRoute == Screen.Transactions.route || currentRoute?.startsWith("transactions_screen") == true -> BottomNavTab.TRANSACTIONS
                    currentRoute == Screen.Budgets.route -> BottomNavTab.BUDGETS
                    currentRoute == Screen.Profile.route -> BottomNavTab.PROFILE
                    else -> BottomNavTab.HOME
                }
                FloatingNavBar(
                    selectedTab = selectedTab,
                    onSelectTab = { tab ->
                        val targetRoute = when (tab) {
                            BottomNavTab.HOME -> Screen.Dashboard.route
                            BottomNavTab.TRANSACTIONS -> Screen.Transactions.route
                            BottomNavTab.BUDGETS -> Screen.Budgets.route
                            BottomNavTab.PROFILE -> Screen.Profile.route
                        }
                        navController.navigate(targetRoute) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onAddClick = {
                        quickAddError = null
                        showAddMethodSheet = true
                    }
                )
            }
        }
    ) { paddingValues ->
        val contentModifier = if (shouldShowBottomBar) {
            Modifier
                .padding(paddingValues)
                .consumeWindowInsets(paddingValues)
        } else {
            Modifier.padding(PaddingValues(0.dp))
        }
        NavGraph(
            navController = navController,
            authViewModel = authViewModel,
            openWeeklyDigestOnStart = openWeeklyDigestOnStart,
            onConsumeWeeklyDigestFlag = onConsumeWeeklyDigestFlag,
            modifier = contentModifier
        )

        if (showAddMethodSheet) {
            AddTransactionMethodSheet(
                quickAddText = quickAddText,
                onQuickAddTextChange = {
                    quickAddText = it
                    quickAddError = null
                },
                isQuickAddLoading = quickAddState is TransactionViewModel.QuickAddState.Loading,
                errorMessage = quickAddError,
                habitualSuggestion = habitualSuggestion,
                currencyCode = if (currentLanguage == "vi") "VND" else "USD",
                languageCode = currentLanguage,
                onSubmitQuickAdd = {
                    if (quickAddText.isNotBlank()) {
                        transactionViewModel.processQuickAdd(quickAddText, currentLanguage)
                    }
                },
                onExecuteHabit = { suggestion ->
                    transactionViewModel.executeHabit(suggestion, currentLanguage)
                },
                onSelectManualAdd = {
                    showAddMethodSheet = false
                    navController.navigate(Screen.AddTransaction.route)
                },
                onDismiss = { showAddMethodSheet = false }
            )
        }
    }
}

@Composable
fun NavGraph(
    navController: NavHostController,
    authViewModel: AuthViewModel = hiltViewModel(),
    openWeeklyDigestOnStart: Boolean = false,
    onConsumeWeeklyDigestFlag: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isAuthenticated by authViewModel.isAuthenticated.collectAsState()
    val hasCompletedOnboarding by authViewModel.hasCompletedOnboarding.collectAsState()
    val authState by authViewModel.authState.collectAsState()

    // Handle auth state changes safely in LaunchedEffect
    androidx.compose.runtime.LaunchedEffect(authState) {
        when (authState) {
            is AuthViewModel.AuthState.SignedOut,
            is AuthViewModel.AuthState.AccountDeleted -> {
                navController.navigate(Screen.Login.route) {
                    popUpTo(0) { inclusive = true }
                }
                authViewModel.resetState()
            }
            else -> {}
        }
    }

    val startDestination = remember {
        when {
            !isAuthenticated -> Screen.Login.route
            !hasCompletedOnboarding -> Screen.Onboarding.route
            else -> Screen.Dashboard.route
        }
    }

    // When authentication or remote onboarding status resolves, navigate cleanly to the target screen
    androidx.compose.runtime.LaunchedEffect(isAuthenticated, hasCompletedOnboarding) {
        if (isAuthenticated) {
            val current = navController.currentDestination?.route
            if (current == Screen.Login.route || current == null) {
                val destination = if (!hasCompletedOnboarding) Screen.Onboarding.route else Screen.Dashboard.route
                navController.navigate(destination) {
                    popUpTo(Screen.Login.route) { inclusive = true }
                    launchSingleTop = true
                }
            } else if (current == Screen.Onboarding.route && hasCompletedOnboarding) {
                navController.navigate(Screen.Dashboard.route) {
                    popUpTo(Screen.Onboarding.route) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier
    ) {
        // Auth screens
        composable(Screen.Login.route) {
            AuthScreen(
                onAuthSuccess = {
                    val destination = if (!hasCompletedOnboarding) Screen.Onboarding.route else Screen.Dashboard.route
                    navController.navigate(destination) {
                        popUpTo(Screen.Login.route) { inclusive = true }
                    }
                    authViewModel.resetState()
                }
            )
        }

        // Onboarding screen
        composable(Screen.Onboarding.route) {
            OnboardingScreen(
                onComplete = {
                    val popped = navController.popBackStack()
                    if (!popped) {
                        navController.navigate(Screen.Dashboard.route) {
                            popUpTo(Screen.Onboarding.route) { inclusive = true }
                        }
                    }
                }
            )
        }

        // Main app screens
        composable(Screen.Dashboard.route) {
            DashboardScreen(
                onNavigateToAddTransaction = { navController.navigate(Screen.AddTransaction.route) },
                onNavigateToTransactions = { navController.navigate(Screen.Transactions.route) },
                onNavigateToCategories = { navController.navigate(Screen.Categories.route) },
                onNavigateToProfile = { navController.navigate(Screen.Profile.route) },
                onTransactionClick = { transactionId ->
                    navController.navigate(Screen.EditTransaction.createRoute(transactionId))
                },
                onNavigateToStatistics = { navController.navigate(Screen.Statistics.route)},
                onNavigateToBudgets = { navController.navigate(Screen.Budgets.route) },
                onNavigateToChat = { navController.navigate(Screen.Chat.route) },
                onNavigateToFinancialDna = { navController.navigate(Screen.FinancialDna.route) },
                onNavigateToNotifications = { navController.navigate(Screen.Notifications.route) },
                openWeeklyDigestOnStart = openWeeklyDigestOnStart,
                onConsumeWeeklyDigestFlag = onConsumeWeeklyDigestFlag
            )
        }

        composable(Screen.Transactions.route) {
            TransactionsScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToAddTransaction = { navController.navigate(Screen.AddTransaction.route) },
                onTransactionClick = { transactionId ->
                    navController.navigate(Screen.EditTransaction.createRoute(transactionId))
                },
                onNavigateToBankAccounts = { navController.navigate(Screen.BankAccounts.route) },
                initialTab = "transactions"
            )
        }

        composable(
            route = Screen.Transactions.routeWithArgs,
            arguments = listOf(
                androidx.navigation.navArgument("tab") {
                    defaultValue = "transactions"
                    type = androidx.navigation.NavType.StringType
                }
            )
        ) { backStackEntry ->
            val tab = backStackEntry.arguments?.getString("tab") ?: "transactions"
            TransactionsScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToAddTransaction = { navController.navigate(Screen.AddTransaction.route) },
                onTransactionClick = { transactionId ->
                    navController.navigate(Screen.EditTransaction.createRoute(transactionId))
                },
                onNavigateToBankAccounts = { navController.navigate(Screen.BankAccounts.route) },
                initialTab = tab
            )
        }

        composable(Screen.AddTransaction.route) {
            AddEditTransactionScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(route = Screen.EditTransaction.route) { backStackEntry ->
            val transactionId = backStackEntry.arguments?.getString("transactionId") ?: ""
            AddEditTransactionScreen(
                transactionId = transactionId,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Screen.Categories.route) {
            CategoriesScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Screen.Profile.route) {
            ProfileScreen(
                onNavigateToLogin = {
                    navController.navigate(Screen.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onNavigateToBudgets = { navController.navigate(Screen.Budgets.route) },
                onNavigateToFinancialDna = { navController.navigate(Screen.FinancialDna.route) },
                onNavigateToOnboarding = { navController.navigate(Screen.Onboarding.route) },
                onNavigateToBankAccounts = { navController.navigate(Screen.BankAccounts.route) },
                onNavigateToBankSandbox = { navController.navigate(Screen.BankSandbox.createRoute()) }
            )
        }

        composable(Screen.BankAccounts.route) {
            BankAccountsScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToDetail = { bankId ->
                    navController.navigate(Screen.BankDetail.createRoute(bankId))
                },
                onNavigateToSyncSettings = {
                    navController.navigate(Screen.BankSyncSettings.route)
                },
                onNavigateToSandbox = { bankId ->
                    navController.navigate(Screen.BankSandbox.createRoute(bankId))
                }
            )
        }

        composable(Screen.BankSyncSettings.route) {
            BankSyncSettingsScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToSandbox = { navController.navigate(Screen.BankSandbox.createRoute()) }
            )
        }

        composable(
            route = Screen.BankDetail.routeWithArgs,
            arguments = listOf(
                androidx.navigation.navArgument("bankAccountId") {
                    type = androidx.navigation.NavType.StringType
                },
                androidx.navigation.navArgument("confirmChangeId") {
                    defaultValue = ""
                    type = androidx.navigation.NavType.StringType
                }
            )
        ) { backStackEntry ->
            val bankAccountId = backStackEntry.arguments?.getString("bankAccountId") ?: ""
            val confirmChangeId = backStackEntry.arguments?.getString("confirmChangeId") ?: ""
            BankDetailScreen(
                bankAccountId = bankAccountId,
                initialConfirmChangeId = confirmChangeId,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToSandbox = { id ->
                    navController.navigate(Screen.BankSandbox.createRoute(id))
                },
                onNavigateToEditTransaction = { txId ->
                    navController.navigate(Screen.EditTransaction.createRoute(txId))
                }
            )
        }

        composable(
            route = Screen.BankSandbox.routeWithArgs,
            arguments = listOf(
                androidx.navigation.navArgument("bankAccountId") {
                    defaultValue = ""
                    type = androidx.navigation.NavType.StringType
                }
            )
        ) { backStackEntry ->
            val bankAccountId = backStackEntry.arguments?.getString("bankAccountId") ?: ""
            BankSandboxScreen(
                initialAccountId = bankAccountId,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Screen.FinancialDna.route) {
            FinancialDNAScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToAddTransaction = { navController.navigate(Screen.AddTransaction.route) }
            )
        }

        composable(Screen.Notifications.route) {
            NotificationsScreen(
                onNavigateBack = { navController.popBackStack() },
                onNotificationTargetClick = { target ->
                    if (target == NotificationHelper.NAV_WEEKLY_DIGEST ||
                        target == NudgeActionTarget.OPEN_WEEKLY_DIGEST.name
                    ) {
                        navController.popBackStack()
                    } else {
                        navigateForAppNotificationTarget(navController, target)
                    }
                }
            )
        }

        composable(Screen.RecurringTransactions.route) {
            val recurringViewModel: com.example.moneymanager.ui.viewmodel.RecurringViewModel = hiltViewModel()
            com.example.moneymanager.ui.screens.recurring.RecurringTransactionsScreen(
                viewModel = recurringViewModel,
                onBackClick = { navController.popBackStack() }
            )
        }

        composable(Screen.Statistics.route) {
            StatisticsScreen(
                onNavigateBack = {navController.popBackStack()}
            )
        }

        composable(Screen.Budgets.route) {
            BudgetScreen()
        }
        composable(Screen.Chat.route) {
            // 1. Lấy instance của ChatViewModel thông qua Hilt
            val chatViewModel: ChatViewModel = hiltViewModel()

            ChatScreen(
                // 2. Truyền viewModel vào
               viewModel = chatViewModel,
                // 3. Đổi tên tham số 'onNavigateBack' thành 'onClose' để khớp với định nghĩa của ChatScreen
                onClose = { navController.popBackStack() }
            )
        }
    }
}

fun navigateForAppNotificationTarget(
    navController: NavHostController,
    target: String
) {
    when {
        target == NotificationHelper.NAV_BUDGETS || target == NudgeActionTarget.OPEN_BUDGETS.name ->
            navController.navigate(Screen.Budgets.route)

        target == NotificationHelper.NAV_RECURRING ->
            navController.navigate(Screen.Transactions.createRoute("recurring"))

        target == NudgeActionTarget.OPEN_CHAT.name ||
            target == com.example.moneymanager.widget.MoneyManagerWidgetProvider.NAV_CHAT ->
            navController.navigate(Screen.Chat.route)

        target == NudgeActionTarget.ADD_TRANSACTION.name ||
            target == com.example.moneymanager.widget.MoneyManagerWidgetProvider.NAV_ADD_TRANSACTION ->
            navController.navigate(Screen.AddTransaction.route)

        target.startsWith(NotificationHelper.NAV_EDIT_TRANSACTION_PREFIX) -> {
            val txId = target.removePrefix(NotificationHelper.NAV_EDIT_TRANSACTION_PREFIX)
            if (txId.isNotBlank()) {
                navController.navigate(Screen.EditTransaction.createRoute(txId))
            }
        }

        target.startsWith(NotificationHelper.NAV_BANK_DETAIL_CONFIRM_PREFIX) -> {
            val payload = target.removePrefix(NotificationHelper.NAV_BANK_DETAIL_CONFIRM_PREFIX)
            val parts = payload.split("|", limit = 2)
            val bankId = parts.getOrNull(0).orEmpty()
            val changeId = parts.getOrNull(1).orEmpty()
            if (bankId.isNotBlank()) {
                navController.navigate(Screen.BankDetail.createRoute(bankId, changeId))
            }
        }

        target.startsWith(NotificationHelper.NAV_BANK_DETAIL_PREFIX) -> {
            val bankId = target.removePrefix(NotificationHelper.NAV_BANK_DETAIL_PREFIX)
            if (bankId.isNotBlank()) {
                navController.navigate(Screen.BankDetail.createRoute(bankId))
            }
        }
    }
}