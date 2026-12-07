package com.example.moneymanager.ui.screens.bank

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.moneymanager.R
import com.example.moneymanager.domain.model.BalanceChangeStatus
import com.example.moneymanager.domain.model.BankAccount
import com.example.moneymanager.ui.screens.bank.components.BankAccountCard
import com.example.moneymanager.ui.theme.DarkGreen
import com.example.moneymanager.ui.theme.Error
import com.example.moneymanager.ui.theme.MediumGreen
import com.example.moneymanager.ui.theme.MoneyTheme
import com.example.moneymanager.ui.theme.Success
import com.example.moneymanager.ui.viewmodel.BankAccountViewModel
import com.example.moneymanager.ui.viewmodel.BankOneShotEvent
import com.example.moneymanager.ui.viewmodel.BankUiState
import com.example.moneymanager.util.NotificationListenerPermissionHelper
import com.example.moneymanager.util.toCurrencyString

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BankAccountsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToDetail: (String) -> Unit,
    onNavigateToSyncSettings: () -> Unit,
    onNavigateToSandbox: (String) -> Unit,
    viewModel: BankAccountViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var isListenerGranted by remember {
        mutableStateOf(NotificationListenerPermissionHelper.isListenerEnabled(context))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isListenerGranted = NotificationListenerPermissionHelper.isListenerEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val formState by viewModel.formState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val isDeveloperMode by viewModel.isDeveloperModeEnabled.collectAsStateWithLifecycle()
    val isSyncEnabled by viewModel.isBankNotificationSyncEnabled.collectAsStateWithLifecycle()
    val monitoredPackages by viewModel.monitoredBankPackages.collectAsStateWithLifecycle()

    var showAccountSheet by remember { mutableStateOf(false) }
    var accountPendingDelete by remember { mutableStateOf<BankAccount?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is BankOneShotEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                BankOneShotEvent.AccountSaved -> showAccountSheet = false
                BankOneShotEvent.AccountDeleted -> accountPendingDelete = null
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.bank_accounts_title),
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    IconButton(onClick = onNavigateToSyncSettings) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = stringResource(R.string.bank_sync_settings_btn),
                            tint = if (isListenerGranted && isSyncEnabled) MaterialTheme.colorScheme.primary else MoneyTheme.colors.warningColor
                        )
                    }
                    if (isDeveloperMode) {
                        val currentAccounts = (uiState as? BankUiState.Success)?.accounts.orEmpty()
                        if (currentAccounts.isNotEmpty()) {
                            IconButton(onClick = { onNavigateToSandbox(currentAccounts.first().id) }) {
                                Icon(
                                    imageVector = Icons.Default.Science,
                                    contentDescription = stringResource(R.string.bank_open_sandbox),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    viewModel.prepareNewAccountForm()
                    showAccountSheet = true
                },
                containerColor = MediumGreen,
                contentColor = Color.White
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.bank_add_account))
            }
        }
    ) { paddingValues ->
        when (val state = uiState) {
            BankUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MediumGreen)
                }
            }

            is BankUiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = state.message, color = Error, textAlign = TextAlign.Center)
                }
            }

            is BankUiState.Success -> {
                if (state.accounts.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(paddingValues)
                    ) {
                        ListenerStatusBanner(
                            isListenerGranted = isListenerGranted,
                            isSyncEnabled = isSyncEnabled,
                            monitoredCount = monitoredPackages.size,
                            onGrantClick = {
                                context.startActivity(
                                    NotificationListenerPermissionHelper.buildListenerSettingsIntent()
                                )
                            },
                            onSyncSettingsClick = onNavigateToSyncSettings,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                        )
                        EmptyBankAccountsState(
                            onAddClick = {
                                viewModel.prepareNewAccountForm()
                                showAccountSheet = true
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(paddingValues),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        item {
                            // Hero Total Balance Banner
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = Color.Transparent,
                                shadowElevation = 4.dp
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            Brush.linearGradient(
                                                colors = listOf(Color(0xFF0A2E28), DarkGreen, MediumGreen)
                                            )
                                        )
                                        .padding(20.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.bank_total_balance_prod),
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            color = Color.White.copy(alpha = 0.78f)
                                        )
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = state.totalBalance.toCurrencyString(state.currencyCode),
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontWeight = FontWeight.ExtraBold,
                                            fontFeatureSettings = "tnum",
                                            color = Color.White
                                        )
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (state.pendingReviewCount > 0) {
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = Color(0xFFFFB300)
                                            ) {
                                                Text(
                                                    text = stringResource(
                                                        R.string.bank_pending_count,
                                                        state.pendingReviewCount
                                                    ),
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color(0xFF1F1600)
                                                    ),
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                                )
                                            }
                                        } else {
                                            Spacer(modifier = Modifier.width(1.dp))
                                        }

                                        if (isDeveloperMode) {
                                            OutlinedButton(
                                                onClick = { onNavigateToSandbox(state.accounts.first().id) },
                                                shape = RoundedCornerShape(12.dp),
                                                colors = ButtonDefaults.outlinedButtonColors(
                                                    contentColor = Color.White
                                                )
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Science,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(stringResource(R.string.bank_open_sandbox))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            ListenerStatusBanner(
                                isListenerGranted = isListenerGranted,
                                isSyncEnabled = isSyncEnabled,
                                monitoredCount = monitoredPackages.size,
                                onGrantClick = {
                                    context.startActivity(
                                        NotificationListenerPermissionHelper.buildListenerSettingsIntent()
                                    )
                                },
                                onSyncSettingsClick = onNavigateToSyncSettings
                            )
                        }

                        items(state.accounts, key = { it.id }) { account ->
                            val pendingForAccount = state.recentChanges.count {
                                it.bankAccountId == account.id &&
                                    it.status == BalanceChangeStatus.PENDING_REVIEW
                            }
                            BankAccountCard(
                                account = account,
                                pendingCount = pendingForAccount,
                                onClick = { onNavigateToDetail(account.id) },
                                onToggleRecordingMode = { viewModel.toggleRecordingMode(account) },
                                onEdit = {
                                    viewModel.prepareEditAccountForm(account)
                                    showAccountSheet = true
                                },
                                onDelete = { accountPendingDelete = account }
                            )
                        }

                        item { Spacer(modifier = Modifier.height(64.dp)) }
                    }
                }
            }
        }
    }

    if (showAccountSheet) {
        AddEditBankAccountSheet(
            formState = formState,
            isBusy = isBusy,
            showDeveloperOptions = isDeveloperMode,
            onSelectBankPreset = viewModel::selectBankPreset,
            onFormChange = viewModel::updateForm,
            onSave = viewModel::saveAccountForm,
            onDismiss = { showAccountSheet = false }
        )
    }

    accountPendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { accountPendingDelete = null },
            title = { Text(stringResource(R.string.bank_delete_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.bank_delete_message)) },
            confirmButton = {
                Button(
                    onClick = { viewModel.deleteAccount(target.id) },
                    colors = ButtonDefaults.buttonColors(containerColor = Error)
                ) {
                    Text(stringResource(R.string.delete_session))
                }
            },
            dismissButton = {
                TextButton(onClick = { accountPendingDelete = null }) {
                    Text(stringResource(android.R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun ListenerStatusBanner(
    isListenerGranted: Boolean,
    isSyncEnabled: Boolean,
    monitoredCount: Int,
    onGrantClick: () -> Unit,
    onSyncSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isActive = isListenerGranted && isSyncEnabled
    Surface(
        onClick = if (isListenerGranted) onSyncSettingsClick else onGrantClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isActive) MoneyTheme.colors.incomeColor.copy(alpha = 0.35f)
            else if (MoneyTheme.colors.isDark) Color(0xFF664B1C) else Color(0xFFFFD54F)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isActive) Icons.Default.CheckCircle else Icons.Default.Warning,
                contentDescription = null,
                tint = if (isActive) MoneyTheme.colors.incomeColor else MoneyTheme.colors.warningColor,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        !isListenerGranted -> stringResource(R.string.bank_listener_permission_title)
                        isSyncEnabled -> stringResource(R.string.bank_listener_connected_title)
                        else -> stringResource(R.string.bank_listener_paused_title)
                    },
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                )
                Text(
                    text = when {
                        !isListenerGranted -> stringResource(R.string.bank_listener_permission_desc)
                        isSyncEnabled -> stringResource(R.string.bank_listener_connected_desc, monitoredCount)
                        else -> stringResource(R.string.bank_listener_paused_desc)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            TextButton(onClick = if (isListenerGranted) onSyncSettingsClick else onGrantClick) {
                Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(
                        if (isListenerGranted) R.string.bank_sync_settings_btn
                        else R.string.bank_listener_enable_btn
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun EmptyBankAccountsState(
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(MediumGreen.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.AccountBalance,
                contentDescription = null,
                tint = MediumGreen,
                modifier = Modifier.size(44.dp)
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.bank_empty_title),
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            ),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.bank_empty_desc),
            style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onAddClick,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MediumGreen),
            modifier = Modifier.height(50.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.bank_add_account),
                fontWeight = FontWeight.Bold
            )
        }
    }
}
