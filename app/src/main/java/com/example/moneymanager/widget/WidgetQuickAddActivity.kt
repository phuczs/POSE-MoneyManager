package com.example.moneymanager.widget

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.moneymanager.MainActivity
import com.example.moneymanager.R
import com.example.moneymanager.domain.model.AppThemeMode
import com.example.moneymanager.ui.theme.MoneyManagerTheme
import com.example.moneymanager.ui.viewmodel.WidgetQuickAddUiState
import com.example.moneymanager.ui.viewmodel.WidgetQuickAddViewModel
import com.example.moneymanager.util.LocaleHelper
import com.example.moneymanager.util.toCurrencyString
import dagger.hilt.android.AndroidEntryPoint

/**
 * Translucent floating dialog overlay launched from the Home Screen Widget so users can
 * immediately enter custom transactions without booting the full navigation stack.
 */
@AndroidEntryPoint
class WidgetQuickAddActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        val prefs = newBase.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
        val lang = prefs.getString("app_language", "vi") ?: "vi"
        super.attachBaseContext(LocaleHelper.setLocale(newBase, lang))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val initialMode = intent?.getStringExtra(MoneyManagerWidgetProvider.EXTRA_START_MODE)
            ?: MoneyManagerWidgetProvider.MODE_SMART

        setContent {
            val viewModel: WidgetQuickAddViewModel = hiltViewModel()
            val themeMode by viewModel.themeMode.collectAsState()
            val accentColorHex by viewModel.accentColorHex.collectAsState()
            val currentLanguage by viewModel.currentLanguage.collectAsState()
            val uiState by viewModel.uiState.collectAsState()
            val currencyCode by viewModel.selectedCurrency.collectAsState()

            val isDark = when (themeMode) {
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }
            val customAccent = remember(accentColorHex) {
                if (accentColorHex.isNotBlank()) {
                    try {
                        Color(android.graphics.Color.parseColor(accentColorHex))
                    } catch (_: Exception) {
                        null
                    }
                } else null
            }

            val context = LocalContext.current
            val updatedContext = remember(currentLanguage, context) {
                val localeContext = LocaleHelper.setLocale(context, currentLanguage)
                object : android.content.ContextWrapper(context) {
                    override fun getResources() = localeContext.resources
                }
            }

            LaunchedEffect(uiState) {
                if (uiState is WidgetQuickAddUiState.Success) {
                    val savedTx = (uiState as WidgetQuickAddUiState.Success).transaction
                    val signPrefix = if (savedTx.type.equals("income", ignoreCase = true)) "+" else "-"
                    val feedback = if (currentLanguage == "vi") {
                        "Đã ghi: ${savedTx.description} ($signPrefix${savedTx.amount.toCurrencyString(currencyCode)})"
                    } else {
                        "Added: ${savedTx.description} ($signPrefix${savedTx.amount.toCurrencyString(currencyCode)})"
                    }
                    MoneyManagerWidgetProvider.saveFeedback(context, feedback, savedTx.id)
                    MoneyManagerWidgetProvider.updateAllWidgets(context)
                    finish()
                }
            }

            CompositionLocalProvider(
                LocalContext provides updatedContext,
                LocalConfiguration provides updatedContext.resources.configuration
            ) {
                MoneyManagerTheme(
                    darkTheme = isDark,
                    customAccentColor = customAccent
                ) {
                    WidgetQuickAddOverlayContent(
                        viewModel = viewModel,
                        initialMode = initialMode,
                        onOpenFullForm = {
                            startActivity(
                                Intent(this@WidgetQuickAddActivity, MainActivity::class.java).apply {
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                    putExtra(
                                        MoneyManagerWidgetProvider.EXTRA_NAVIGATE_TO,
                                        MoneyManagerWidgetProvider.NAV_ADD_TRANSACTION
                                    )
                                }
                            )
                            finish()
                        },
                        onOpenApp = {
                            startActivity(
                                Intent(this@WidgetQuickAddActivity, MainActivity::class.java).apply {
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                }
                            )
                            finish()
                        },
                        onDismiss = { finish() }
                    )
                }
            }
        }
    }
}

