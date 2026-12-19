package com.example.moneymanager.ui.screens.transaction

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.moneymanager.R
import com.example.moneymanager.data.model.Category
import com.example.moneymanager.data.model.Transaction
import com.example.moneymanager.domain.model.RecurringFrequency
import com.example.moneymanager.domain.usecase.recurring.calculateNextDate
import com.example.moneymanager.ui.components.keyboard.MoneyKeypad
import com.example.moneymanager.ui.components.keyboard.MoneyKeypadHelper
import com.example.moneymanager.ui.screens.category.CategorySelector
import com.example.moneymanager.ui.screens.transaction.components.ReceiptScanBottomSheet
import com.example.moneymanager.ui.theme.MediumGreen
import com.example.moneymanager.ui.theme.MoneyTheme
import com.example.moneymanager.ui.viewmodel.AuthViewModel
import com.example.moneymanager.ui.viewmodel.CategoryViewModel
import com.example.moneymanager.ui.viewmodel.ReceiptScannerViewModel
import com.example.moneymanager.ui.viewmodel.RecurringViewModel
import com.example.moneymanager.ui.viewmodel.TransactionViewModel
import com.example.moneymanager.util.toCurrencyString
import com.example.moneymanager.util.toDate
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditTransactionScreen(
    transactionId: String? = null,
    onNavigateBack: () -> Unit,
    transactionViewModel: TransactionViewModel = hiltViewModel(),
    categoryViewModel: CategoryViewModel = hiltViewModel(),
    recurringViewModel: RecurringViewModel = hiltViewModel(),
    authViewModel: AuthViewModel = hiltViewModel()
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val coroutineScope = rememberCoroutineScope()
    var isSaving by remember { mutableStateOf(false) }

    // Currency & Language
    val currentLanguage by authViewModel.currentLanguage.collectAsState(initial = "vi")
    val currencyCode = if (currentLanguage == "vi") "VND" else "USD"

    // Transaction state
    var amount by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var transactionType by remember { mutableStateOf("expense") } // Default to expense
    var selectedDate by remember { mutableStateOf(Calendar.getInstance().time) }
    var selectedCategory by remember { mutableStateOf<Category?>(null) }
    var isKeypadVisible by remember { mutableStateOf(true) }
    var isRecurring by remember { mutableStateOf(false) }
    var selectedFrequency by remember { mutableStateOf(RecurringFrequency.MONTHLY) }

    // Data Observables
    val categoriesState by categoryViewModel.categoriesState.collectAsState()
    val transaction by transactionViewModel.currentTransaction.collectAsState()
    val transactionsState by transactionViewModel.transactionsState.collectAsState()
    val aiCategoryPrediction by transactionViewModel.aiCategoryPrediction.collectAsState()

    // Date Helpers
    val calendar = Calendar.getInstance().apply { time = selectedDate }
    val month = calendar.get(Calendar.MONTH) + 1
    val year = calendar.get(Calendar.YEAR)
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = selectedDate.time
    )
    var showDatePicker by remember { mutableStateOf(false) }
    var showReceiptScanner by remember { mutableStateOf(false) }
    var pendingScannedCategory by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(selectedDate) {
        datePickerState.selectedDateMillis = selectedDate.time
    }

    // Dynamic Colors based on Type
    // Income = Emerald (MediumGreen), Expense = Ruby (Red)
    val primaryColor by animateColorAsState(
        targetValue = if (transactionType == "income") MediumGreen else Color(0xFFD32F2F),
        animationSpec = tween(300), label = "primaryColor"
    )

    // --- Logic Handlers ---

    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        selectedDate = Date(millis)
                    }
                    showDatePicker = false
                }) {
                    Text(stringResource(R.string.ok), color = primaryColor)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    LaunchedEffect(transactionType) {
        categoryViewModel.loadCategoriesByType(transactionType)
        if (transactionId == null) {
            selectedCategory = null
        }
    }

    LaunchedEffect(categoriesState) {
        if (categoriesState is CategoryViewModel.CategoriesState.Success) {
            val categories = (categoriesState as CategoryViewModel.CategoriesState.Success).categories
            if (categories.isEmpty()) {
                categoryViewModel.createDefaultCategories()
            }
        }
    }

    LaunchedEffect(categoriesState, pendingScannedCategory, transactionType) {
        val target = pendingScannedCategory
        if (target != null && categoriesState is CategoryViewModel.CategoriesState.Success) {
            val categories = (categoriesState as CategoryViewModel.CategoriesState.Success).categories
            val matchesCurrentType = categories.isNotEmpty() &&
                    categories.first().type.equals(transactionType, ignoreCase = true)
            if (matchesCurrentType) {
                selectedCategory = categories.find { it.name.equals(target, ignoreCase = true) }
                    ?: categories.find { it.name.contains(target, ignoreCase = true) }
                pendingScannedCategory = null
            }
        }
    }

    LaunchedEffect(transactionId) {
        if (transactionId != null) {
            transactionViewModel.getTransactionById(transactionId)
        }
    }

    LaunchedEffect(transaction) {
        transaction?.let {
            amount = it.amount.toString()
            description = it.description
            transactionType = it.type
            selectedCategory = categoriesState.let { state ->
                if (state is CategoryViewModel.CategoriesState.Success) {
                    state.categories.find { category -> category.name == it.category }
                } else null
            }
            selectedDate = it.date.toDate()
        }
    }

    // --- Logic Handlers ---

    val saveCurrentTransaction: () -> Unit = {
        val amountValue = MoneyKeypadHelper.evaluateExpression(amount)
        if (amountValue > 0 && !isSaving) {
            isSaving = true
            val categoryName = selectedCategory?.name?.takeIf { it.isNotBlank() } ?: "Other"

            val transactionObj = Transaction(
                id = transactionId ?: "",
                amount = amountValue,
                type = transactionType,
                category = categoryName,
                description = description.trim(),
                date = selectedDate.time,
                month = month,
                year = year
            )

            coroutineScope.launch {
                try {
                    val result = transactionViewModel.saveTransactionSync(transactionObj, isNew = transactionId == null)
                    if (result.isSuccess) {
                        if (isRecurring && transactionId == null) {
                            val nextDate = calculateNextDate(selectedDate.time, selectedFrequency)
                            recurringViewModel.saveRecurringTransaction(
                                title = description.trim().ifBlank { categoryName },
                                amount = amountValue,
                                type = transactionType,
                                category = categoryName,
                                frequency = selectedFrequency,
                                startDate = selectedDate.time,
                                nextExecutionDate = nextDate,
                                description = description.trim()
                            )
                        }
                        onNavigateBack()
                    } else {
                        isSaving = false
                        val errorMsg = result.exceptionOrNull()?.message ?: "Lỗi khi lưu giao dịch"
                        snackbarHostState.showSnackbar(errorMsg)
                    }
                } catch (e: Exception) {
                    isSaving = false
                    snackbarHostState.showSnackbar("Lỗi: ${e.message}")
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        if (transactionId == null) stringResource(R.string.add_transaction) else stringResource(R.string.edit_transaction),
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (transactionId == null) {
                        IconButton(
                            onClick = {
                                isKeypadVisible = false
                                keyboardController?.hide()
                                showReceiptScanner = true
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.DocumentScanner,
                                contentDescription = stringResource(R.string.receipt_scan_bill_tooltip),
                                tint = primaryColor
                            )
                        }
                    }
                    val canSave = MoneyKeypadHelper.evaluateExpression(amount) > 0 && !isSaving
                    TextButton(
                        onClick = { saveCurrentTransaction() },
                        enabled = canSave
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = primaryColor
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.save),
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = if (canSave) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            if (isKeypadVisible) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    MoneyKeypad(
                        currentAmount = amount,
                        onAmountChanged = { newAmount ->
                            amount = newAmount
                            if (description.isNotBlank()) {
                                val amountVal = MoneyKeypadHelper.evaluateExpression(newAmount)
                                transactionViewModel.predictCategory(description, amountVal)
                            }
                        },
                        onDonePressed = {
                            val eval = MoneyKeypadHelper.evaluateExpression(amount)
                            if (eval > 0) {
                                saveCurrentTransaction()
                            } else {
                                isKeypadVisible = false
                            }
                        },
                        primaryColor = primaryColor,
                        currencyCode = currencyCode,
                        modifier = Modifier.widthIn(max = 560.dp)
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .consumeWindowInsets(paddingValues)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                Spacer(modifier = Modifier.height(16.dp))

                // 1. Type Switcher (Emerald vs Ruby)
                TransactionTypeSwitcher(
                    currentType = transactionType,
                    onTypeSelected = { transactionType = it }
                )

                Spacer(modifier = Modifier.height(24.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    // 2. Amount Input (Big & Central Interactive Display)
                    val evaluatedAmount = remember(amount) { MoneyKeypadHelper.evaluateExpression(amount) }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                if (isKeypadVisible) primaryColor.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface
                            )
                            .clickable {
                                isKeypadVisible = true
                                keyboardController?.hide()
                            }
                            .padding(vertical = 16.dp, horizontal = 20.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.enter_amount),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))

                        val displayValue = if (amount.isBlank()) {
                            "0"
                        } else if (amount.contains('+') || amount.contains('-')) {
                            amount
                        } else {
                            evaluatedAmount.toCurrencyString(currencyCode)
                        }

                        Text(
                            text = displayValue,
                            style = if (displayValue.length > 13) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                            color = primaryColor,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (amount.contains('+') || amount.contains('-')) {
                            Text(
                                text = "= ${evaluatedAmount.toCurrencyString(currencyCode)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = primaryColor,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    // 3. Category Selector & AI Suggestion
                    Column {
                        CategorySelector(
                            selectedCategory = selectedCategory,
                            transactionType = transactionType,
                            onCategorySelected = { category ->
                                selectedCategory = category
                                transactionViewModel.clearCategoryPrediction()
                            }
                        )

                        // AI Suggestion Chip
                        if (aiCategoryPrediction != null) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(primaryColor.copy(alpha = 0.1f))
                                    .clickable {
                                        if (categoriesState is CategoryViewModel.CategoriesState.Success) {
                                            val cats = (categoriesState as CategoryViewModel.CategoriesState.Success).categories
                                            selectedCategory = cats.find { it.name.equals(aiCategoryPrediction, ignoreCase = true) }
                                        }
                                        transactionViewModel.clearCategoryPrediction()
                                    }
                                    .padding(horizontal = 16.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = "✦",
                                    color = primaryColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
                                Text(
                                    text = "${stringResource(R.string.ai_suggests)} ${aiCategoryPrediction ?: ""}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = primaryColor,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = stringResource(R.string.tap_to_apply),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // 4. Date Picker
                    ClickableTextField(
                        value = SimpleDateFormat("EEE, MMM dd, yyyy", Locale.getDefault()).format(selectedDate),
                        label = stringResource(R.string.date),
                        icon = Icons.Default.CalendarToday,
                        primaryColor = primaryColor,
                        onClick = {
                            isKeypadVisible = false
                            showDatePicker = true
                        }
                    )

                    // 5. Description Input
                    OutlinedTextField(
                        value = description,
                        onValueChange = {
                            description = it
                            // Trigger AI prediction debounce
                            val amountVal = MoneyKeypadHelper.evaluateExpression(amount)
                            transactionViewModel.predictCategory(it, amountVal)
                        },
                        label = { Text(stringResource(R.string.description)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { focusState ->
                                if (focusState.isFocused) {
                                    isKeypadVisible = false
                                }
                            },
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = primaryColor,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            focusedLabelColor = primaryColor,
                            cursorColor = primaryColor
                        ),
                        leadingIcon = {
                            Icon(Icons.Default.Description, contentDescription = null, tint = primaryColor)
                        },
                        minLines = 2,
                        maxLines = 3
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // 6. Recurring Transaction Toggle (Only when creating new transaction)
                    if (transactionId == null) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, if (isRecurring) primaryColor.copy(alpha = 0.5f) else MoneyTheme.colors.subtleBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (isRecurring) primaryColor.copy(alpha = 0.12f) else MoneyTheme.colors.neutralChipBg),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Repeat,
                                                contentDescription = null,
                                                tint = if (isRecurring) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = stringResource(R.string.repeat_transaction),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = stringResource(R.string.repeat_transaction_desc),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Switch(
                                        checked = isRecurring,
                                        onCheckedChange = { isRecurring = it },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = primaryColor
                                        )
                                    )
                                }

                                AnimatedVisibility(
                                    visible = isRecurring,
                                    enter = fadeIn() + expandVertically(),
                                    exit = fadeOut() + shrinkVertically()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 16.dp)
                                    ) {
                                        HorizontalDivider(color = MoneyTheme.colors.divider, thickness = 1.dp)
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Text(
                                            text = stringResource(R.string.frequency),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        com.example.moneymanager.ui.components.RecurringFrequencySelector(
                                            selectedFrequency = selectedFrequency,
                                            onFrequencySelected = { selectedFrequency = it },
                                            selectedColor = primaryColor
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }

                    // 7. Save Button
                    val canSaveBottom = MoneyKeypadHelper.evaluateExpression(amount) > 0 && !isSaving
                    Button(
                        onClick = { saveCurrentTransaction() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = primaryColor
                        ),
                        enabled = canSaveBottom
                    ) {
                        if (isSaving || transactionsState is TransactionViewModel.TransactionsState.Loading) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                        } else {
                            Text(
                                text = if (transactionId == null) stringResource(R.string.save_transaction) else stringResource(R.string.update_transaction),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }

    if (showReceiptScanner) {
        ReceiptScanBottomSheet(
            onDismiss = { showReceiptScanner = false },
            onApplyReceipt = { receipt ->
                transactionType = receipt.type.ifBlank { "expense" }
                if (receipt.totalAmount > 0.0) {
                    amount = if (receipt.totalAmount % 1.0 == 0.0) {
                        receipt.totalAmount.toLong().toString()
                    } else {
                        receipt.totalAmount.toString()
                    }
                }
                val note = buildString {
                    if (receipt.merchantName.isNotBlank()) append(receipt.merchantName)
                    if (receipt.items.isNotEmpty()) {
                        if (isNotEmpty()) append(" - ")
                        append(receipt.items.take(3).joinToString(", ") { it.name })
                    }
                }
                if (note.isNotBlank()) {
                    description = note
                }
                if (receipt.date.isNotBlank()) {
                    selectedDate = Date(ReceiptScannerViewModel.parseReceiptDateToMillis(receipt.date))
                }
                if (receipt.category.isNotBlank()) {
                    pendingScannedCategory = receipt.category
                }
                transactionViewModel.clearCategoryPrediction()
                isKeypadVisible = false
            },
            onSavedImmediately = {
                transactionViewModel.loadAllTransactions()
                onNavigateBack()
            }
        )
    }
}

@Composable
fun TransactionTypeSwitcher(
    currentType: String,
    onTypeSelected: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .height(50.dp)
            .clip(RoundedCornerShape(25.dp))
            .background(MaterialTheme.colorScheme.surface),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Income Tab (Green)
        TypeTab(
            text = stringResource(R.string.income),
            isSelected = currentType == "income",
            selectedColor = MediumGreen, // Emerald
            modifier = Modifier.weight(1f),
            onClick = { onTypeSelected("income") }
        )

        // Expense Tab (Red)
        TypeTab(
            text = stringResource(R.string.expense),
            isSelected = currentType == "expense",
            selectedColor = Color(0xFFD32F2F), // Ruby Red
            modifier = Modifier.weight(1f),
            onClick = { onTypeSelected("expense") }
        )
    }
}

@Composable
fun TypeTab(
    text: String,
    isSelected: Boolean,
    selectedColor: Color,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val backgroundColor by animateColorAsState(
        targetValue = if (isSelected) selectedColor else Color.Transparent,
        animationSpec = tween(300), label = "bg"
    )
    val textColor by animateColorAsState(
        targetValue = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(300), label = "text"
    )

    Box(
        modifier = modifier
            .fillMaxHeight()
            .padding(4.dp)
            .clip(RoundedCornerShape(25.dp))
            .background(backgroundColor)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = textColor,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp
        )
    }
}

@Composable
fun ClickableTextField(
    value: String,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    primaryColor: Color,
    onClick: () -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = {},
        label = { Text(label) },
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = primaryColor,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            disabledContainerColor = MaterialTheme.colorScheme.surface,
            disabledBorderColor = MaterialTheme.colorScheme.outlineVariant,
            disabledTextColor = MaterialTheme.colorScheme.onSurface,
            disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            disabledLeadingIconColor = primaryColor
        ),
        leadingIcon = {
            Icon(icon, contentDescription = null, tint = primaryColor)
        },
        enabled = false, // Disable typing, handle click on Modifier
        readOnly = true
    )
}