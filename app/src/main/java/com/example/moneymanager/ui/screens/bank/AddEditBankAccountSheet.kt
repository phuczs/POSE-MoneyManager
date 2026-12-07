package com.example.moneymanager.ui.screens.bank

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.moneymanager.R
import com.example.moneymanager.data.sandbox.BankSmsTemplates
import com.example.moneymanager.domain.model.BankAccountType
import com.example.moneymanager.domain.model.RecordingMode
import com.example.moneymanager.domain.parser.AccountNumberMasker
import com.example.moneymanager.ui.screens.bank.components.parseBankAccentColor
import com.example.moneymanager.ui.theme.MediumGreen
import com.example.moneymanager.ui.theme.MoneyTheme
import com.example.moneymanager.ui.viewmodel.BankAccountFormState
import com.example.moneymanager.util.toCurrencyString

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditBankAccountSheet(
    formState: BankAccountFormState,
    isBusy: Boolean,
    showDeveloperOptions: Boolean = false,
    onSelectBankPreset: (String) -> Unit,
    onFormChange: ((BankAccountFormState) -> BankAccountFormState) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isEditing = !formState.editingAccountId.isNullOrBlank()
    val previewMasked = remember(formState.rawAccountNumber) {
        AccountNumberMasker.normalizeAndMask(formState.rawAccountNumber)?.masked ?: "****••••"
    }
    val previewBalance = remember(formState.balanceInput, formState.currency) {
        val parsed = formState.balanceInput.replace(",", "").replace(" ", "").toDoubleOrNull() ?: 0.0
        parsed.toCurrencyString(formState.currency)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(if (isEditing) R.string.bank_edit_account else R.string.bank_add_account),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            )

            // Live Bank Card Preview
            val accent = remember(formState.accentColorHex) { parseBankAccentColor(formState.accentColorHex) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                accent.copy(alpha = 0.92f),
                                Color(
                                    red = (accent.red * 0.5f).coerceIn(0f, 1f),
                                    green = (accent.green * 0.5f).coerceIn(0f, 1f),
                                    blue = (accent.blue * 0.5f).coerceIn(0f, 1f)
                                )
                            )
                        )
                    )
                    .padding(16.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formState.nickname.ifBlank {
                                formState.bankName.ifBlank { stringResource(R.string.bank_select_bank) }
                            },
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        )
                        val typeLabel = when (formState.accountType) {
                            BankAccountType.CHECKING -> stringResource(R.string.bank_type_checking)
                            BankAccountType.SAVINGS -> stringResource(R.string.bank_type_savings)
                            BankAccountType.CARD_WALLET -> stringResource(R.string.bank_type_card_wallet)
                        }
                        Text(
                            text = typeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = Color.White.copy(alpha = 0.85f),
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = previewMasked.replace("****", "•••• "),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.5.sp,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = previewBalance,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontFeatureSettings = "tnum",
                                color = Color.White
                            )
                        )
                        Text(
                            text = formState.accountHolder.ifBlank { "ACCOUNT HOLDER" },
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        )
                    }
                }
            }

            // 1. Bank Preset Selector
            Text(
                text = stringResource(R.string.bank_select_bank),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                BankSmsTemplates.presets.forEach { preset ->
                    val selected = !formState.isCustomBank && formState.bankCode.equals(preset.code, ignoreCase = true)
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectBankPreset(preset.code) },
                        label = { Text(preset.shortBadge) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MediumGreen.copy(alpha = 0.14f),
                            selectedLabelColor = MediumGreen
                        )
                    )
                }
                FilterChip(
                    selected = formState.isCustomBank,
                    onClick = { onSelectBankPreset("CUSTOM") },
                    label = { Text(stringResource(R.string.bank_custom_bank_option)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MediumGreen.copy(alpha = 0.14f),
                        selectedLabelColor = MediumGreen
                    )
                )
            }

            if (formState.isCustomBank) {
                OutlinedTextField(
                    value = formState.bankName,
                    onValueChange = { v -> onFormChange { it.copy(bankName = v, bankNameError = null) } },
                    label = { Text(stringResource(R.string.bank_custom_bank_name)) },
                    isError = formState.bankNameError != null,
                    supportingText = formState.bankNameError?.let { msg -> { Text(msg) } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // 2. Account Type
            Text(
                text = stringResource(R.string.bank_account_type),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BankAccountType.entries.forEach { type ->
                    val labelRes = when (type) {
                        BankAccountType.CHECKING -> R.string.bank_type_checking
                        BankAccountType.SAVINGS -> R.string.bank_type_savings
                        BankAccountType.CARD_WALLET -> R.string.bank_type_card_wallet
                    }
                    FilterChip(
                        selected = formState.accountType == type,
                        onClick = { onFormChange { it.copy(accountType = type) } },
                        label = { Text(stringResource(labelRes)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MediumGreen.copy(alpha = 0.14f),
                            selectedLabelColor = MediumGreen
                        )
                    )
                }
            }

            // 3. Nickname
            OutlinedTextField(
                value = formState.nickname,
                onValueChange = { v -> onFormChange { it.copy(nickname = v) } },
                label = { Text(stringResource(R.string.bank_nickname_label)) },
                placeholder = { Text(stringResource(R.string.bank_nickname_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // 4. Account Number (auto-masked)
            OutlinedTextField(
                value = formState.rawAccountNumber,
                onValueChange = { v -> onFormChange { it.copy(rawAccountNumber = v, accountNumberError = null) } },
                label = { Text(stringResource(R.string.bank_account_number_label)) },
                placeholder = { Text("102944551234 / 1234") },
                supportingText = {
                    val err = formState.accountNumberError
                    if (err != null) Text(err) else Text(stringResource(R.string.bank_account_number_hint))
                },
                isError = formState.accountNumberError != null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // 5. Account Holder & Branch
            OutlinedTextField(
                value = formState.accountHolder,
                onValueChange = { v -> onFormChange { it.copy(accountHolder = v, accountHolderError = null) } },
                label = { Text(stringResource(R.string.bank_account_holder_label)) },
                isError = formState.accountHolderError != null,
                supportingText = formState.accountHolderError?.let { msg -> { Text(msg) } },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = formState.branchName,
                onValueChange = { v -> onFormChange { it.copy(branchName = v) } },
                label = { Text(stringResource(R.string.bank_branch_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // 6. Currency + Balance
            Text(
                text = stringResource(R.string.bank_currency_label),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("VND", "USD", "EUR").forEach { code ->
                    FilterChip(
                        selected = formState.currency == code,
                        onClick = { onFormChange { it.copy(currency = code) } },
                        label = { Text(code) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MediumGreen.copy(alpha = 0.14f),
                            selectedLabelColor = MediumGreen
                        )
                    )
                }
            }

            OutlinedTextField(
                value = formState.balanceInput,
                onValueChange = { v -> onFormChange { it.copy(balanceInput = v, balanceError = null) } },
                label = {
                    Text(
                        stringResource(
                            if (isEditing) R.string.bank_current_balance_label
                            else R.string.bank_initial_balance_label
                        )
                    )
                },
                isError = formState.balanceError != null,
                supportingText = formState.balanceError?.let { msg -> { Text(msg) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (isEditing) {
                val parsedNew = formState.balanceInput.replace(",", "").replace(" ", "").toDoubleOrNull()
                if (parsedNew != null && kotlin.math.abs(parsedNew - formState.originalBalance) >= 0.01) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MoneyTheme.colors.subtleSurface
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = stringResource(R.string.bank_balance_edit_mode_label),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = !formState.recordBalanceDiffAsChange,
                                    onClick = { onFormChange { it.copy(recordBalanceDiffAsChange = false) } },
                                    colors = RadioButtonDefaults.colors(selectedColor = MediumGreen)
                                )
                                Text(
                                    text = stringResource(R.string.bank_balance_fix_initial),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = formState.recordBalanceDiffAsChange,
                                    onClick = { onFormChange { it.copy(recordBalanceDiffAsChange = true) } },
                                    colors = RadioButtonDefaults.colors(selectedColor = MediumGreen)
                                )
                                Text(
                                    text = stringResource(R.string.bank_balance_record_manual),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }

            // 7. Recording Mode
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MoneyTheme.colors.subtleSurface
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = stringResource(R.string.bank_recording_mode_label),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = formState.recordingMode == RecordingMode.AUTO_RECORD,
                            onClick = { onFormChange { it.copy(recordingMode = RecordingMode.AUTO_RECORD) } },
                            colors = RadioButtonDefaults.colors(selectedColor = MediumGreen)
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.bank_auto_record),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = stringResource(R.string.bank_auto_record_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = formState.recordingMode == RecordingMode.REVIEW_BEFORE_SAVE,
                            onClick = { onFormChange { it.copy(recordingMode = RecordingMode.REVIEW_BEFORE_SAVE) } },
                            colors = RadioButtonDefaults.colors(selectedColor = MediumGreen)
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.bank_review_before_save),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = stringResource(R.string.bank_review_mode_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (isEditing) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.bank_active_monitoring),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                    )
                    Switch(
                        checked = formState.isActive,
                        onCheckedChange = { checked -> onFormChange { it.copy(isActive = checked) } },
                        colors = SwitchDefaults.colors(checkedTrackColor = MediumGreen)
                    )
                }
            } else if (showDeveloperOptions) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = formState.seedDemoHistory,
                        onCheckedChange = { checked -> onFormChange { it.copy(seedDemoHistory = checked) } },
                        colors = CheckboxDefaults.colors(checkedColor = MediumGreen)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.bank_seed_demo_checkbox),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            Button(
                onClick = onSave,
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MediumGreen)
            ) {
                Text(
                    text = stringResource(R.string.bank_save_account),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}