@Composable
private fun WidgetQuickAddOverlayContent(
    viewModel: WidgetQuickAddViewModel,
    initialMode: String,
    onOpenFullForm: () -> Unit,
    onOpenApp: () -> Unit,
    onDismiss: () -> Unit
) {
    val categories by viewModel.categories.collectAsState()
    val currencyCode by viewModel.selectedCurrency.collectAsState()
    val languageCode by viewModel.currentLanguage.collectAsState()
    val isAuthenticated by viewModel.isAuthenticated.collectAsState()
    val uiState by viewModel.uiState.collectAsState()

    val isVi = languageCode.equals("vi", ignoreCase = true)
    val isSaving = uiState is WidgetQuickAddUiState.Saving

    var activeTab by remember(initialMode) {
        mutableStateOf(
            if (initialMode == MoneyManagerWidgetProvider.MODE_MANUAL) {
                MoneyManagerWidgetProvider.MODE_MANUAL
            } else {
                MoneyManagerWidgetProvider.MODE_SMART
            }
        )
    }

    var smartText by remember { mutableStateOf("") }
    var txType by remember { mutableStateOf("expense") }
    var amountText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }

    val filteredCategories = remember(categories, txType) {
        categories.filter { it.type.equals(txType, ignoreCase = true) }
    }
    var selectedCategory by remember(filteredCategories) {
        mutableStateOf(
            filteredCategories.firstOrNull()?.name
                ?: if (txType == "income") "Salary" else "General"
        )
    }
    LaunchedEffect(filteredCategories) {
        if (filteredCategories.none { it.name == selectedCategory }) {
            selectedCategory = filteredCategories.firstOrNull()?.name
                ?: if (txType == "income") "Salary" else "General"
        }
    }

    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(activeTab, isAuthenticated) {
        if (isAuthenticated) {
            try {
                focusRequester.requestFocus()
            } catch (_: Exception) {
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.28f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 24.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            shadowElevation = 16.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.widget_overlay_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    TextButton(onClick = onOpenFullForm) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.widget_overlay_open_full),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.close)
                        )
                    }
                }

                if (!isAuthenticated) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.widget_login_required),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = onOpenApp,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(if (isVi) "Mở ứng dụng" else "Open App")
                    }
                    return@Column
                }

                // Mode Switch Tabs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = activeTab == MoneyManagerWidgetProvider.MODE_SMART,
                        onClick = {
                            viewModel.clearError()
                            activeTab = MoneyManagerWidgetProvider.MODE_SMART
                        },
                        label = { Text(stringResource(R.string.widget_overlay_tab_smart)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = activeTab == MoneyManagerWidgetProvider.MODE_MANUAL,
                        onClick = {
                            viewModel.clearError()
                            activeTab = MoneyManagerWidgetProvider.MODE_MANUAL
                        },
                        label = { Text(stringResource(R.string.widget_overlay_tab_manual)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (activeTab == MoneyManagerWidgetProvider.MODE_SMART) {
                    val previewTx = remember(smartText, categories) {
                        viewModel.previewSmartInput(smartText)
                    }

                    OutlinedTextField(
                        value = smartText,
                        onValueChange = {
                            smartText = it
                            viewModel.clearError()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester),
                        placeholder = {
                            Text(
                                text = stringResource(R.string.widget_overlay_smart_hint),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        enabled = !isSaving,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = { if (!isSaving) viewModel.submitSmart(smartText) }
                        ),
                        trailingIcon = {
                            IconButton(
                                onClick = { viewModel.submitSmart(smartText) },
                                enabled = !isSaving && smartText.isNotBlank()
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = stringResource(R.string.widget_overlay_save)
                                )
                            }
                        }
                    )

                    if (previewTx != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        val typeLabel = if (previewTx.type == "income") {
                            stringResource(R.string.income)
                        } else {
                            stringResource(R.string.expense)
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "$typeLabel • ${previewTx.category} • ${previewTx.amount.toCurrencyString(currencyCode)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    val samples = if (currencyCode.equals("VND", ignoreCase = true)) {
                        listOf("Cafe 30k", "Ăn trưa 45k", "Đổ xăng 50k", "Lương 15tr")
                    } else {
                        listOf("Coffee \$5", "Lunch \$12", "Grab \$8", "Salary \$2000")
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        samples.forEach { sample ->
                            SuggestionChip(
                                onClick = { smartText = sample },
                                label = { Text(sample) }
                            )
                        }
                    }
                } else {
                    // Expense / Income Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = txType == "expense",
                            onClick = { txType = "expense" },
                            label = { Text(stringResource(R.string.expense)) },
                            leadingIcon = if (txType == "expense") {
                                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = txType == "income",
                            onClick = { txType = "income" },
                            label = { Text(stringResource(R.string.income)) },
                            leadingIcon = if (txType == "income") {
                                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = {
                            amountText = it
                            viewModel.clearError()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester),
                        label = { Text("${stringResource(R.string.amount)} ($currencyCode)") },
                        placeholder = {
                            Text(if (currencyCode == "VND") "45000 hoặc 45k" else "12.50")
                        },
                        singleLine = true,
                        enabled = !isSaving,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Next
                        )
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    val quickIncrements = if (currencyCode.equals("VND", ignoreCase = true)) {
                        listOf(10_000.0 to "+10k", 50_000.0 to "+50k", 100_000.0 to "+100k", 500_000.0 to "+500k")
                    } else {
                        listOf(5.0 to "+5", 10.0 to "+10", 25.0 to "+25", 50.0 to "+50")
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickIncrements.forEach { (delta, label) ->
                            OutlinedButton(
                                onClick = {
                                    val base = WidgetQuickAddViewModel.parseFlexibleAmount(amountText) ?: 0.0
                                    val updated = base + delta
                                    amountText = if (updated % 1.0 == 0.0) {
                                        updated.toLong().toString()
                                    } else {
                                        updated.toString()
                                    }
                                    viewModel.clearError()
                                },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(label, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    if (filteredCategories.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            filteredCategories.forEach { category ->
                                FilterChip(
                                    selected = selectedCategory == category.name,
                                    onClick = { selectedCategory = category.name },
                                    label = { Text(category.name) }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.note)) },
                        singleLine = true,
                        enabled = !isSaving,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (!isSaving) {
                                    viewModel.submitManual(amountText, txType, selectedCategory, noteText)
                                }
                            }
                        )
                    )
                }

                if (uiState is WidgetQuickAddUiState.Error) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = (uiState as WidgetQuickAddUiState.Error).message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = {
                        if (activeTab == MoneyManagerWidgetProvider.MODE_SMART) {
                            viewModel.submitSmart(smartText)
                        } else {
                            viewModel.submitManual(amountText, txType, selectedCategory, noteText)
                        }
                    },
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.widget_overlay_save),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
