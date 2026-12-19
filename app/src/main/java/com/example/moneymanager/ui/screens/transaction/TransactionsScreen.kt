package com.example.moneymanager.ui.screens.transaction

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import kotlin.math.abs
import com.example.moneymanager.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import com.example.moneymanager.data.model.Transaction
import com.example.moneymanager.domain.model.AnomalySeverity
import com.example.moneymanager.domain.model.Category
import com.example.moneymanager.domain.model.RecurringFrequency
import com.example.moneymanager.domain.model.RecurringTransaction
import com.example.moneymanager.domain.model.TransactionAnomaly
import com.example.moneymanager.ui.screens.transaction.components.AnomalyAlertBanner
import com.example.moneymanager.ui.screens.transaction.components.AnomalyBadgePill
import com.example.moneymanager.ui.screens.transaction.components.AnomalyReviewBottomSheet
import com.example.moneymanager.ui.screens.transaction.components.AnomalyReviewDialog
import com.example.moneymanager.ui.screens.transaction.components.ReceiptScanBottomSheet
import com.example.moneymanager.ui.theme.MediumGreen
import com.example.moneymanager.ui.theme.MoneyTheme
import com.example.moneymanager.ui.components.SyncStatusIndicator
import com.example.moneymanager.ui.components.resolveTransactionIcon
import com.example.moneymanager.ui.viewmodel.BankAccountViewModel
import com.example.moneymanager.ui.viewmodel.BankUiState
import com.example.moneymanager.ui.viewmodel.TransactionViewModel
import com.example.moneymanager.ui.viewmodel.AuthViewModel
import com.example.moneymanager.ui.viewmodel.CategoryViewModel
import com.example.moneymanager.ui.viewmodel.RecurringUiState
import com.example.moneymanager.ui.viewmodel.RecurringViewModel
import com.example.moneymanager.util.toCurrencyString
import com.example.moneymanager.util.toDate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

