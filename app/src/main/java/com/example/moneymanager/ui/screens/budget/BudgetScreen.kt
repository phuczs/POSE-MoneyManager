package com.example.moneymanager.ui.screens.budget

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.moneymanager.domain.model.Budget
import com.example.moneymanager.domain.model.BudgetPeriod
import com.example.moneymanager.domain.model.BudgetStatus
import com.example.moneymanager.domain.model.BudgetWithProgress
import com.example.moneymanager.domain.model.Category
import com.example.moneymanager.domain.model.Transaction
import com.example.moneymanager.ui.screens.budget.components.BudgetHealthScoreCard
import com.example.moneymanager.ui.screens.budget.components.CategoryInsightCard
import com.example.moneymanager.ui.theme.MediumGreen
import com.example.moneymanager.ui.theme.MoneyTheme
import com.example.moneymanager.ui.viewmodel.AuthViewModel
import com.example.moneymanager.ui.viewmodel.BudgetViewModel
import com.example.moneymanager.ui.viewmodel.BudgetsUiState
import com.example.moneymanager.ui.viewmodel.CategoryViewModel
import com.example.moneymanager.util.toCurrencyString
import androidx.compose.ui.res.stringResource
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.moneymanager.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetScreen(
    viewModel: BudgetViewModel = hiltViewModel(),
    authViewModel: AuthViewModel = hiltViewModel(),
    categoryViewModel: CategoryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val categoriesState by categoryViewModel.categoriesState.collectAsState()
    var showAddEditDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var selectedBudget by remember { mutableStateOf<Budget?>(null) }
    var budgetToDelete by remember { mutableStateOf<Budget?>(null) }
    var showAiPredictiveSheet by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var historyCategory by remember { mutableStateOf("") }
    var drillDownBudget by remember { mutableStateOf<BudgetWithProgress?>(null) }
    val budgetHistory by viewModel.budgetHistory.collectAsState()
    var selectedCycleFilter by remember { mutableStateOf<BudgetPeriod?>(null) }
    var showPastPeriods by remember { mutableStateOf(false) }
    var isHealthySectionExpanded by remember { mutableStateOf(true) }

    val currentLanguage by authViewModel.currentLanguage.collectAsState(initial = "vi")
    val currencyCode by authViewModel.selectedCurrency.collectAsState()

    LaunchedEffect(Unit) {
        categoryViewModel.loadCategoriesByType("expense")
    }

    val allExpenseCategories = (categoriesState as? CategoryViewModel.CategoriesState.Success)?.categories ?: emptyList()

    val isDark = MoneyTheme.colors.isDark
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.budgets),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 23.sp,
                        letterSpacing = (-0.4).sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // AI Suggestions Header Pill
                    Surface(
                        onClick = { showAiPredictiveSheet = true },
                        shape = CircleShape,
                        color = if (isDark) Color(0xFF33203A) else Color(0xFFF3E5F5),
                        border = BorderStroke(
                            1.dp,
                            if (isDark) Color(0xFF533360) else Color(0xFFE1BEE7)
                        ),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = stringResource(R.string.ai_budget_suggestions),
                                tint = if (isDark) Color(0xFFCE93D8) else Color(0xFF8E24AA),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Add Budget Header Action Button (avoids overlapping FloatingNavBar)
                    Surface(
                        onClick = {
                            selectedBudget = null
                            showAddEditDialog = true
                        },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = stringResource(R.string.add_budget),
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 800.dp)
                    .fillMaxSize()
            ) {
            when (val state = uiState) {
                is BudgetsUiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
                is BudgetsUiState.Error -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(state.message, color = MaterialTheme.colorScheme.error)
                    }
                }
                is BudgetsUiState.Success -> {
                    val baseList = if (showPastPeriods) state.pastBudgets else state.budgets
                    val filteredBudgets = remember(baseList, selectedCycleFilter) {
                        if (selectedCycleFilter == null) baseList
                        else baseList.filter { it.budget.period == selectedCycleFilter }
                    }

                    val filteredOverallBudget = remember(filteredBudgets) {
                        filteredBudgets.sumOf { it.budget.effectiveAmount }
                    }
                    val filteredOverallSpent = remember(filteredBudgets) {
                        filteredBudgets.sumOf { it.spentAmount }
                    }

                    val attentionBudgets = remember(filteredBudgets) {
                        filteredBudgets.filter { it.status == BudgetStatus.Warning || it.status == BudgetStatus.Over }
                    }

                    val healthyBudgets = remember(filteredBudgets) {
                        filteredBudgets.filter { it.status == BudgetStatus.Normal }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // 0. Active vs Past Periods Switcher (when past budgets exist)
                        if (state.pastBudgets.isNotEmpty()) {
                            item {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    color = MoneyTheme.colors.neutralChipBg,
                                    border = BorderStroke(1.dp, MoneyTheme.colors.subtleBorder)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        val activeTabSelected = !showPastPeriods
                                        Surface(
                                            onClick = { showPastPeriods = false },
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (activeTabSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                                            shadowElevation = if (activeTabSelected) 2.dp else 0.dp,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(36.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = if (currentLanguage == "vi") {
                                                        "Hiện tại (${state.budgets.size})"
                                                    } else {
                                                        "Active (${state.budgets.size})"
                                                    },
                                                    style = MaterialTheme.typography.labelLarge.copy(
                                                        fontWeight = if (activeTabSelected) FontWeight.Bold else FontWeight.Medium
                                                    ),
                                                    color = if (activeTabSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }

                                        val pastTabSelected = showPastPeriods
                                        Surface(
                                            onClick = { showPastPeriods = true },
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (pastTabSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                                            shadowElevation = if (pastTabSelected) 2.dp else 0.dp,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(36.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = if (currentLanguage == "vi") {
                                                        "Kỳ trước (${state.pastBudgets.size})"
                                                    } else {
                                                        "Past (${state.pastBudgets.size})"
                                                    },
                                                    style = MaterialTheme.typography.labelLarge.copy(
                                                        fontWeight = if (pastTabSelected) FontWeight.Bold else FontWeight.Medium
                                                    ),
                                                    color = if (pastTabSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 1. Budget Health Score Hero Component (synced with filtered cycle)
                        item {
                            BudgetHealthScoreCard(
                                budgets = filteredBudgets,
                                overallBudget = filteredOverallBudget,
                                overallSpent = filteredOverallSpent,
                                currencyCode = currencyCode
                            )
                        }

                        // 2. Cycle Filter Chips Row
                        item {
                            LazyRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                item {
                                    FilterChip(
                                        selected = selectedCycleFilter == null,
                                        onClick = { selectedCycleFilter = null },
                                        label = {
                                            Text(
                                                text = stringResource(R.string.all_cycles),
                                                fontWeight = if (selectedCycleFilter == null) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                                            containerColor = MaterialTheme.colorScheme.surface,
                                            labelColor = MaterialTheme.colorScheme.onSurface
                                        ),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                }
                                items(BudgetPeriod.entries.toTypedArray()) { period ->
                                    val isSelected = selectedCycleFilter == period
                                    val label = when (period) {
                                        BudgetPeriod.WEEKLY -> stringResource(R.string.period_weekly)
                                        BudgetPeriod.BI_WEEKLY -> stringResource(R.string.period_bi_weekly)
                                        BudgetPeriod.MONTHLY -> stringResource(R.string.period_monthly)
                                        BudgetPeriod.QUARTERLY -> stringResource(R.string.period_quarterly)
                                        BudgetPeriod.CUSTOM -> stringResource(R.string.period_custom)
                                    }
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            selectedCycleFilter = if (selectedCycleFilter == period) null else period
                                        },
                                        label = {
                                            Text(
                                                text = label,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                                            containerColor = MaterialTheme.colorScheme.surface,
                                            labelColor = MaterialTheme.colorScheme.onSurface
                                        ),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                }
                            }
                        }

                        // 3. Grouped Budget Sections
                        if (filteredBudgets.isEmpty()) {
                            item {
                                EmptyState()
                            }
                        } else {
                            // Section A: Needs Attention
                            if (attentionBudgets.isNotEmpty()) {
                                item {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 20.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.NotificationsActive,
                                            contentDescription = null,
                                            tint = MoneyTheme.colors.expenseColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "${stringResource(R.string.needs_attention)} (${attentionBudgets.size})",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MoneyTheme.colors.expenseColor
                                        )
                                    }
                                }
                                items(attentionBudgets, key = { it.budget.id }) { budgetWP ->
                                    val categoryInfo = allExpenseCategories.find {
                                        it.name.equals(budgetWP.budget.category, ignoreCase = true)
                                    }
                                    val txCount = state.transactionsByBudgetId[budgetWP.budget.id]?.size ?: 0
                                    BudgetListItem(
                                        budgetWP = budgetWP,
                                        categoryInfo = categoryInfo,
                                        transactionsCount = txCount,
                                        currencyCode = currencyCode,
                                        onEditClick = {
                                            selectedBudget = budgetWP.budget
                                            showAddEditDialog = true
                                        },
                                        onDeleteClick = {
                                            budgetToDelete = budgetWP.budget
                                            showDeleteConfirmDialog = true
                                        },
                                        onViewHistoryClick = {
                                            historyCategory = budgetWP.budget.category
                                            viewModel.loadBudgetHistory(budgetWP.budget.category)
                                            showHistorySheet = true
                                        },
                                        onViewTransactionsClick = {
                                            drillDownBudget = budgetWP
                                        }
                                    )
                                }
                            }

                            // Section B: On Track / Healthy
                            if (healthyBudgets.isNotEmpty()) {
                                item {
                                    Surface(
                                        onClick = { isHealthySectionExpanded = !isHealthySectionExpanded },
                                        color = Color.Transparent,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 20.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Default.CheckCircle,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "${stringResource(R.string.on_track_group)} (${healthyBudgets.size})",
                                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            Icon(
                                                imageVector = if (isHealthySectionExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                                if (isHealthySectionExpanded) {
                                    items(healthyBudgets, key = { it.budget.id }) { budgetWP ->
                                        val categoryInfo = allExpenseCategories.find {
                                            it.name.equals(budgetWP.budget.category, ignoreCase = true)
                                        }
                                        val txCount = state.transactionsByBudgetId[budgetWP.budget.id]?.size ?: 0
                                        BudgetListItem(
                                            budgetWP = budgetWP,
                                            categoryInfo = categoryInfo,
                                            transactionsCount = txCount,
                                            currencyCode = currencyCode,
                                            onEditClick = {
                                                selectedBudget = budgetWP.budget
                                                showAddEditDialog = true
                                            },
                                            onDeleteClick = {
                                                budgetToDelete = budgetWP.budget
                                                showDeleteConfirmDialog = true
                                            },
                                            onViewHistoryClick = {
                                                historyCategory = budgetWP.budget.category
                                                viewModel.loadBudgetHistory(budgetWP.budget.category)
                                                showHistorySheet = true
                                            },
                                            onViewTransactionsClick = {
                                                drillDownBudget = budgetWP
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }
        }
    }

    if (showAddEditDialog) {
        val activeBudgetsList = (uiState as? BudgetsUiState.Success)?.budgets?.map { it.budget } ?: emptyList()
        AddEditBudgetDialog(
            budget = selectedBudget,
            existingBudgets = activeBudgetsList,
            onDismiss = { showAddEditDialog = false },
            onConfirm = { budget ->
                if (selectedBudget == null) viewModel.saveBudget(budget) else viewModel.updateBudget(budget)
                showAddEditDialog = false
            },
            onDelete = {
                selectedBudget?.id?.let {
                    budgetToDelete = selectedBudget
                    showDeleteConfirmDialog = true
                }
                showAddEditDialog = false
            }
        )
    }

    if (showDeleteConfirmDialog) {
        DeleteBudgetConfirmationDialog(
            onDismiss = { showDeleteConfirmDialog = false },
            onConfirm = {
                budgetToDelete?.id?.let { viewModel.deleteBudget(it) }
                showDeleteConfirmDialog = false
            }
        )
    }

    if (showAiPredictiveSheet) {
        PredictiveBudgetSheet(
            onDismiss = { showAiPredictiveSheet = false },
            authViewModel = authViewModel
        )
    }

    if (showHistorySheet) {
        BudgetHistorySheet(
            category = historyCategory,
            historyEntries = budgetHistory,
            currencyCode = currencyCode,
            onDismiss = { showHistorySheet = false }
        )
    }

    drillDownBudget?.let { target ->
        val matchedTxs = (uiState as? BudgetsUiState.Success)
            ?.transactionsByBudgetId
            ?.get(target.budget.id)
            ?: emptyList()
        BudgetTransactionsBottomSheet(
            budgetWP = target,
            transactions = matchedTxs,
            currencyCode = currencyCode,
            languageCode = currentLanguage,
            onDismiss = { drillDownBudget = null }
        )
    }
}

@Composable
private fun BudgetListItem(
    budgetWP: BudgetWithProgress,
    categoryInfo: Category?,
    transactionsCount: Int,
    currencyCode: String,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onViewHistoryClick: () -> Unit,
    onViewTransactionsClick: () -> Unit
) {
    // Determine colors and messages based on status
    val (statusColor, statusBg, statusText) = when (budgetWP.status) {
        BudgetStatus.Normal -> Triple(MoneyTheme.colors.incomeColor, MoneyTheme.colors.incomeContainer, stringResource(R.string.on_track))
        BudgetStatus.Warning -> Triple(MoneyTheme.colors.warningColor, MoneyTheme.colors.warningContainer, stringResource(R.string.warning))
        BudgetStatus.Over -> Triple(MoneyTheme.colors.expenseColor, MoneyTheme.colors.expenseContainer, stringResource(R.string.over_budget))
    }

    val remaining = budgetWP.budget.effectiveAmount - budgetWP.spentAmount
    var expanded by remember { mutableStateOf(false) }
    var isCardExpanded by remember { mutableStateOf(false) }

    val periodLabel = when (budgetWP.budget.period) {
        BudgetPeriod.WEEKLY -> stringResource(R.string.period_weekly)
        BudgetPeriod.BI_WEEKLY -> stringResource(R.string.period_bi_weekly)
        BudgetPeriod.MONTHLY -> stringResource(R.string.period_monthly)
        BudgetPeriod.QUARTERLY -> stringResource(R.string.period_quarterly)
        BudgetPeriod.CUSTOM -> stringResource(R.string.period_custom)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp)
            .clickable { isCardExpanded = !isCardExpanded },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MoneyTheme.colors.subtleBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header: Category Icon + Name & Tags + Menu
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Category Icon / Emoji Box
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(statusBg),
                    contentAlignment = Alignment.Center
                ) {
                    if (!categoryInfo?.iconName.isNullOrBlank()) {
                        Text(
                            text = categoryInfo!!.iconName,
                            fontSize = 18.sp
                        )
                    } else {
                        Text(
                            text = budgetWP.budget.category.firstOrNull()?.toString() ?: "?",
                            color = statusColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = budgetWP.budget.category,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(6.dp))

                        // Period Badge
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MoneyTheme.colors.neutralChipBg
                        ) {
                            Text(
                                text = periodLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }

                        // Auto-renew icon
                        if (budgetWP.budget.isRecurring) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Default.Repeat,
                                contentDescription = "Auto-renew",
                                tint = MediumGreen,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelMedium,
                            color = statusColor,
                            fontWeight = FontWeight.Medium
                        )

                        // Rollover indicator
                        if (budgetWP.budget.rolloverAmount > 0) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.rollover_tag, budgetWP.budget.rolloverAmount.toCurrencyString(currencyCode)),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // Dropdown Menu
                Box {
                    IconButton(onClick = { expanded = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.options), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        DropdownMenuItem(
                            text = { Text("${stringResource(R.string.transactions)} ($transactionsCount)") },
                            onClick = {
                                expanded = false
                                onViewTransactionsClick()
                            },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.ReceiptLong, null) }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.view_history)) },
                            onClick = {
                                expanded = false
                                onViewHistoryClick()
                            },
                            leadingIcon = { Icon(Icons.Default.History, null) }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.edit)) },
                            onClick = {
                                expanded = false
                                onEditClick()
                            },
                            leadingIcon = { Icon(Icons.Default.Edit, null) }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) },
                            onClick = {
                                expanded = false
                                onDeleteClick()
                            },
                            leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Amount Info
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.remaining),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = remaining.toCurrencyString(currencyCode),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (remaining < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = formatDateRange(budgetWP.budget.startDate, budgetWP.budget.endDate),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(
                            R.string.spent_of_allocated,
                            budgetWP.spentAmount.toCurrencyString(currencyCode),
                            budgetWP.budget.effectiveAmount.toCurrencyString(currencyCode)
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Progress Bar
            LinearProgressIndicator(
                progress = { budgetWP.progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = statusColor,
                trackColor = MoneyTheme.colors.divider,
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Smart Intelligence Info Row (Days remaining & Daily Allowance)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.days_left_format, budgetWP.daysRemaining),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (budgetWP.daysRemaining > 0 && remaining > 0) {
                    Text(
                        text = stringResource(R.string.daily_allowance_format, budgetWP.dailyAllowance.toCurrencyString(currencyCode)),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MediumGreen,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Projected overspend alert (if at risk)
            if (budgetWP.projectedOverspend > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MoneyTheme.colors.warningContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = MoneyTheme.colors.warningColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.projected_overspend_format, budgetWP.projectedOverspend.toCurrencyString(currencyCode)),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MoneyTheme.colors.warningColor
                        )
                    }
                }
            }

            // Optional Note / Memo preview
            if (budgetWP.budget.notes.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = budgetWP.budget.notes,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Expandable Category Insight Drawer
            AnimatedVisibility(
                visible = isCardExpanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column {
                    Spacer(modifier = Modifier.height(10.dp))
                    CategoryInsightCard(
                        budgetWP = budgetWP,
                        currencyCode = currencyCode,
                        onViewHistoryClick = onViewHistoryClick,
                        transactionsCount = transactionsCount,
                        onViewTransactionsClick = onViewTransactionsClick
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isCardExpanded) stringResource(R.string.collapse_details) else stringResource(R.string.tap_to_view_details),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = if (isCardExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyState() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(80.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(40.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.no_budgets_set),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.create_budget_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DeleteBudgetConfirmationDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
        },
        title = { Text(stringResource(R.string.delete_budget)) },
        text = { Text(stringResource(R.string.delete_budget_confirm)) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text(stringResource(R.string.delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}



private fun formatDateRange(start: Long, end: Long): String {
    val format = SimpleDateFormat("MMM dd", Locale.getDefault())
    return "${format.format(Date(start))} - ${format.format(Date(end))}"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BudgetTransactionsBottomSheet(
    budgetWP: BudgetWithProgress,
    transactions: List<Transaction>,
    currencyCode: String,
    languageCode: String,
    onDismiss: () -> Unit
) {
    val dateFmt = remember { SimpleDateFormat("dd/MM/yyyy · HH:mm", Locale.getDefault()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = budgetWP.budget.category,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${formatDateRange(budgetWP.budget.startDate, budgetWP.budget.endDate)} · ${transactions.size} ${if (languageCode == "vi") "giao dịch" else "transactions"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.close))
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (transactions.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.no_transactions),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(transactions, key = { it.id }) { tx ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MoneyTheme.colors.subtleSurface,
                            border = BorderStroke(1.dp, MoneyTheme.colors.subtleBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MoneyTheme.colors.expenseContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = com.example.moneymanager.ui.components.resolveTransactionIcon(
                                            category = tx.category,
                                            description = tx.description,
                                            type = tx.type
                                        ),
                                        contentDescription = null,
                                        tint = MoneyTheme.colors.expenseColor,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tx.description.ifBlank { tx.category },
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = dateFmt.format(Date(tx.date)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "-" + tx.amount.toCurrencyString(currencyCode),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MoneyTheme.colors.expenseColor
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}