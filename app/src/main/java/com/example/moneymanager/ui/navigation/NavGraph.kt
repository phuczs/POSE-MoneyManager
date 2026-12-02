package com.example.moneymanager.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.NavGraph.Companion.findStartDestination
import com.example.moneymanager.ui.components.AddTransactionMethodSheet
import com.example.moneymanager.ui.screens.auth.AuthScreen
import com.example.moneymanager.ui.screens.bank.BankAccountsScreen
import com.example.moneymanager.ui.screens.bank.BankDetailScreen
import com.example.moneymanager.ui.screens.bank.BankSandboxScreen
import com.example.moneymanager.ui.screens.bank.BankSyncSettingsScreen
import com.example.moneymanager.ui.screens.budget.BudgetScreen
import com.example.moneymanager.ui.screens.category.CategoriesScreen
import com.example.moneymanager.ui.screens.dashboard.DashboardScreen
import com.example.moneymanager.ui.screens.dna.FinancialDNAScreen
import com.example.moneymanager.ui.screens.onboarding.OnboardingScreen
import com.example.moneymanager.ui.screens.profile.ProfileScreen
import com.example.moneymanager.ui.screens.statistics.StatisticsScreen
import com.example.moneymanager.ui.screens.transaction.AddEditTransactionScreen
import com.example.moneymanager.ui.screens.transaction.TransactionsScreen
import com.example.moneymanager.ui.theme.MediumGreen
import com.example.moneymanager.ui.theme.TextGray
import com.example.moneymanager.ui.viewmodel.AuthViewModel
import com.example.moneymanager.ui.screens.chat.ChatScreen
import com.example.moneymanager.ui.viewmodel.ChatViewModel // Đảm bảo đã import ViewModel này
import com.example.moneymanager.ui.viewmodel.TransactionViewModel
import androidx.compose.ui.res.stringResource
import com.example.moneymanager.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainContainer(
    navController: NavHostController,
    authViewModel: AuthViewModel = hiltViewModel(),
    transactionViewModel: TransactionViewModel = hiltViewModel(),
    openWeeklyDigestOnStart: Boolean = false,
    onConsumeWeeklyDigestFlag: () -> Unit = {}
) {
    val isAuthenticated by authViewModel.isAuthenticated.collectAsState(initial = false)
    val currentLanguage by authViewModel.currentLanguage.collectAsState()
    val quickAddState by transactionViewModel.quickAddState.collectAsState()
    val habitualSuggestion by transactionViewModel.habitualSuggestion.collectAsState()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    var showAddMethodSheet by remember { mutableStateOf(false) }
    var quickAddText by remember { mutableStateOf("") }
    var quickAddError by remember { mutableStateOf<String?>(null) }
    val mainSnackbarHostState = remember { SnackbarHostState() }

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
        snackbarHost = { SnackbarHost(mainSnackbarHostState) },
        bottomBar = {
            if (shouldShowBottomBar) {
                NavigationBar(
                    containerColor = Color.White,
                    tonalElevation = 8.dp,
                    modifier = Modifier.height(80.dp)
                ) {
                    // 1. Dashboard
                    NavBarItem(
                        selected = currentRoute == Screen.Dashboard.route,
                        onClick = {
                            navController.navigate(Screen.Dashboard.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = Icons.Default.Home,
                        label = stringResource(R.string.nav_home)
                    )

                    // 2. Transactions
                    NavBarItem(
                        selected = currentRoute == Screen.Transactions.route || currentRoute?.startsWith("transactions_screen") == true,
                        onClick = {
                            navController.navigate(Screen.Transactions.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = Icons.Default.History,
                        label = stringResource(R.string.nav_transactions)
                    )

                    // 3. VIVID ADD BUTTON (Center): Opens Add Method Chooser (Quick Add / Manual)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .shadow(8.dp, CircleShape)
                                .clip(CircleShape)
                                .background(MediumGreen)
                                .clickable {
                                    quickAddError = null
                                    showAddMethodSheet = true
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = stringResource(R.string.add_transaction),
                                tint = Color.White,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }

                    // 4. Budgets
                    NavBarItem(
                        selected = currentRoute == Screen.Budgets.route,
                        onClick = {
                            navController.navigate(Screen.Budgets.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = Icons.Default.PieChart,
                        label = stringResource(R.string.nav_budgets)
                    )

                    // 5. Profile
                    NavBarItem(
                        selected = currentRoute == Screen.Profile.route,
                        onClick = {
                            navController.navigate(Screen.Profile.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = Icons.Default.Person,
                        label = stringResource(R.string.nav_profile)
                    )
                }
            }
        }
    ) { paddingValues ->
        NavGraph(
            navController = navController,
            authViewModel = authViewModel,
            openWeeklyDigestOnStart = openWeeklyDigestOnStart,
            onConsumeWeeklyDigestFlag = onConsumeWeeklyDigestFlag,
            modifier = Modifier.padding(if (shouldShowBottomBar) paddingValues else androidx.compose.foundation.layout.PaddingValues(0.dp))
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
fun RowScope.NavBarItem(
    selected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector,
    label: String
) {
    NavigationBarItem(
        selected = selected,
        onClick = onClick,
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(24.dp)
            )
        },
        label = {
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            )
        },
        colors = NavigationBarItemDefaults.colors(
            selectedIconColor = MediumGreen,
            selectedTextColor = MediumGreen,
            indicatorColor = MediumGreen.copy(alpha = 0.1f), // Subtle pill background
            unselectedIconColor = TextGray,
            unselectedTextColor = TextGray
        )
    )
}

@Composable
fun NavGraph(
    navController: NavHostController,
    authViewModel: AuthViewModel = hiltViewModel(),
    openWeeklyDigestOnStart: Boolean = false,
    onConsumeWeeklyDigestFlag: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isAuthenticated by authViewModel.isAuthenticated.collectAsState(initial = false)
    val hasCompletedOnboarding by authViewModel.hasCompletedOnboarding.collectAsState(initial = authViewModel.hasCompletedOnboarding.value)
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

    // When authentication status resolves, navigate away from login if needed
    androidx.compose.runtime.LaunchedEffect(isAuthenticated) {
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
                onNavigateToStatistics = { navController.navigate(Screen.Statistics.route)},
                onNavigateToBudgets = { navController.navigate(Screen.Budgets.route) },
                onNavigateToChat = { navController.navigate(Screen.Chat.route) },
                onNavigateToFinancialDna = { navController.navigate(Screen.FinancialDna.route) },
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
            route = Screen.BankDetail.route,
            arguments = listOf(
                androidx.navigation.navArgument("bankAccountId") {
                    type = androidx.navigation.NavType.StringType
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