@RequiresApi(Build.VERSION_CODES.O)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToAddTransaction: () -> Unit,
    onTransactionClick: (String) -> Unit,
    onNavigateToBankAccounts: () -> Unit = {},
    initialTab: String = "transactions",
    authViewModel: AuthViewModel = hiltViewModel(),
    transactionViewModel: TransactionViewModel = hiltViewModel(),
    categoryViewModel: CategoryViewModel = hiltViewModel(),
    recurringViewModel: RecurringViewModel = hiltViewModel(),
    bankAccountViewModel: BankAccountViewModel = hiltViewModel()
) {
    val scope = rememberCoroutineScope()
    var selectedMainTab by remember(initialTab) { mutableStateOf(initialTab) }
    val transactionsState by transactionViewModel.transactionsState.collectAsState()
    val syncState by transactionViewModel.syncState.collectAsState()
    val categoriesState by categoryViewModel.categoriesState.collectAsState()
    val isSelectionMode by transactionViewModel.isSelectionMode.collectAsState()
    val selectedTransactionIds by transactionViewModel.selectedTransactionIds.collectAsState()
    val searchQuery by transactionViewModel.searchQuery.collectAsState()
    val searchFilterState by transactionViewModel.searchFilterState.collectAsState()
    val anomalies by transactionViewModel.anomalies.collectAsStateWithLifecycle()
    val bankUiState by bankAccountViewModel.uiState.collectAsStateWithLifecycle()
    val pendingBankCount = (bankUiState as? BankUiState.Success)?.pendingReviewCount ?: 0
    val snackbarHostState = remember { SnackbarHostState() }

    // Anomaly Detective UI state
    var selectedAnomalyTx by remember { mutableStateOf<Pair<Transaction, TransactionAnomaly>?>(null) }
    var showAnomalySheet by remember { mutableStateOf(false) }

    // Recurring state
    val recurringUiState by recurringViewModel.uiState.collectAsStateWithLifecycle()
    var showAddEditRecurringSheet by remember { mutableStateOf(false) }
    var recurringToEdit by remember { mutableStateOf<RecurringTransaction?>(null) }
    var recurringToDelete by remember { mutableStateOf<RecurringTransaction?>(null) }
    var recurringTypeFilter by remember { mutableStateOf("all") }

    // Paging 3 — collect the paged stream
    val pagedTransactions: LazyPagingItems<Transaction> = transactionViewModel.pagedTransactions.collectAsLazyPagingItems()

    val allCategories = (categoriesState as? CategoryViewModel.CategoriesState.Success)?.categories ?: emptyList()

    var showDeleteDialog by remember { mutableStateOf(false) }
    var isSearchActive by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var showReceiptScanner by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current

    // Filter states
    var selectedTypeFilter by remember { mutableStateOf("all") } // all, income, expense
    var isMonthFilterExpanded by remember { mutableStateOf(false) }
    val currentLanguage by authViewModel.currentLanguage.collectAsState(initial = "vi")
    val currencyCode = if (currentLanguage == "vi") "VND" else "USD"

    val months = listOf(
        stringResource(R.string.all_time),
        stringResource(R.string.january), stringResource(R.string.february), stringResource(R.string.march), stringResource(R.string.april), stringResource(R.string.may), stringResource(R.string.june),
        stringResource(R.string.july), stringResource(R.string.august), stringResource(R.string.september), stringResource(R.string.october), stringResource(R.string.november), stringResource(R.string.december)
    )
    var selectedMonthFilter by remember { mutableStateOf(months[0]) }

    // Load initial data
    LaunchedEffect(Unit) {
        transactionViewModel.loadAllTransactions()
    }

    // Apply Paging 3 filter whenever type or month selection changes
    LaunchedEffect(selectedTypeFilter, selectedMonthFilter) {
        val monthIndex = months.indexOf(selectedMonthFilter).takeIf { it > 0 }
        val currentYear = if (monthIndex != null) java.time.Year.now().value else null
        transactionViewModel.setPagedFilter(
            type = if (selectedTypeFilter != "all") selectedTypeFilter else null,
            month = monthIndex,
            year = currentYear
        )
        // Also keep the old search-compatible cache in sync
        when {
            selectedTypeFilter != "all" && selectedMonthFilter != months[0] -> {
                if (monthIndex != null) {
                    transactionViewModel.loadTransactionsByTypeAndMonth(selectedTypeFilter,
                        java.time.YearMonth.of(currentYear!!, monthIndex))
                }
            }
            selectedTypeFilter != "all" -> transactionViewModel.loadTransactionsByType(selectedTypeFilter)
            selectedMonthFilter != months[0] -> {
                if (monthIndex != null) {
                    transactionViewModel.loadTransactionsByMonth(
                        java.time.YearMonth.of(java.time.Year.now().value, monthIndex))
                }
            }
            else -> transactionViewModel.loadAllTransactions()
        }
    }

    val stitch = rememberLedgerStitchColors()

    Scaffold(
        topBar = {
            when {
                selectedMainTab == "transactions" && isSelectionMode -> {
                    SelectionTopAppBar(
                        selectedCount = selectedTransactionIds.size,
                        totalCount = (transactionsState as? TransactionViewModel.TransactionsState.Success)?.transactions?.size ?: 0,
                        stitch = stitch,
                        onClose = { transactionViewModel.toggleSelectionMode() },
                        onSelectAll = {
                            if (transactionsState is TransactionViewModel.TransactionsState.Success) {
                                val transactions = (transactionsState as TransactionViewModel.TransactionsState.Success).transactions
                                if (selectedTransactionIds.size == transactions.size) transactionViewModel.clearSelection()
                                else transactionViewModel.selectAllTransaction(transactions)
                            }
                        },
                        onDeleteSelected = {
                            if (selectedTransactionIds.isNotEmpty()) {
                                showDeleteDialog = true
                            }
                        }
                    )
                }
                selectedMainTab == "transactions" && isSearchActive -> {
                    SearchTopAppBar(
                        query = searchQuery,
                        onQueryChange = { transactionViewModel.onSearchQueryChanged(it) },
                        onClose = {
                            isSearchActive = false
                            transactionViewModel.onSearchQueryChanged("")
                        },
                        isFilterActive = searchFilterState.isActive,
                        onFilterClick = { showFilterSheet = true },
                        stitch = stitch
                    )
                }
                else -> {
                    var showOverflowMenu by remember { mutableStateOf(false) }
                    StitchTransactionsHeader(
                        title = if (selectedMainTab == "recurring") {
                            stringResource(R.string.recurring_transactions)
                        } else {
                            stringResource(R.string.transactions)
                        },
                        syncState = syncState,
                        pendingBankCount = pendingBankCount,
                        isFilterActive = searchFilterState.isActive,
                        isRecurringTab = selectedMainTab == "recurring",
                        stitch = stitch,
                        showOverflowMenu = showOverflowMenu,
                        onDismissOverflow = { showOverflowMenu = false },
                        onOpenOverflow = { showOverflowMenu = true },
                        onNavigateBack = onNavigateBack,
                        onTriggerSync = { transactionViewModel.triggerSync() },
                        onNavigateToBankAccounts = onNavigateToBankAccounts,
                        onOpenFilter = { showFilterSheet = true },
                        onOpenSearch = {
                            showOverflowMenu = false
                            isSearchActive = true
                        },
                        onToggleSelectionMode = {
                            showOverflowMenu = false
                            transactionViewModel.toggleSelectionMode()
                        },
                        onOpenExport = {
                            showOverflowMenu = false
                            showExportSheet = true
                        },
                        onProcessDueRecurring = {
                            showOverflowMenu = false
                            recurringViewModel.processDueItems()
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    if (currentLanguage == "vi") "Đã kiểm tra và xử lý các giao dịch định kỳ đến hạn"
                                    else "Checked and processed due recurring transactions"
                                )
                            }
                        },
                        onAddRecurring = {
                            showOverflowMenu = false
                            recurringToEdit = null
                            showAddEditRecurringSheet = true
                        }
                    )
                }
            }
        },
        floatingActionButton = {
            if (selectedMainTab == "transactions" && !isSelectionMode) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SmallFloatingActionButton(
                        onClick = { showReceiptScanner = true },
                        containerColor = stitch.successContainer,
                        contentColor = stitch.primary,
                        shape = CircleShape
                    ) {
                        Icon(
                            imageVector = Icons.Default.DocumentScanner,
                            contentDescription = stringResource(R.string.receipt_scan_bill_tooltip)
                        )
                    }
                    FloatingActionButton(
                        onClick = onNavigateToAddTransaction,
                        containerColor = stitch.primary,
                        contentColor = stitch.onPrimary,
                        shape = CircleShape
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add Transaction")
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = stitch.screenSurface
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 800.dp)
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
            ) {
                // Segmented Tab Switcher (Transactions vs Recurring)
                if (!isSearchActive && !searchFilterState.isActive && !isSelectionMode) {
                    SegmentedTabSelector(
                        selectedTab = selectedMainTab,
                        onTabSelected = { selectedMainTab = it },
                        stitch = stitch
                    )
                }

                if (selectedMainTab == "transactions") {
                    // Filters (Hide basic filters if search or advanced filter is active)
                    if (!isSearchActive && !searchFilterState.isActive) {
                        Spacer(modifier = Modifier.height(6.dp))
                        TransactionFilters(
                            selectedType = selectedTypeFilter,
                            onTypeSelected = { selectedTypeFilter = it },
                            selectedMonth = selectedMonthFilter,
                            onMonthSelected = { selectedMonthFilter = it },
                            months = months,
                            stitch = stitch
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    } else if (searchFilterState.isActive) {
                        // Active filter banner
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.filter_transactions) + " (Active)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = stitch.primary
                            )
                            TextButton(onClick = { transactionViewModel.clearAdvancedFilter() }) {
                                Text(stringResource(R.string.filter_reset), fontSize = 12.sp, color = stitch.error)
                            }
                        }
                    }

                    // Bank Balance Pending Review Banner
                    if (pendingBankCount > 0 && !isSelectionMode && !isSearchActive) {
                        val isDark = MoneyTheme.colors.isDark
                        Surface(
                            onClick = onNavigateToBankAccounts,
                            shape = RoundedCornerShape(16.dp),
                            color = MoneyTheme.colors.warningContainer,
                            border = BorderStroke(1.dp, if (isDark) Color(0xFF664B1C) else Color(0xFFFFD54F)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AccountBalance,
                                        contentDescription = null,
                                        tint = MoneyTheme.colors.warningColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.bank_pending_banner, pendingBankCount),
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            color = stitch.onSurface
                                        )
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.bank_pending_banner_cta),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = stitch.primary
                                    )
                                )
                            }
                        }
                    }

                    // Phase 5.2: Anomaly Detective protective banner
                    if (anomalies.isNotEmpty() && !isSelectionMode && !isSearchActive) {
                        val highestSeverity = anomalies.values.maxByOrNull { it.severity.rank }?.severity
                            ?: AnomalySeverity.MEDIUM
                        AnomalyAlertBanner(
                            anomaliesCount = anomalies.size,
                            highestSeverity = highestSeverity,
                            onReviewClick = { showAnomalySheet = true },
                            modifier = Modifier.padding(bottom = 10.dp)
                        )
                    }

                    // Paged transactions list — Room-backed, offline-first
                    when {
                        isSearchActive || searchFilterState.isActive -> {
                            // Search & advanced filter query results
                            when (transactionsState) {
                                is TransactionViewModel.TransactionsState.Loading -> {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = stitch.primary)
                                    }
                                }
                                is TransactionViewModel.TransactionsState.Error -> {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        Text(
                                            text = (transactionsState as TransactionViewModel.TransactionsState.Error).message,
                                            color = stitch.error,
                                            modifier = Modifier.align(Alignment.Center)
                                        )
                                    }
                                }
                                is TransactionViewModel.TransactionsState.Success -> {
                                    val transactions = (transactionsState as TransactionViewModel.TransactionsState.Success).transactions
                                    if (transactions.isEmpty()) {
                                        EmptyTransactionsPlaceholder(isSearchActive = true)
                                    } else {
                                        PagedTransactionList(
                                            transactions = transactions,
                                            allCategories = allCategories,
                                            anomalies = anomalies,
                                            languageCode = currentLanguage,
                                            isSelectionMode = isSelectionMode,
                                            selectedTransactionIds = selectedTransactionIds,
                                            currencyCode = currencyCode,
                                            stitch = stitch,
                                            onTransactionClick = onTransactionClick,
                                            onAnomalyClick = { tx, anomaly -> selectedAnomalyTx = tx to anomaly },
                                            transactionViewModel = transactionViewModel
                                        )
                                    }
                                }
                            }
                        }
                        else -> {
                            PagedTransactionListWithPaging(
                                pagedTransactions = pagedTransactions,
                                allCategories = allCategories,
                                anomalies = anomalies,
                                languageCode = currentLanguage,
                                isSelectionMode = isSelectionMode,
                                selectedTransactionIds = selectedTransactionIds,
                                currencyCode = currencyCode,
                                stitch = stitch,
                                onTransactionClick = onTransactionClick,
                                onAnomalyClick = { tx, anomaly -> selectedAnomalyTx = tx to anomaly },
                                transactionViewModel = transactionViewModel
                            )
                        }
                    }
                } else {
                    // RECURRING TRANSACTIONS CONTENT
                    RecurringTransactionsTabContent(
                        uiState = recurringUiState,
                        allCategories = allCategories,
                        currencyCode = currencyCode,
                        selectedTypeFilter = recurringTypeFilter,
                        onTypeFilterSelected = { recurringTypeFilter = it },
                        onToggleActive = { id, active -> recurringViewModel.toggleActive(id, active) },
                        onEdit = { item ->
                            recurringToEdit = item
                            showAddEditRecurringSheet = true
                        },
                        onDelete = { item ->
                            recurringToDelete = item
                        },
                        onAddNew = {
                            recurringToEdit = null
                            showAddEditRecurringSheet = true
                        },
                        onProcessDue = {
                            recurringViewModel.processDueItems()
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    if (currentLanguage == "vi") "Đã kiểm tra và xử lý các giao dịch định kỳ đến hạn"
                                    else "Checked and processed due recurring transactions"
                                )
                            }
                        },
                        stitch = stitch
                    )
                }
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            icon = { Icon(Icons.Default.Warning, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(stringResource(R.string.delete_transactions)) },
            text = { Text(stringResource(R.string.delete_confirmation_format, selectedTransactionIds.size)) },
            confirmButton = {
                Button(
                    onClick = {
                        transactionViewModel.deleteSelectedTransactions()
                        showDeleteDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { showDeleteDialog = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }

    if (showFilterSheet) {
        AdvancedFilterBottomSheet(
            filterState = searchFilterState,
            categories = allCategories,
            currencyCode = currencyCode,
            onApply = { type, category, min, max ->
                transactionViewModel.applyAdvancedFilter(
                    type = type,
                    category = category,
                    minAmount = min,
                    maxAmount = max
                )
            },
            onReset = {
                transactionViewModel.clearAdvancedFilter()
            },
            onDismiss = { showFilterSheet = false }
        )
    }

    if (showExportSheet) {
        com.example.moneymanager.ui.components.ExportOptionsBottomSheet(
            onDismiss = { showExportSheet = false },
            onExport = { format, range ->
                showExportSheet = false
                transactionViewModel.exportTransactions(
                    context = context,
                    format = format,
                    range = range,
                    onError = { errorMsg ->
                        scope.launch {
                            snackbarHostState.showSnackbar("Xuất file thất bại: $errorMsg")
                        }
                    },
                    onFileReady = { uri, mimeType ->
                        android.widget.Toast.makeText(
                            context,
                            if (currentLanguage == "vi") "Đã lưu file vào thư mục Downloads!" else "File saved to Downloads folder!",
                            android.widget.Toast.LENGTH_LONG
                        ).show()

                        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = mimeType
                            putExtra(android.content.Intent.EXTRA_STREAM, uri)
                            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        try {
                            context.startActivity(android.content.Intent.createChooser(intent, "Share Export File"))
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }
                )
            }
        )
    }

    val markedLegitMsg = stringResource(R.string.anomaly_marked_legit)
    selectedAnomalyTx?.let { (tx, anomaly) ->
        AnomalyReviewDialog(
            transaction = tx,
            anomaly = anomaly,
            languageCode = currentLanguage,
            currencyCode = currencyCode,
            onDismiss = { selectedAnomalyTx = null },
            onMarkLegit = {
                transactionViewModel.dismissAnomaly(tx.id)
                selectedAnomalyTx = null
                scope.launch { snackbarHostState.showSnackbar(markedLegitMsg) }
            },
            onEdit = {
                selectedAnomalyTx = null
                onTransactionClick(tx.id)
            },
            onDelete = {
                transactionViewModel.deleteTransaction(tx.id)
                selectedAnomalyTx = null
            }
        )
    }

    if (showAnomalySheet) {
        val allLoadedTxs = (transactionsState as? TransactionViewModel.TransactionsState.Success)?.transactions
            ?: emptyList()
        val txLookup = remember(allLoadedTxs, pagedTransactions.itemCount) {
            val map = HashMap<String, Transaction>()
            allLoadedTxs.forEach { map[it.id] = it }
            for (i in 0 until pagedTransactions.itemCount) {
                pagedTransactions.peek(i)?.let { map[it.id] = it }
            }
            map
        }
        val flaggedItems = remember(anomalies, txLookup) {
            anomalies.values
                .sortedByDescending { it.severity.rank }
                .mapNotNull { anomaly -> txLookup[anomaly.transactionId]?.let { it to anomaly } }
        }
        if (flaggedItems.isEmpty()) {
            showAnomalySheet = false
        } else {
            AnomalyReviewBottomSheet(
                flaggedItems = flaggedItems,
                languageCode = currentLanguage,
                currencyCode = currencyCode,
                onDismiss = { showAnomalySheet = false },
                onMarkLegit = { id ->
                    transactionViewModel.dismissAnomaly(id)
                    scope.launch { snackbarHostState.showSnackbar(markedLegitMsg) }
                },
                onEdit = { id ->
                    showAnomalySheet = false
                    onTransactionClick(id)
                },
                onDelete = { id ->
                    transactionViewModel.deleteTransaction(id)
                }
            )
        }
    }

    if (recurringToDelete != null) {
        val item = recurringToDelete!!
        AlertDialog(
            onDismissRequest = { recurringToDelete = null },
            icon = { Icon(Icons.Default.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(stringResource(R.string.delete)) },
            text = { Text(stringResource(R.string.delete_recurring_confirm) + "\n\n\"${item.title}\"") },
            confirmButton = {
                Button(
                    onClick = {
                        recurringViewModel.deleteItem(item.id)
                        recurringToDelete = null
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                if (currentLanguage == "vi") "Đã xóa giao dịch định kỳ"
                                else "Deleted recurring transaction"
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { recurringToDelete = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showAddEditRecurringSheet) {
        AddEditRecurringBottomSheet(
            initialItem = recurringToEdit,
            allCategories = allCategories,
            currencyCode = currencyCode,
            onDismiss = {
                showAddEditRecurringSheet = false
                recurringToEdit = null
            },
            onSave = { id, title, amount, type, category, frequency, startDate, description ->
                recurringViewModel.saveRecurringTransaction(
                    id = id,
                    title = title,
                    amount = amount,
                    type = type,
                    category = category,
                    frequency = frequency,
                    startDate = startDate,
                    nextExecutionDate = recurringToEdit?.nextExecutionDate,
                    isActive = recurringToEdit?.isActive ?: true,
                    description = description
                )
                showAddEditRecurringSheet = false
                recurringToEdit = null
                scope.launch {
                    snackbarHostState.showSnackbar(
                        if (currentLanguage == "vi") "Đã lưu giao dịch định kỳ thành công"
                        else "Recurring transaction saved successfully"
                    )
                }
            }
        )
    }

    if (showReceiptScanner) {
        val receiptSavedMsg = stringResource(R.string.receipt_saved_success)
        ReceiptScanBottomSheet(
            onDismiss = { showReceiptScanner = false },
            onSavedImmediately = {
                transactionViewModel.loadAllTransactions()
                scope.launch {
                    snackbarHostState.showSnackbar(receiptSavedMsg)
                }
            }
        )
    }
}

// ─── Stitch Ledger Palette ──────────────────────────────────────────────────────

@Immutable
private data class LedgerStitchColors(
    val screenSurface: Color,
    val cardSurface: Color,
    val containerLow: Color,
    val primary: Color,
    val onPrimary: Color,
    val successContainer: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val outlineVariant: Color,
    val error: Color,
    val errorContainer: Color,
    val onErrorContainer: Color
)

@Composable
private fun rememberLedgerStitchColors(): LedgerStitchColors {
    val isDark = MoneyTheme.colors.isDark
    val themePrimary = MaterialTheme.colorScheme.primary
    val hasCustomAccent = themePrimary != MediumGreen && themePrimary != Color(0xFF26A69A)
    return if (isDark) {
        val resolvedPrimary = if (hasCustomAccent) themePrimary else Color(0xFF68DBA9)
        LedgerStitchColors(
            screenSurface = Color(0xFF0F1511),
            cardSurface = Color(0xFF171D19),
            containerLow = Color(0xFF1B211D),
            primary = resolvedPrimary,
            onPrimary = Color(0xFF003825),
            successContainer = if (hasCustomAccent) resolvedPrimary.copy(alpha = 0.22f) else Color(0xFF143322),
            onSurface = Color(0xFFDEE4DE),
            onSurfaceVariant = Color(0xFFBCCAC0),
            outlineVariant = Color(0xFF3D4A42),
            error = Color(0xFFFFB4AB),
            errorContainer = Color(0xFF93000A),
            onErrorContainer = Color(0xFFFFDAD6)
        )
    } else {
        val resolvedPrimary = if (hasCustomAccent) themePrimary else Color(0xFF006948)
        LedgerStitchColors(
            screenSurface = Color(0xFFF5FBF5),
            cardSurface = Color(0xFFFFFFFF),
            containerLow = Color(0xFFEFF5EF),
            primary = resolvedPrimary,
            onPrimary = Color.White,
            successContainer = if (hasCustomAccent) resolvedPrimary.copy(alpha = 0.14f) else Color(0xFFECFDF5),
            onSurface = Color(0xFF171D19),
            onSurfaceVariant = Color(0xFF3D4A42),
            outlineVariant = Color(0xFFBCCAC0),
            error = Color(0xFFBA1A1A),
            errorContainer = Color(0xFFFFDAD6),
            onErrorContainer = Color(0xFF93000A)
        )
    }
}

@Composable
private fun StitchHeaderIconButton(
    icon: ImageVector,
    contentDescription: String,
    stitch: LedgerStitchColors,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = stitch.onSurface
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = stitch.cardSurface,
        border = BorderStroke(1.dp, stitch.outlineVariant.copy(alpha = 0.40f)),
        modifier = modifier.size(40.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun StitchTransactionsHeader(
    title: String,
    syncState: com.example.moneymanager.domain.repository.SyncState,
    pendingBankCount: Int,
    isFilterActive: Boolean,
    isRecurringTab: Boolean,
    stitch: LedgerStitchColors,
    showOverflowMenu: Boolean,
    onDismissOverflow: () -> Unit,
    onOpenOverflow: () -> Unit,
    onNavigateBack: () -> Unit,
    onTriggerSync: () -> Unit,
    onNavigateToBankAccounts: () -> Unit,
    onOpenFilter: () -> Unit,
    onOpenSearch: () -> Unit,
    onToggleSelectionMode: () -> Unit,
    onOpenExport: () -> Unit,
    onProcessDueRecurring: () -> Unit,
    onAddRecurring: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(stitch.screenSurface),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 800.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StitchHeaderIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    stitch = stitch,
                    onClick = onNavigateBack
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 23.sp,
                        letterSpacing = (-0.4).sp
                    ),
                    color = stitch.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SyncStatusIndicator(
                    syncState = syncState,
                    onTriggerSync = onTriggerSync,
                    containerColor = stitch.successContainer,
                    idleTint = stitch.primary
                )

                BadgedBox(
                    badge = {
                        if (pendingBankCount > 0) {
                            Badge(containerColor = stitch.error, contentColor = Color.White) {
                                Text("$pendingBankCount")
                            }
                        }
                    }
                ) {
                    StitchHeaderIconButton(
                        icon = Icons.Default.AccountBalance,
                        contentDescription = stringResource(R.string.bank_accounts_title),
                        stitch = stitch,
                        onClick = onNavigateToBankAccounts
                    )
                }

                if (isRecurringTab) {
                    StitchHeaderIconButton(
                        icon = Icons.Default.Add,
                        contentDescription = stringResource(R.string.add_recurring),
                        stitch = stitch,
                        tint = stitch.primary,
                        onClick = onAddRecurring
                    )
                } else {
                    BadgedBox(
                        badge = {
                            if (isFilterActive) {
                                Badge(containerColor = stitch.primary, contentColor = stitch.onPrimary) {
                                    Text("!")
                                }
                            }
                        }
                    ) {
                        StitchHeaderIconButton(
                            icon = Icons.Default.Tune,
                            contentDescription = stringResource(R.string.filter_transactions),
                            stitch = stitch,
                            onClick = onOpenFilter
                        )
                    }
                }

                Box {
                    StitchHeaderIconButton(
                        icon = Icons.Default.MoreVert,
                        contentDescription = "More",
                        stitch = stitch,
                        onClick = onOpenOverflow
                    )
                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = onDismissOverflow
                    ) {
                        if (isRecurringTab) {
                            DropdownMenuItem(
                                text = { Text("Xử lý giao dịch đến hạn") },
                                leadingIcon = { Icon(Icons.Default.Sync, contentDescription = null) },
                                onClick = onProcessDueRecurring
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.add_recurring)) },
                                leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                                onClick = onAddRecurring
                            )
                        } else {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.search_transactions)) },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                onClick = onOpenSearch
                            )
                            DropdownMenuItem(
                                text = { Text("Select transactions") },
                                leadingIcon = { Icon(Icons.Default.Checklist, contentDescription = null) },
                                onClick = onToggleSelectionMode
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.export_data)) },
                                leadingIcon = { Icon(Icons.Default.IosShare, contentDescription = null) },
                                onClick = onOpenExport
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TransactionDateHeader(
    dateStr: String,
    dailyNetTotal: Double,
    currencyCode: String,
    stitch: LedgerStitchColors
) {
    val isPositive = dailyNetTotal >= 0.0
    val prefix = when {
        dailyNetTotal > 0 -> "+"
        dailyNetTotal < 0 -> "-"
        else -> ""
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp, bottom = 8.dp, start = 4.dp, end = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = dateStr,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp
            ),
            color = stitch.onSurfaceVariant
        )
        Text(
            text = prefix + abs(dailyNetTotal).toCurrencyString(currencyCode),
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                fontFeatureSettings = "tnum"
            ),
            color = if (isPositive) stitch.primary else stitch.error
        )
    }
}

@Composable
private fun GroupedTransactionRowContainer(
    isFirst: Boolean,
    isLast: Boolean,
    isFlagged: Boolean,
    isSelected: Boolean,
    stitch: LedgerStitchColors,
    content: @Composable () -> Unit
) {
    val topRadius = if (isFirst) 16.dp else 0.dp
    val bottomRadius = if (isLast) 16.dp else 0.dp
    val shape = RoundedCornerShape(
        topStart = topRadius,
        topEnd = topRadius,
        bottomStart = bottomRadius,
        bottomEnd = bottomRadius
    )
    val overlayColor = when {
        isSelected -> stitch.primary.copy(alpha = 0.14f)
        isFlagged -> stitch.errorContainer.copy(alpha = 0.16f)
        else -> Color.Transparent
    }
    val borderColor = stitch.outlineVariant.copy(alpha = 0.40f)
    val dividerColor = stitch.outlineVariant.copy(alpha = 0.30f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(stitch.cardSurface)
            .background(overlayColor)
            .drawBehind {
                val strokePx = 1.dp.toPx()
                val half = strokePx / 2f
                val cornerPx = 16.dp.toPx()
                val startY = if (isFirst) cornerPx else 0f
                val endY = if (isLast) size.height - cornerPx else size.height
                if (endY > startY) {
                    drawLine(borderColor, Offset(half, startY), Offset(half, endY), strokePx)
                    drawLine(borderColor, Offset(size.width - half, startY), Offset(size.width - half, endY), strokePx)
                }
                if (isFirst) {
                    drawLine(borderColor, Offset(cornerPx, half), Offset(size.width - cornerPx, half), strokePx)
                    drawArc(
                        color = borderColor,
                        startAngle = 180f,
                        sweepAngle = 90f,
                        useCenter = false,
                        topLeft = Offset(half, half),
                        size = Size(cornerPx * 2f - strokePx, cornerPx * 2f - strokePx),
                        style = Stroke(strokePx)
                    )
                    drawArc(
                        color = borderColor,
                        startAngle = 270f,
                        sweepAngle = 90f,
                        useCenter = false,
                        topLeft = Offset(size.width - cornerPx * 2f + half, half),
                        size = Size(cornerPx * 2f - strokePx, cornerPx * 2f - strokePx),
                        style = Stroke(strokePx)
                    )
                }
                if (isLast) {
                    drawLine(borderColor, Offset(cornerPx, size.height - half), Offset(size.width - cornerPx, size.height - half), strokePx)
                    drawArc(
                        color = borderColor,
                        startAngle = 90f,
                        sweepAngle = 90f,
                        useCenter = false,
                        topLeft = Offset(half, size.height - cornerPx * 2f + half),
                        size = Size(cornerPx * 2f - strokePx, cornerPx * 2f - strokePx),
                        style = Stroke(strokePx)
                    )
                    drawArc(
                        color = borderColor,
                        startAngle = 0f,
                        sweepAngle = 90f,
                        useCenter = false,
                        topLeft = Offset(size.width - cornerPx * 2f + half, size.height - cornerPx * 2f + half),
                        size = Size(cornerPx * 2f - strokePx, cornerPx * 2f - strokePx),
                        style = Stroke(strokePx)
                    )
                }
            }
    ) {
        content()
        if (!isLast) {
            HorizontalDivider(
                thickness = 0.6.dp,
                color = dividerColor
            )
        }
    }
}

// ─── Paging 3 List Composables ────────────────────────────────────────────────

@Composable
private fun EmptyTransactionsPlaceholder(isSearchActive: Boolean) {
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = if (isSearchActive) Icons.Default.SearchOff else Icons.AutoMirrored.Filled.ReceiptLong,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.size(64.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = if (isSearchActive) stringResource(R.string.no_results_found) else stringResource(R.string.no_transactions),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Renders a grouped + bordered card list for the search-active case (uses in-memory list). */
@Composable
private fun PagedTransactionList(
    transactions: List<Transaction>,
    allCategories: List<com.example.moneymanager.data.model.Category>,
    anomalies: Map<String, TransactionAnomaly> = emptyMap(),
    languageCode: String = "vi",
    isSelectionMode: Boolean,
    selectedTransactionIds: Set<String>,
    currencyCode: String,
    stitch: LedgerStitchColors,
    onTransactionClick: (String) -> Unit,
    onAnomalyClick: (Transaction, TransactionAnomaly) -> Unit = { _, _ -> },
    transactionViewModel: TransactionViewModel
) {
    val grouped = remember(transactions) {
        val sdf = SimpleDateFormat("MMM dd, yyyy", Locale.US)
        transactions.groupBy { sdf.format(it.date.toDate()) }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 112.dp, top = 4.dp)
    ) {
        grouped.forEach { (dateStr, txList) ->
            val dailyNet = txList.sumOf { tx -> if (tx.type == "income") tx.amount else -tx.amount }
            item(key = "header_$dateStr") {
                TransactionDateHeader(
                    dateStr = dateStr,
                    dailyNetTotal = dailyNet,
                    currencyCode = currencyCode,
                    stitch = stitch
                )
            }
            itemsIndexed(txList, key = { _, tx -> tx.id }) { index, transaction ->
                val txAnomaly = anomalies[transaction.id]
                GroupedTransactionRowContainer(
                    isFirst = index == 0,
                    isLast = index == txList.lastIndex,
                    isFlagged = txAnomaly != null,
                    isSelected = selectedTransactionIds.contains(transaction.id),
                    stitch = stitch
                ) {
                    TransactionListItem(
                        transaction = transaction,
                        categoryInfo = allCategories.find { it.name.equals(transaction.category, ignoreCase = true) },
                        anomaly = txAnomaly,
                        languageCode = languageCode,
                        onAnomalyClick = txAnomaly?.let { a -> { onAnomalyClick(transaction, a) } },
                        isSelectionMode = isSelectionMode,
                        isSelected = selectedTransactionIds.contains(transaction.id),
                        onTransactionClick = {
                            if (isSelectionMode) transactionViewModel.toggleTransactionSelection(transaction.id)
                            else onTransactionClick(transaction.id)
                        },
                        onTransactionLongClick = {
                            if (!isSelectionMode) {
                                transactionViewModel.toggleSelectionMode()
                                transactionViewModel.toggleTransactionSelection(transaction.id)
                            }
                        },
                        currencyCode = currencyCode,
                        stitch = stitch
                    )
                }
            }
        }
    }
}

/** Renders a Paging-3-backed grouped list for the normal (non-search) case. */
@Composable
private fun PagedTransactionListWithPaging(
    pagedTransactions: LazyPagingItems<Transaction>,
    allCategories: List<com.example.moneymanager.data.model.Category>,
    anomalies: Map<String, TransactionAnomaly> = emptyMap(),
    languageCode: String = "vi",
    isSelectionMode: Boolean,
    selectedTransactionIds: Set<String>,
    currencyCode: String,
    stitch: LedgerStitchColors,
    onTransactionClick: (String) -> Unit,
    onAnomalyClick: (Transaction, TransactionAnomaly) -> Unit = { _, _ -> },
    transactionViewModel: TransactionViewModel
) {
    when (pagedTransactions.loadState.refresh) {
        is LoadState.Loading -> {
            Box(modifier = Modifier.fillMaxSize()) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = stitch.primary
                )
            }
        }
        is LoadState.Error -> {
            val error = (pagedTransactions.loadState.refresh as LoadState.Error).error
            Box(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = stringResource(R.string.failed_to_load_format, error.localizedMessage), color = stitch.error)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { pagedTransactions.retry() }) { Text(stringResource(R.string.retry)) }
                }
            }
        }
        else -> {
            if (pagedTransactions.itemCount == 0) {
                EmptyTransactionsPlaceholder(isSearchActive = false)
                return
            }

            // Pre-compute date boundaries and daily net totals from loaded items
            val snapshot = pagedTransactions.itemSnapshotList
            val groupMeta = remember(snapshot) {
                val sdf = SimpleDateFormat("MMM dd, yyyy", Locale.US)
                val dateAt = arrayOfNulls<String>(snapshot.size)
                val netByDate = HashMap<String, Double>()
                for (i in 0 until snapshot.size) {
                    val tx = snapshot[i] ?: continue
                    val d = sdf.format(tx.date.toDate())
                    dateAt[i] = d
                    netByDate[d] = (netByDate[d] ?: 0.0) + if (tx.type == "income") tx.amount else -tx.amount
                }
                dateAt to netByDate
            }
            val (dateAt, netByDate) = groupMeta

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 112.dp, top = 4.dp)
            ) {
                items(
                    count = pagedTransactions.itemCount,
                    key = { index -> pagedTransactions.peek(index)?.id ?: "placeholder_$index" }
                ) { index ->
                    val transaction = pagedTransactions[index] ?: return@items
                    val dateStr = dateAt.getOrNull(index)
                        ?: SimpleDateFormat("MMM dd, yyyy", Locale.US).format(transaction.date.toDate())
                    val prevDate = if (index > 0) dateAt.getOrNull(index - 1) else null
                    val nextDate = if (index < pagedTransactions.itemCount - 1) dateAt.getOrNull(index + 1) else null
                    val isFirstInGroup = prevDate != dateStr
                    val isLastInGroup = nextDate != dateStr

                    if (isFirstInGroup) {
                        TransactionDateHeader(
                            dateStr = dateStr,
                            dailyNetTotal = netByDate[dateStr] ?: 0.0,
                            currencyCode = currencyCode,
                            stitch = stitch
                        )
                    }

                    val txAnomaly = anomalies[transaction.id]
                    GroupedTransactionRowContainer(
                        isFirst = isFirstInGroup,
                        isLast = isLastInGroup,
                        isFlagged = txAnomaly != null,
                        isSelected = selectedTransactionIds.contains(transaction.id),
                        stitch = stitch
                    ) {
                        TransactionListItem(
                            transaction = transaction,
                            categoryInfo = allCategories.find { it.name.equals(transaction.category, ignoreCase = true) },
                            anomaly = txAnomaly,
                            languageCode = languageCode,
                            onAnomalyClick = txAnomaly?.let { a -> { onAnomalyClick(transaction, a) } },
                            isSelectionMode = isSelectionMode,
                            isSelected = selectedTransactionIds.contains(transaction.id),
                            onTransactionClick = {
                                if (isSelectionMode) transactionViewModel.toggleTransactionSelection(transaction.id)
                                else onTransactionClick(transaction.id)
                            },
                            onTransactionLongClick = {
                                if (!isSelectionMode) {
                                    transactionViewModel.toggleSelectionMode()
                                    transactionViewModel.toggleTransactionSelection(transaction.id)
                                }
                            },
                            currencyCode = currencyCode,
                            stitch = stitch
                        )
                    }
                }

                // Page-load footer spinner
                if (pagedTransactions.loadState.append is LoadState.Loading) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp).align(Alignment.Center),
                                color = stitch.primary,
                                strokeWidth = 2.dp
                            )
                        }
                    }
                }
            }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchTopAppBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    isFilterActive: Boolean = false,
    onFilterClick: () -> Unit = {},
    stitch: LedgerStitchColors
) {
    TopAppBar(
        title = {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text(stringResource(R.string.search_transactions)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent
                ),
                textStyle = LocalTextStyle.current.copy(fontSize = 18.sp, color = stitch.onSurface)
            )
        },
        navigationIcon = {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = stitch.onSurface)
            }
        },
        actions = {
            IconButton(onClick = onFilterClick) {
                BadgedBox(
                    badge = {
                        if (isFilterActive) {
                            Badge(containerColor = stitch.primary) { Text("!") }
                        }
                    }
                ) {
                    Icon(Icons.Default.Tune, contentDescription = "Filter", tint = stitch.onSurface)
                }
            }
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Default.Close, "Clear", tint = stitch.onSurface)
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = stitch.screenSurface)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectionTopAppBar(
    selectedCount: Int,
    totalCount: Int,
    stitch: LedgerStitchColors,
    onClose: () -> Unit,
    onSelectAll: () -> Unit,
    onDeleteSelected: () -> Unit
) {
    TopAppBar(
        title = {
            Text(
                text = stringResource(R.string.selected_count_format, selectedCount),
                color = stitch.onSurface,
                fontWeight = FontWeight.Bold
            )
        },
        navigationIcon = {
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, "Close", tint = stitch.onSurface)
            }
        },
        actions = {
            IconButton(onClick = onSelectAll) {
                Icon(
                    imageVector = if (selectedCount == totalCount && totalCount > 0) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                    contentDescription = "Select All",
                    tint = stitch.primary
                )
            }
            if (selectedCount > 0) {
                IconButton(onClick = onDeleteSelected) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = stringResource(R.string.delete),
                        tint = stitch.error
                    )
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = stitch.successContainer)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TransactionFilters(
    selectedType: String,
    onTypeSelected: (String) -> Unit,
    selectedMonth: String,
    onMonthSelected: (String) -> Unit,
    months: List<String>,
    stitch: LedgerStitchColors
) {
    var isMonthExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val options = listOf(
                "all" to stringResource(R.string.all),
                "income" to stringResource(R.string.income),
                "expense" to stringResource(R.string.expense)
            )
            options.forEach { (id, label) ->
                val isSelected = selectedType == id
                Surface(
                    shape = CircleShape,
                    color = if (isSelected) stitch.primary else stitch.cardSurface,
                    border = if (isSelected) null else BorderStroke(1.dp, stitch.outlineVariant.copy(alpha = 0.50f)),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 36.dp)
                        .clip(CircleShape)
                        .clickable { onTypeSelected(id) }
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSelected) stitch.onPrimary else stitch.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        ExposedDropdownMenuBox(
            expanded = isMonthExpanded,
            onExpandedChange = { isMonthExpanded = it }
        ) {
            Surface(
                shape = CircleShape,
                color = stitch.cardSurface,
                border = BorderStroke(1.dp, stitch.outlineVariant.copy(alpha = 0.50f)),
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .defaultMinSize(minHeight = 36.dp)
                    .clip(CircleShape)
                    .clickable { isMonthExpanded = true }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = selectedMonth,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = stitch.onSurface,
                        maxLines = 1
                    )
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = stitch.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            ExposedDropdownMenu(
                expanded = isMonthExpanded,
                onDismissRequest = { isMonthExpanded = false }
            ) {
                months.forEach { month ->
                    DropdownMenuItem(
                        text = { Text(month) },
                        onClick = {
                            onMonthSelected(month)
                            isMonthExpanded = false
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TransactionListItem(
    transaction: Transaction,
    categoryInfo: com.example.moneymanager.data.model.Category?,
    onTransactionClick: () -> Unit,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onTransactionLongClick: () -> Unit,
    currencyCode: String,
    stitch: LedgerStitchColors,
    anomaly: TransactionAnomaly? = null,
    languageCode: String = "vi",
    onAnomalyClick: (() -> Unit)? = null
) {
    val isIncome = transaction.type == "income"
    val isFlagged = anomaly != null
    val customColorHex = categoryInfo?.colorHex ?: ""
    val customColor = if (customColorHex.isNotBlank()) {
        try { Color(android.graphics.Color.parseColor(customColorHex)) } catch (e: Exception) { null }
    } else null

    val iconTileColor = when {
        isFlagged -> stitch.errorContainer
        customColor != null -> customColor.copy(alpha = 0.14f)
        isIncome -> stitch.successContainer
        else -> stitch.containerLow
    }
    val iconTintColor = when {
        isFlagged -> stitch.onErrorContainer
        customColor != null -> customColor
        else -> stitch.primary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onTransactionClick,
                onLongClick = onTransactionLongClick
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        if (isSelectionMode) {
            Checkbox(
                checked = isSelected,
                onCheckedChange = { onTransactionClick() },
                colors = CheckboxDefaults.colors(checkedColor = stitch.primary)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }

        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(iconTileColor),
            contentAlignment = Alignment.Center
        ) {
            if (categoryInfo?.iconName != null && categoryInfo.iconName.isNotBlank()) {
                Text(text = categoryInfo.iconName, fontSize = 18.sp)
            } else {
                Icon(
                    imageVector = resolveTransactionIcon(
                        category = transaction.category,
                        description = transaction.description,
                        type = transaction.type
                    ),
                    contentDescription = null,
                    tint = iconTintColor,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = transaction.category,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp
                ),
                color = stitch.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (transaction.description.isNotEmpty()) {
                Text(
                    text = transaction.description,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = stitch.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (anomaly != null && onAnomalyClick != null) {
                Spacer(modifier = Modifier.height(6.dp))
                AnomalyBadgePill(
                    anomaly = anomaly,
                    languageCode = languageCode,
                    onClick = onAnomalyClick
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Text(
            text = (if (isIncome) "+" else "-") +
                    transaction.amount.toCurrencyString(currencyCode),
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                fontFeatureSettings = "tnum"
            ),
            color = if (isIncome) stitch.primary else stitch.error
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdvancedFilterBottomSheet(
    filterState: com.example.moneymanager.ui.viewmodel.SearchFilterState,
    categories: List<com.example.moneymanager.domain.model.Category>,
    currencyCode: String,
    onApply: (type: String, category: String, minAmount: Double?, maxAmount: Double?) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedType by remember { mutableStateOf(filterState.type) }
    var selectedCategory by remember { mutableStateOf(filterState.category) }
    var minAmountText by remember {
        mutableStateOf(filterState.minAmount?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: "")
    }
    var maxAmountText by remember {
        mutableStateOf(filterState.maxAmount?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: "")
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.filter_transactions),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = {
                    selectedType = ""
                    selectedCategory = ""
                    minAmountText = ""
                    maxAmountText = ""
                    onReset()
                    onDismiss()
                }) {
                    Text(stringResource(R.string.filter_reset), color = MaterialTheme.colorScheme.error)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Type Filter
            Text(
                text = stringResource(R.string.category),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedType.isEmpty(),
                    onClick = { selectedType = "" },
                    label = { Text(stringResource(R.string.filter_all)) }
                )
                FilterChip(
                    selected = selectedType == "expense",
                    onClick = { selectedType = "expense" },
                    label = { Text(stringResource(R.string.expense)) }
                )
                FilterChip(
                    selected = selectedType == "income",
                    onClick = { selectedType = "income" },
                    label = { Text(stringResource(R.string.income)) }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Amount Range Filter
            Text(
                text = stringResource(R.string.filter_amount_range) + " ($currencyCode)",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = minAmountText,
                    onValueChange = { minAmountText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text(stringResource(R.string.filter_min_amount)) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = maxAmountText,
                    onValueChange = { maxAmountText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text(stringResource(R.string.filter_max_amount)) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Categories Filter
            if (categories.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.category),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item {
                        FilterChip(
                            selected = selectedCategory.isEmpty(),
                            onClick = { selectedCategory = "" },
                            label = { Text(stringResource(R.string.filter_all)) }
                        )
                    }
                    items(categories) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat.name,
                            onClick = {
                                selectedCategory = if (selectedCategory == cat.name) "" else cat.name
                            },
                            label = { Text(cat.name) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Apply Button
            Button(
                onClick = {
                    val min = minAmountText.toDoubleOrNull()
                    val max = maxAmountText.toDoubleOrNull()
                    onApply(selectedType, selectedCategory, min, max)
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MediumGreen)
            ) {
                Text(stringResource(R.string.filter_apply), fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}

// ─── Recurring Transactions Composables ──────────────────────────────────────────

@Composable
private fun SegmentedTabSelector(
    selectedTab: String,
    onTabSelected: (String) -> Unit,
    stitch: LedgerStitchColors
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        color = stitch.containerLow,
        border = BorderStroke(1.dp, stitch.outlineVariant.copy(alpha = 0.30f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val isTransactions = selectedTab == "transactions"
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onTabSelected("transactions") },
                color = if (isTransactions) stitch.cardSurface else Color.Transparent,
                shadowElevation = if (isTransactions) 2.dp else 0.dp,
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                        contentDescription = null,
                        tint = if (isTransactions) stitch.primary else stitch.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.tab_transactions),
                        fontWeight = if (isTransactions) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isTransactions) stitch.primary else stitch.onSurfaceVariant,
                        fontSize = 13.sp
                    )
                }
            }

            val isRecurring = selectedTab == "recurring"
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onTabSelected("recurring") },
                color = if (isRecurring) stitch.cardSurface else Color.Transparent,
                shadowElevation = if (isRecurring) 2.dp else 0.dp,
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Autorenew,
                        contentDescription = null,
                        tint = if (isRecurring) stitch.primary else stitch.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.tab_recurring),
                        fontWeight = if (isRecurring) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isRecurring) stitch.primary else stitch.onSurfaceVariant,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun RecurringTransactionsTabContent(
    uiState: RecurringUiState,
    allCategories: List<Category>,
    currencyCode: String,
    selectedTypeFilter: String,
    onTypeFilterSelected: (String) -> Unit,
    onToggleActive: (id: String, active: Boolean) -> Unit,
    onEdit: (RecurringTransaction) -> Unit,
    onDelete: (RecurringTransaction) -> Unit,
    onAddNew: () -> Unit,
    onProcessDue: () -> Unit,
    stitch: LedgerStitchColors
) {
    when (uiState) {
        is RecurringUiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = stitch.primary)
            }
        }
        is RecurringUiState.Error -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(text = uiState.message, color = stitch.error)
            }
        }
        is RecurringUiState.Success -> {
            val items = uiState.items
            if (items.isEmpty()) {
                EmptyRecurringView(onAddNew = onAddNew)
            } else {
                val filteredItems = remember(items, selectedTypeFilter) {
                    when (selectedTypeFilter) {
                        "expense" -> items.filter { it.type.equals("expense", ignoreCase = true) }
                        "income" -> items.filter { it.type.equals("income", ignoreCase = true) }
                        else -> items
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 32.dp)
                ) {
                    // Summary card at the top
                    item {
                        RecurringCommitmentCard(
                            items = items,
                            currencyCode = currencyCode,
                            stitch = stitch
                        )
                    }

                    // Filter chips + Quick Actions row
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val filterOptions = listOf(
                                    "all" to stringResource(R.string.filter_all),
                                    "expense" to stringResource(R.string.expense),
                                    "income" to stringResource(R.string.income)
                                )
                                filterOptions.forEach { (key, label) ->
                                    val isSelected = selectedTypeFilter == key
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isSelected) stitch.primary else stitch.cardSurface,
                                        border = if (isSelected) null else BorderStroke(1.dp, stitch.outlineVariant.copy(alpha = 0.50f)),
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable { onTypeFilterSelected(key) }
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isSelected) stitch.onPrimary else stitch.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    onClick = onProcessDue,
                                    shape = CircleShape,
                                    color = stitch.cardSurface,
                                    border = BorderStroke(1.dp, stitch.outlineVariant.copy(alpha = 0.50f))
                                ) {
                                    Box(
                                        modifier = Modifier.size(34.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Sync,
                                            contentDescription = "Process Due Items",
                                            tint = stitch.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Surface(
                                    onClick = onAddNew,
                                    shape = CircleShape,
                                    color = stitch.primary
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = stringResource(R.string.add_recurring),
                                            tint = stitch.onPrimary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.add_recurring),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = stitch.onPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (filteredItems.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.no_recurring_transactions),
                                    color = stitch.onSurfaceVariant,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    } else {
                        items(filteredItems, key = { it.id }) { item ->
                            val categoryInfo = allCategories.find { it.name.equals(item.category, ignoreCase = true) }
                            RecurringItemCard(
                                item = item,
                                categoryInfo = categoryInfo,
                                currencyCode = currencyCode,
                                onToggleActive = { active -> onToggleActive(item.id, active) },
                                onEdit = { onEdit(item) },
                                onDelete = { onDelete(item) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecurringCommitmentCard(
    items: List<RecurringTransaction>,
    currencyCode: String,
    stitch: LedgerStitchColors
) {
    val activeItems = items.filter { it.isActive }
    val monthlyExpense = remember(activeItems) {
        activeItems.filter { it.type.equals("expense", ignoreCase = true) }.sumOf { item ->
            when (item.frequency) {
                RecurringFrequency.DAILY -> item.amount * 30.0
                RecurringFrequency.WEEKLY -> item.amount * 4.33
                RecurringFrequency.MONTHLY -> item.amount
                RecurringFrequency.YEARLY -> item.amount / 12.0
            }
        }
    }
    val monthlyIncome = remember(activeItems) {
        activeItems.filter { it.type.equals("income", ignoreCase = true) }.sumOf { item ->
            when (item.frequency) {
                RecurringFrequency.DAILY -> item.amount * 30.0
                RecurringFrequency.WEEKLY -> item.amount * 4.33
                RecurringFrequency.MONTHLY -> item.amount
                RecurringFrequency.YEARLY -> item.amount / 12.0
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = stitch.cardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, stitch.outlineVariant.copy(alpha = 0.40f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(stitch.successContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Autorenew,
                            contentDescription = null,
                            tint = stitch.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.recurring_summary),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = stitch.onSurface
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = stitch.successContainer
                ) {
                    Text(
                        text = stringResource(R.string.active_count_format, activeItems.size),
                        color = stitch.primary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = stitch.outlineVariant.copy(alpha = 0.30f), thickness = 0.8.dp)
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.recurring_expense_monthly),
                        fontSize = 12.sp,
                        color = stitch.onSurfaceVariant,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (monthlyExpense > 0) "- " + monthlyExpense.toCurrencyString(currencyCode) else 0.0.toCurrencyString(currencyCode),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        color = stitch.error
                    )
                }

                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text(
                        text = stringResource(R.string.recurring_income_monthly),
                        fontSize = 12.sp,
                        color = stitch.onSurfaceVariant,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (monthlyIncome > 0) "+ " + monthlyIncome.toCurrencyString(currencyCode) else 0.0.toCurrencyString(currencyCode),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        color = stitch.primary
                    )
                }
            }
        }
    }
}

@Composable
fun RecurringItemCard(
    item: RecurringTransaction,
    categoryInfo: Category?,
    currencyCode: String,
    onToggleActive: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isExpense = item.type.equals("expense", ignoreCase = true)
    val customColorHex = categoryInfo?.colorHex ?: ""
    val customColor = if (customColorHex.isNotBlank()) {
        try { Color(android.graphics.Color.parseColor(customColorHex)) } catch (e: Exception) { null }
    } else null

    val dateFormat = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }
    val nextDateFormatted = remember(item.nextExecutionDate) {
        dateFormat.format(Date(item.nextExecutionDate))
    }

    val frequencyText = when (item.frequency) {
        RecurringFrequency.DAILY -> stringResource(R.string.frequency_daily)
        RecurringFrequency.WEEKLY -> stringResource(R.string.frequency_weekly)
        RecurringFrequency.MONTHLY -> stringResource(R.string.frequency_monthly)
        RecurringFrequency.YEARLY -> stringResource(R.string.frequency_yearly)
    }

    val isDark = MoneyTheme.colors.isDark
    val freqColor = when (item.frequency) {
        RecurringFrequency.DAILY -> if (isDark) Color(0xFFFFB74D) to Color(0xFF332613) else Color(0xFFE65100) to Color(0xFFFFF3E0)
        RecurringFrequency.WEEKLY -> if (isDark) Color(0xFF64B5F6) to Color(0xFF132536) else Color(0xFF1565C0) to Color(0xFFE3F2FD)
        RecurringFrequency.MONTHLY -> if (isDark) Color(0xFFCE93D8) to Color(0xFF2B1C30) else Color(0xFF6A1B9A) to Color(0xFFF3E5F5)
        RecurringFrequency.YEARLY -> if (isDark) Color(0xFF81C784) to Color(0xFF143322) else Color(0xFF2E7D32) to Color(0xFFE8F5E9)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, if (item.isActive) MoneyTheme.colors.subtleBorder else MoneyTheme.colors.divider)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Category icon with emoji
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            customColor?.copy(alpha = 0.15f)
                                ?: if (isExpense) MoneyTheme.colors.expenseContainer else MoneyTheme.colors.incomeContainer
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (categoryInfo?.iconName != null && categoryInfo.iconName.isNotBlank()) {
                        Text(text = categoryInfo.iconName, fontSize = 20.sp)
                    } else {
                        Icon(
                            imageVector = resolveTransactionIcon(
                                category = item.category,
                                description = "${item.title} ${item.description}",
                                type = item.type
                            ),
                            contentDescription = null,
                            tint = customColor ?: if (isExpense) MoneyTheme.colors.expenseColor else MoneyTheme.colors.incomeColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (item.isActive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = item.category.ifBlank { stringResource(R.string.all) },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(text = "•", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                        // Frequency badge
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = freqColor.second
                        ) {
                            Text(
                                text = frequencyText,
                                color = freqColor.first,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                // Amount
                Text(
                    text = (if (isExpense) "-" else "+") + item.amount.toCurrencyString(currencyCode),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (!item.isActive) MaterialTheme.colorScheme.onSurfaceVariant else if (isExpense) MoneyTheme.colors.expenseColor else MoneyTheme.colors.incomeColor
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MoneyTheme.colors.divider, thickness = 1.dp)
            Spacer(modifier = Modifier.height(8.dp))

            // Bottom row: Next due date + Actions (Edit, Delete, Switch)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = stringResource(R.string.next_due_format, nextDateFormatted),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete",
                            tint = MoneyTheme.colors.expenseColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    Switch(
                        checked = item.isActive,
                        onCheckedChange = onToggleActive,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = MediumGreen,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.scale(0.85f)
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyRecurringView(onAddNew: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(MediumGreen.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Repeat,
                    contentDescription = null,
                    tint = MediumGreen,
                    modifier = Modifier.size(44.dp)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = stringResource(R.string.recurring_empty_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(R.string.recurring_empty_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp)
            )

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = onAddNew,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MediumGreen),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.add_first_recurring),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditRecurringBottomSheet(
    initialItem: RecurringTransaction?,
    allCategories: List<Category>,
    currencyCode: String,
    onDismiss: () -> Unit,
    onSave: (
        id: String,
        title: String,
        amount: Double,
        type: String,
        category: String,
        frequency: RecurringFrequency,
        startDate: Long,
        description: String
    ) -> Unit
) {
    var title by remember(initialItem) { mutableStateOf(initialItem?.title ?: "") }
    var amountText by remember(initialItem) {
        mutableStateOf(
            initialItem?.amount?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            } ?: ""
        )
    }
    var type by remember(initialItem) { mutableStateOf(initialItem?.type ?: "expense") }
    val isExpense = type.equals("expense", ignoreCase = true)

    val availableCategories = remember(allCategories, type) {
        allCategories.filter { it.type.equals(type, ignoreCase = true) }
    }

    var selectedCategoryName by remember(initialItem, availableCategories) {
        mutableStateOf(
            initialItem?.category ?: availableCategories.firstOrNull()?.name ?: ""
        )
    }

    var selectedFrequency by remember(initialItem) {
        mutableStateOf(initialItem?.frequency ?: RecurringFrequency.MONTHLY)
    }

    var description by remember(initialItem) { mutableStateOf(initialItem?.description ?: "") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (initialItem != null) stringResource(R.string.edit_recurring)
                    else stringResource(R.string.add_recurring),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Income / Expense Switcher
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = RoundedCornerShape(12.dp),
                color = MoneyTheme.colors.neutralChipBg
            ) {
                Row(modifier = Modifier.padding(4.dp)) {
                    // Expense button
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                type = "expense"
                                val newFirst = allCategories.firstOrNull { it.type.equals("expense", ignoreCase = true) }?.name ?: ""
                                if (allCategories.none { it.name.equals(selectedCategoryName, ignoreCase = true) && it.type.equals("expense", ignoreCase = true) }) {
                                    selectedCategoryName = newFirst
                                }
                            },
                        color = if (isExpense) MaterialTheme.colorScheme.surface else Color.Transparent,
                        shadowElevation = if (isExpense) 2.dp else 0.dp,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = stringResource(R.string.expense),
                                fontWeight = if (isExpense) FontWeight.Bold else FontWeight.Medium,
                                color = if (isExpense) MoneyTheme.colors.expenseColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 14.sp
                            )
                        }
                    }

                    // Income button
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                type = "income"
                                val newFirst = allCategories.firstOrNull { it.type.equals("income", ignoreCase = true) }?.name ?: ""
                                if (allCategories.none { it.name.equals(selectedCategoryName, ignoreCase = true) && it.type.equals("income", ignoreCase = true) }) {
                                    selectedCategoryName = newFirst
                                }
                            },
                        color = if (!isExpense) MaterialTheme.colorScheme.surface else Color.Transparent,
                        shadowElevation = if (!isExpense) 2.dp else 0.dp,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = stringResource(R.string.income),
                                fontWeight = if (!isExpense) FontWeight.Bold else FontWeight.Medium,
                                color = if (!isExpense) MoneyTheme.colors.incomeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Amount field
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                label = { Text(stringResource(R.string.amount)) },
                suffix = { Text(currencyCode, fontWeight = FontWeight.Bold, color = MediumGreen) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MediumGreen,
                    focusedLabelColor = MediumGreen
                )
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Title field
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(stringResource(R.string.title)) },
                placeholder = { Text("VD: Netflix, Tiền thuê nhà, Tiền mạng...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MediumGreen,
                    focusedLabelColor = MediumGreen
                )
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Category picker
            Text(
                text = stringResource(R.string.category),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(availableCategories, key = { it.id }) { cat ->
                    val isSelected = cat.name.equals(selectedCategoryName, ignoreCase = true)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else MoneyTheme.colors.neutralChipBg,
                        border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedCategoryName = cat.name }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            if (!cat.iconName.isNullOrBlank()) {
                                Text(text = cat.iconName, fontSize = 16.sp)
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(
                                text = cat.name,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Frequency picker
            Text(
                text = stringResource(R.string.frequency),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            com.example.moneymanager.ui.components.RecurringFrequencySelector(
                selectedFrequency = selectedFrequency,
                onFrequencySelected = { selectedFrequency = it },
                unselectedTextColor = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Description / Note field
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text(stringResource(R.string.notes)) },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MediumGreen,
                    focusedLabelColor = MediumGreen
                )
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Save button
            val amountValue = amountText.toDoubleOrNull() ?: 0.0
            val isValid = title.isNotBlank() && amountValue > 0

            Button(
                onClick = {
                    if (isValid) {
                        onSave(
                            initialItem?.id ?: "",
                            title,
                            amountValue,
                            type,
                            selectedCategoryName,
                            selectedFrequency,
                            initialItem?.startDate ?: System.currentTimeMillis(),
                            description
                        )
                    }
                },
                enabled = isValid,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MediumGreen,
                    disabledContainerColor = MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Text(
                    text = stringResource(R.string.save),
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Color.White
                )
            }
        }
    }
}