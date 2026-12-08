package com.example.moneymanager.ui.screens.bank

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.moneymanager.R
import com.example.moneymanager.domain.model.BalanceChange
import com.example.moneymanager.domain.model.BalanceChangeStatus
import com.example.moneymanager.ui.screens.bank.components.BalanceChangeItemCard
import com.example.moneymanager.ui.screens.bank.components.BalanceTrendCanvasChart
import com.example.moneymanager.ui.screens.bank.components.BankAccountCard
import com.example.moneymanager.ui.screens.bank.components.ConfirmBankTransactionDialog
import com.example.moneymanager.ui.screens.bank.components.parseBankAccentColor
import com.example.moneymanager.ui.theme.MediumGreen
import com.example.moneymanager.ui.viewmodel.BankAccountViewModel
import com.example.moneymanager.ui.viewmodel.BankOneShotEvent
import com.example.moneymanager.ui.viewmodel.BankUiState

private enum class ChangeFilter { ALL, AUTO, PENDING, IGNORED }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BankDetailScreen(
    bankAccountId: String,
    initialConfirmChangeId: String = "",
    onNavigateBack: () -> Unit,
    onNavigateToSandbox: (String) -> Unit,
    onNavigateToEditTransaction: (String) -> Unit,
    viewModel: BankAccountViewModel = hiltViewModel()
) {
    LaunchedEffect(bankAccountId) {
        viewModel.selectAccount(bankAccountId)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val changes by viewModel.selectedAccountChanges.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val formState by viewModel.formState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val isDeveloperMode by viewModel.isDeveloperModeEnabled.collectAsStateWithLifecycle()

    var filter by remember { mutableStateOf(ChangeFilter.ALL) }
    var changeToConfirm by remember { mutableStateOf<BalanceChange?>(null) }
    var handledInitialConfirm by remember(initialConfirmChangeId) { mutableStateOf(false) }
    var showEditSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(changes, initialConfirmChangeId) {
        if (!handledInitialConfirm && initialConfirmChangeId.isNotBlank()) {
            val match = changes.firstOrNull { it.id == initialConfirmChangeId }
            if (match != null) {
                handledInitialConfirm = true
                if (match.linkedTransactionId.isNullOrBlank()) {
                    changeToConfirm = match
                } else {
                    onNavigateToEditTransaction(match.linkedTransactionId)
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is BankOneShotEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                BankOneShotEvent.AccountSaved -> showEditSheet = false
                BankOneShotEvent.AccountDeleted -> onNavigateBack()
            }
        }
    }

    val account = remember(uiState, bankAccountId) {
        (uiState as? BankUiState.Success)?.accounts?.firstOrNull { it.id == bankAccountId }
    }

    val filteredChanges = remember(changes, filter) {
        when (filter) {
            ChangeFilter.ALL -> changes
            ChangeFilter.AUTO -> changes.filter {
                it.status == BalanceChangeStatus.AUTO_RECORDED || it.status == BalanceChangeStatus.CONFIRMED
            }
            ChangeFilter.PENDING -> changes.filter { it.status == BalanceChangeStatus.PENDING_REVIEW }
            ChangeFilter.IGNORED -> changes.filter { it.status == BalanceChangeStatus.IGNORED }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = account?.displayTitle ?: stringResource(R.string.bank_accounts_title),
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    account?.let { acct ->
                        IconButton(
                            onClick = {
                                viewModel.prepareEditAccountForm(acct)
                                showEditSheet = true
                            }
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.bank_edit_account))
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { paddingValues ->
        if (account == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Text(text = stringResource(R.string.bank_empty_title), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    val pendingCount = changes.count { it.status == BalanceChangeStatus.PENDING_REVIEW }
                    BankAccountCard(
                        account = account,
                        pendingCount = pendingCount,
                        onClick = {},
                        onToggleRecordingMode = { viewModel.toggleRecordingMode(account) },
                        onEdit = {
                            viewModel.prepareEditAccountForm(account)
                            showEditSheet = true
                        },
                        onDelete = { viewModel.deleteAccount(account.id) }
                    )
                }

                if (isDeveloperMode) {
                    item {
                        Button(
                            onClick = { onNavigateToSandbox(account.id) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MediumGreen)
                        ) {
                            Icon(Icons.Default.Science, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.bank_action_simulate),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                item {
                    BalanceTrendCanvasChart(
                        changes = changes,
                        currentBalance = account.currentBalance,
                        currencyCode = account.currency,
                        accentColor = parseBankAccentColor(account.accentColorHex)
                    )
                }

                item {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val chips = listOf(
                            ChangeFilter.ALL to R.string.bank_filter_all,
                            ChangeFilter.AUTO to R.string.bank_filter_auto,
                            ChangeFilter.PENDING to R.string.bank_filter_pending,
                            ChangeFilter.IGNORED to R.string.bank_filter_ignored
                        )
                        chips.forEach { (itemFilter, labelRes) ->
                            FilterChip(
                                selected = filter == itemFilter,
                                onClick = { filter = itemFilter },
                                label = { Text(stringResource(labelRes)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MediumGreen.copy(alpha = 0.14f),
                                    selectedLabelColor = MediumGreen
                                )
                            )
                        }
                    }
                }

                if (filteredChanges.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Text(
                                text = stringResource(R.string.bank_no_changes_yet),
                                style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp)
                            )
                        }
                    }
                } else {
                    items(filteredChanges, key = { it.id }) { change ->
                        BalanceChangeItemCard(
                            change = change,
                            currencyCode = account.currency,
                            onCreateTransaction = { changeToConfirm = change },
                            onIgnore = { viewModel.ignoreChange(change.id) },
                            onViewLinkedTransaction = onNavigateToEditTransaction
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }

    changeToConfirm?.let { pending ->
        ConfirmBankTransactionDialog(
            change = pending,
            currencyCode = account?.currency ?: "VND",
            categories = categories,
            onDismiss = { changeToConfirm = null },
            onConfirm = { cat, desc ->
                viewModel.createTransactionFromChange(pending.id, cat, desc)
                changeToConfirm = null
            }
        )
    }

    if (showEditSheet) {
        AddEditBankAccountSheet(
            formState = formState,
            isBusy = isBusy,
            showDeveloperOptions = isDeveloperMode,
            onSelectBankPreset = viewModel::selectBankPreset,
            onFormChange = viewModel::updateForm,
            onSave = viewModel::saveAccountForm,
            onDismiss = { showEditSheet = false }
        )
    }
}
