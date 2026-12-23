package com.example.moneymanager.ui.navigation

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.navArgument
import com.example.moneymanager.R
import com.example.moneymanager.ui.components.BottomNavTab
import com.example.moneymanager.ui.components.FloatingNavBar
import com.example.moneymanager.ui.components.QuickActionOption
import com.example.moneymanager.ui.components.QuickActionRadialOverlay
import com.example.moneymanager.ui.components.resolveQuickActionOption
import com.example.moneymanager.ui.screens.auth.AuthScreen
import com.example.moneymanager.ui.screens.bank.BankAccountsScreen
import com.example.moneymanager.ui.screens.bank.BankDetailScreen
import com.example.moneymanager.ui.screens.bank.BankSandboxScreen
import com.example.moneymanager.ui.screens.bank.BankSyncSettingsScreen
import com.example.moneymanager.ui.screens.budget.BudgetScreen
import com.example.moneymanager.ui.screens.category.CategoriesScreen
import com.example.moneymanager.ui.screens.chat.ChatScreen
import com.example.moneymanager.ui.screens.dashboard.DashboardScreen
import com.example.moneymanager.ui.screens.dna.FinancialDNAScreen
import com.example.moneymanager.ui.screens.notification.NotificationsScreen
import com.example.moneymanager.ui.screens.onboarding.OnboardingScreen
import com.example.moneymanager.ui.screens.profile.ProfileScreen
import com.example.moneymanager.ui.screens.recurring.RecurringTransactionsScreen
import com.example.moneymanager.ui.screens.statistics.StatisticsScreen
import com.example.moneymanager.ui.screens.transaction.AddEditTransactionScreen
import com.example.moneymanager.ui.screens.transaction.TransactionsScreen
import com.example.moneymanager.ui.screens.transaction.components.ReceiptLaunchMode
import com.example.moneymanager.ui.screens.transaction.components.ReceiptScanBottomSheet
import com.example.moneymanager.ui.screens.transaction.components.VoiceTransactionBottomSheet
import com.example.moneymanager.ui.viewmodel.AuthViewModel
import com.example.moneymanager.ui.viewmodel.ChatViewModel
import com.example.moneymanager.ui.viewmodel.RecurringViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainContainer(
    navController: NavHostController,
    authViewModel: AuthViewModel = hiltViewModel(),
    openWeeklyDigestOnStart: Boolean = false,
    onConsumeWeeklyDigestFlag: () -> Unit = {},
    launchQuickAction: String? = null,
    onConsumeQuickAction: () -> Unit = {}
) {
    val isAuthenticated by authViewModel.isAuthenticated.collectAsState(initial = false)
    val currentLanguage by authViewModel.currentLanguage.collectAsState(initial = "vi")
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val scope = rememberCoroutineScope()
    val mainSnackbarHostState = remember { SnackbarHostState() }
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val deadzonePx = with(density) { 36.dp.toPx() }
    val cancelDownThresholdPx = with(density) { 48.dp.toPx() }

    // Trạng thái cho Radial Menu 4 section khi nhấn giữ nút +
    var isRadialMenuOpen by remember { mutableStateOf(false) }
    var addButtonCenterInRoot by remember { mutableStateOf(Offset.Zero) }
    var selectedQuickAction by remember { mutableStateOf<QuickActionOption?>(null) }

    // Trạng thái mở BottomSheet cho Scan / Image / Voice
    var receiptLaunchMode by remember { mutableStateOf<ReceiptLaunchMode?>(null) }
    var showVoiceSheet by remember { mutableStateOf(false) }

    // Mở nhanh chụp bill / giọng nói khi bấm từ Widget
    LaunchedEffect(launchQuickAction) {
        when (launchQuickAction) {
            com.example.moneymanager.widget.MoneyManagerWidgetProvider.NAV_SCAN_RECEIPT -> {
                receiptLaunchMode = ReceiptLaunchMode.CAMERA
                onConsumeQuickAction()
            }
            com.example.moneymanager.widget.MoneyManagerWidgetProvider.NAV_VOICE_ADD -> {
                showVoiceSheet = true
                onConsumeQuickAction()
            }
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
    val shouldShowBottomBar = isAuthenticated && (
            currentRoute in topLevelRoutes || currentRoute?.startsWith("transactions_screen") == true
            )

    val selectedTab = when {
        currentRoute == Screen.Dashboard.route -> BottomNavTab.HOME
        currentRoute == Screen.Transactions.route ||
                currentRoute?.startsWith("transactions_screen") == true -> BottomNavTab.TRANSACTIONS
        currentRoute == Screen.Budgets.route -> BottomNavTab.BUDGETS
        currentRoute == Screen.Profile.route -> BottomNavTab.PROFILE
        else -> BottomNavTab.HOME
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            snackbarHost = { SnackbarHost(mainSnackbarHostState) },
            bottomBar = {
                if (shouldShowBottomBar) {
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
                            navController.navigate(Screen.AddTransaction.route)
                        },
                        isRadialMenuOpen = isRadialMenuOpen,
                        onAddCenterPositioned = { center ->
                            addButtonCenterInRoot = center
                        },
                        onAddLongPressStart = {
                            selectedQuickAction = null
                            isRadialMenuOpen = true
                        },
                        onAddDragOffsetChanged = { dragOffset ->
                            val hovered = resolveQuickActionOption(
                                dragOffset = dragOffset,
                                deadzonePx = deadzonePx,
                                cancelDownThresholdPx = cancelDownThresholdPx
                            )
                            if (hovered != selectedQuickAction) {
                                selectedQuickAction = hovered
                                if (hovered != null) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        },
                        onAddDragRelease = {
                            val chosen = selectedQuickAction
                            isRadialMenuOpen = false
                            selectedQuickAction = null
                            when (chosen) {
                                QuickActionOption.MANUAL ->
                                    navController.navigate(Screen.AddTransaction.route)
                                QuickActionOption.SCAN ->
                                    receiptLaunchMode = ReceiptLaunchMode.CAMERA
                                QuickActionOption.IMAGE ->
                                    receiptLaunchMode = ReceiptLaunchMode.GALLERY
                                QuickActionOption.VOICE ->
                                    showVoiceSheet = true
                                null -> Unit
                            }
                        },
                        onAddDragCancel = {
                            isRadialMenuOpen = false
                            selectedQuickAction = null
                        }
                    )
                }
            }
        ) { paddingValues ->
            NavGraph(
                navController = navController,
                authViewModel = authViewModel,
                openWeeklyDigestOnStart = openWeeklyDigestOnStart,
                onConsumeWeeklyDigestFlag = onConsumeWeeklyDigestFlag,
                modifier = Modifier.padding(if (shouldShowBottomBar) paddingValues else PaddingValues(0.dp))
            )
        }

        // Lớp phủ 4 section hình quạt nổi trên toàn màn hình
        QuickActionRadialOverlay(
            isOpen = isRadialMenuOpen,
            anchorCenter = addButtonCenterInRoot,
            selectedOption = selectedQuickAction
        )

        // BottomSheet cho Scan (Camera) & Image (Gallery)
        val activeReceiptMode = receiptLaunchMode
        if (activeReceiptMode != null) {
            val savedMsg = stringResource(R.string.receipt_saved_success)
            ReceiptScanBottomSheet(
                autoLaunchMode = activeReceiptMode,
                onDismiss = { receiptLaunchMode = null },
                onSavedImmediately = {
                    scope.launch { mainSnackbarHostState.showSnackbar(savedMsg) }
                }
            )
        }

        // BottomSheet cho Giọng nói (Voice)
        if (showVoiceSheet) {
            val voiceSavedMsg = stringResource(R.string.voice_saved_success)
            VoiceTransactionBottomSheet(
                languageCode = currentLanguage,
                autoStartListening = true,
                onDismiss = { showVoiceSheet = false },
                onSaved = {
                    scope.launch { mainSnackbarHostState.showSnackbar(voiceSavedMsg) }
                }
            )
        }
    }
}

