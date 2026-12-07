package com.example.moneymanager.ui.screens.bank

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.moneymanager.R
import com.example.moneymanager.domain.model.BalanceChangeType
import com.example.moneymanager.domain.model.BankAccount
import com.example.moneymanager.ui.theme.Error
import com.example.moneymanager.ui.theme.MediumGreen
import com.example.moneymanager.ui.theme.Success
import com.example.moneymanager.ui.viewmodel.BankAccountViewModel
import com.example.moneymanager.ui.viewmodel.BankOneShotEvent
import com.example.moneymanager.ui.viewmodel.BankUiState
import com.example.moneymanager.util.toCurrencyString
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BankSandboxScreen(
    initialAccountId: String = "",
    onNavigateBack: () -> Unit,
    viewModel: BankAccountViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val sandboxLogs by viewModel.sandboxLogs.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val accounts = remember(uiState) {
        (uiState as? BankUiState.Success)?.accounts.orEmpty()
    }
    var selectedAccountId by remember(initialAccountId, accounts) {
        mutableStateOf(
            initialAccountId.takeIf { id -> accounts.any { it.id == id } }
                ?: accounts.firstOrNull()?.id.orEmpty()
        )
    }
    val selectedAccount: BankAccount? = remember(accounts, selectedAccountId) {
        accounts.firstOrNull { it.id == selectedAccountId }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var isCredit by remember { mutableStateOf(false) }
    var amountInput by remember { mutableStateOf("350000") }
    var memoInput by remember { mutableStateOf("Thanh toan don hang SHOPEE") }
    var rawSmsInput by remember { mutableStateOf("") }
    var userEditedRawSms by remember { mutableStateOf(false) }
    var fireNotification by remember { mutableStateOf(true) }
    var newBalanceInput by remember { mutableStateOf("") }
    var manualBalanceDesc by remember { mutableStateOf("Cap nhat so du ngan hang") }
    var predictedCatPreview by remember { mutableStateOf("") }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            if (event is BankOneShotEvent.ShowMessage) {
                snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    // Regenerate SMS template cleanly unless the user directly pasted/edited custom SMS text
    LaunchedEffect(selectedAccount, amountInput, isCredit, memoInput, userEditedRawSms) {
        if (!userEditedRawSms && selectedAccount != null) {
            val amt = amountInput.replace(",", "").toDoubleOrNull() ?: 0.0
            if (amt > 0) {
                rawSmsInput = viewModel.buildFormattedSms(selectedAccount, amt, isCredit, memoInput)
            }
        }
    }

    LaunchedEffect(selectedAccount?.id, selectedAccount?.currentBalance) {
        if (selectedAccount != null && newBalanceInput.isBlank()) {
            newBalanceInput = selectedAccount.currentBalance.toLong().toString()
        }
    }

    val parsedPreview = remember(rawSmsInput, selectedAccount?.bankName) {
        viewModel.previewSmsParse(rawSmsInput, selectedAccount?.bankName.orEmpty())
    }

    LaunchedEffect(parsedPreview) {
        predictedCatPreview = if (parsedPreview != null) {
            viewModel.previewSuggestedCategory(parsedPreview)
        } else ""
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.sandbox_title), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { paddingValues ->
        if (accounts.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(stringResource(R.string.bank_empty_title), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Target account chips
            Text(
                text = stringResource(R.string.sandbox_select_account),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                accounts.forEach { acct ->
                    FilterChip(
                        selected = acct.id == selectedAccountId,
                        onClick = {
                            selectedAccountId = acct.id
                            userEditedRawSms = false
                            newBalanceInput = acct.currentBalance.toLong().toString()
                        },
                        label = {
                            Text("${acct.displayTitle} (${acct.accountNumberMasked}) • ${acct.currentBalance.toCurrencyString(acct.currency)}")
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MediumGreen.copy(alpha = 0.14f),
                            selectedLabelColor = MediumGreen
                        )
                    )
                }
            }

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text(stringResource(R.string.sandbox_tab_sms)) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text(stringResource(R.string.sandbox_tab_balance)) }
                )
            }

            selectedAccount?.let { acct ->
                if (selectedTab == 0) {
                    // Tab 1: SMS Simulator + Live Parser Preview
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !isCredit,
                            onClick = { isCredit = false; userEditedRawSms = false },
                            label = { Text(stringResource(R.string.sandbox_debit_out)) }
                        )
                        FilterChip(
                            selected = isCredit,
                            onClick = { isCredit = true; userEditedRawSms = false },
                            label = { Text(stringResource(R.string.sandbox_credit_in)) }
                        )
                    }

                    // Quick scenario presets
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val quickSamples = listOf(
                            Triple("Shopee 350k", "350000", false to "Thanh toan don hang SHOPEE"),
                            Triple("Grab 85k", "85000", false to "GrabCar Q1 - Q7"),
                            Triple("Highlands 65k", "65000", false to "Highlands Coffee"),
                            Triple("Salary +15M", "15000000", true to "Thanh toan luong thang")
                        )
                        quickSamples.forEach { (chipLabel, amt, pair) ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    amountInput = amt
                                    isCredit = pair.first
                                    memoInput = pair.second
                                    userEditedRawSms = false
                                },
                                label = { Text(chipLabel) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it; userEditedRawSms = false },
                        label = { Text(stringResource(R.string.sandbox_amount_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = memoInput,
                        onValueChange = { memoInput = it; userEditedRawSms = false },
                        label = { Text(stringResource(R.string.sandbox_description_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = rawSmsInput,
                        onValueChange = { rawSmsInput = it; userEditedRawSms = true },
                        label = { Text(stringResource(R.string.sandbox_raw_sms_label)) },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Live Parser Preview
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (parsedPreview != null) MediumGreen.copy(alpha = 0.4f) else Error.copy(alpha = 0.4f)
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.sandbox_live_preview),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            )
                            if (parsedPreview == null) {
                                Text(
                                    text = stringResource(R.string.sandbox_preview_invalid),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Error
                                )
                            } else {
                                val sign = if (parsedPreview.changeType == BalanceChangeType.CREDIT) "+" else "-"
                                Text(
                                    text = "${parsedPreview.bankName} (${parsedPreview.accountHint.ifBlank { acct.last4Digits }}) • $sign${parsedPreview.amount.toCurrencyString(acct.currency)}",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = if (parsedPreview.changeType == BalanceChangeType.CREDIT) Success else Error
                                    )
                                )
                                Text(
                                    text = "${parsedPreview.description} • Cat: $predictedCatPreview",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.sandbox_fire_notification),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Switch(
                            checked = fireNotification,
                            onCheckedChange = { fireNotification = it },
                            colors = SwitchDefaults.colors(checkedTrackColor = MediumGreen)
                        )
                    }

                    Button(
                        onClick = { viewModel.triggerRawSmsSimulation(acct, rawSmsInput, fireNotification) },
                        enabled = !isBusy && parsedPreview != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MediumGreen)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.sandbox_trigger_alert), fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = { viewModel.triggerRandomRealisticAlert(acct, fireNotification) },
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.Casino, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.sandbox_random_sms))
                    }
                } else {
                    // Tab 2: Direct Ending Balance + Batch Seed
                    val enteredBalance = newBalanceInput.replace(",", "").toDoubleOrNull()
                    val deltaPreview = enteredBalance?.let { it - acct.currentBalance }

                    OutlinedTextField(
                        value = newBalanceInput,
                        onValueChange = { newBalanceInput = it },
                        label = { Text(stringResource(R.string.sandbox_new_balance_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (deltaPreview != null && kotlin.math.abs(deltaPreview) >= 0.01) {
                        val sign = if (deltaPreview > 0) "+" else "-"
                        Text(
                            text = "Delta: $sign${kotlin.math.abs(deltaPreview).toCurrencyString(acct.currency)}",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                                color = if (deltaPreview > 0) Success else Error
                            )
                        )
                    }

                    OutlinedTextField(
                        value = manualBalanceDesc,
                        onValueChange = { manualBalanceDesc = it },
                        label = { Text(stringResource(R.string.sandbox_description_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            if (enteredBalance != null) {
                                viewModel.applyDirectNewBalance(acct, enteredBalance, manualBalanceDesc, fireNotification)
                            }
                        },
                        enabled = !isBusy && enteredBalance != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MediumGreen)
                    ) {
                        Text(stringResource(R.string.sandbox_apply_new_balance), fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = { viewModel.seedDemoWeekForAccount(acct) },
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(stringResource(R.string.sandbox_seed_7days))
                    }
                }
            }

            if (sandboxLogs.isNotEmpty()) {
                val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
                Text(
                    text = stringResource(R.string.sandbox_log_title),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        sandboxLogs.forEach { entry ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${timeFmt.format(Date(entry.timestamp))} • ${entry.message}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = if (entry.isSuccess) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error
                                    )
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