@SuppressLint("NewApi")
@Composable
fun NavGraph(
    navController: NavHostController,
    authViewModel: AuthViewModel = hiltViewModel(),
    openWeeklyDigestOnStart: Boolean = false,
    onConsumeWeeklyDigestFlag: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isAuthenticated by authViewModel.isAuthenticated.collectAsState(initial = false)
    val hasCompletedOnboarding by authViewModel.hasCompletedOnboarding.collectAsState(initial = false)
    val authState by authViewModel.authState.collectAsState()

    // Handle auth state changes safely in LaunchedEffect
    LaunchedEffect(authState) {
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

    // When authentication status resolves, navigate away from login if needed
    LaunchedEffect(isAuthenticated) {
        if (isAuthenticated) {
            val current = navController.currentDestination?.route
            if (current == Screen.Login.route || current == null) {
                val destination = if (!hasCompletedOnboarding) Screen.Onboarding.route else Screen.Dashboard.route
                navController.navigate(destination) {
                    popUpTo(Screen.Login.route) { inclusive = true }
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
                onNavigateToStatistics = { navController.navigate(Screen.Statistics.route) },
                onNavigateToBudgets = { navController.navigate(Screen.Budgets.route) },
                onNavigateToChat = { navController.navigate(Screen.Chat.route) },
                onNavigateToFinancialDna = { navController.navigate(Screen.FinancialDna.route) },
                onNavigateToBankAccounts = { navController.navigate(Screen.BankAccounts.route) },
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
                navArgument("tab") {
                    defaultValue = "transactions"
                    type = NavType.StringType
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
            route = Screen.BankDetail.route,
            arguments = listOf(
                navArgument("bankAccountId") {
                    type = NavType.StringType
                }
            )
        ) { backStackEntry ->
            val bankAccountId = backStackEntry.arguments?.getString("bankAccountId") ?: ""
            BankDetailScreen(
                bankAccountId = bankAccountId,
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
                navArgument("bankAccountId") {
                    defaultValue = ""
                    type = NavType.StringType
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

        composable(Screen.RecurringTransactions.route) {
            val recurringViewModel: RecurringViewModel = hiltViewModel()
            RecurringTransactionsScreen(
                viewModel = recurringViewModel,
                onBackClick = { navController.popBackStack() }
            )
        }

        composable(Screen.Statistics.route) {
            StatisticsScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Screen.Budgets.route) {
            BudgetScreen()
        }

        composable(Screen.Chat.route) {
            val chatViewModel: ChatViewModel = hiltViewModel()
            ChatScreen(
                viewModel = chatViewModel,
                onClose = { navController.popBackStack() }
            )
        }

        composable(Screen.Notifications.route) {
            NotificationsScreen(
                onNavigateBack = { navController.popBackStack() },
                onNotificationTargetClick = { target ->
                    if (target.isNotBlank()) {
                        navController.navigate(target)
                    }
                }
            )
        }
    }
}