package com.example.moneymanager.ui.screens.dashboard.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.moneymanager.R
import com.example.moneymanager.domain.model.Transaction
import com.example.moneymanager.ui.components.resolveTransactionIcon
import com.example.moneymanager.ui.theme.DarkGreen
import com.example.moneymanager.ui.theme.MediumGreen
import com.example.moneymanager.ui.theme.MoneyTheme
import com.example.moneymanager.ui.theme.Success
import com.example.moneymanager.util.CalendarSpendingCalculator
import com.example.moneymanager.util.DailySpendingSummary
import com.example.moneymanager.util.toCurrencyString
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun SpendingCalendarCard(
    transactions: List<Transaction>,
    currencyCode: String,
    languageCode: String,
    onTransactionClick: (String) -> Unit,
    onAddTransactionClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val today = remember { LocalDate.now() }
    val currentMonth = remember(today) { YearMonth.from(today) }
    var displayedMonth by remember { mutableStateOf(currentMonth) }
    var selectedDate by remember { mutableStateOf(today) }

    // Keep selected date inside displayed month when navigating months
    LaunchedEffect(displayedMonth) {
        selectedDate = if (displayedMonth == currentMonth) {
            today
        } else {
            displayedMonth.atDay(1)
        }
    }

    val monthData = remember(transactions, displayedMonth) {
        CalendarSpendingCalculator.buildMonthData(transactions, displayedMonth)
    }

    val selectedDaySummary: DailySpendingSummary? = remember(monthData, selectedDate) {
        monthData.days.firstOrNull { it.date == selectedDate }
    }

    val monthHeaderLabel = remember(displayedMonth, languageCode) {
        if (languageCode == "vi") {
            "Tháng ${displayedMonth.monthValue}, ${displayedMonth.year}"
        } else {
            displayedMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH))
        }
    }

    val weekdayLabels = remember(languageCode) {
        if (languageCode == "vi") {
            listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")
        } else {
            listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Tear-Off Calendar Spine Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color(0xFF0A2E28), DarkGreen, MediumGreen)
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.calendar_spending_title),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = Color.White.copy(alpha = 0.78f)
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = monthHeaderLabel,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (displayedMonth != currentMonth) {
                            Surface(
                                onClick = { displayedMonth = currentMonth },
                                shape = RoundedCornerShape(999.dp),
                                color = Color.White.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = stringResource(R.string.calendar_today),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    ),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                        }

                        IconButton(
                            onClick = { displayedMonth = displayedMonth.minusMonths(1) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = stringResource(R.string.calendar_prev_month),
                                tint = Color.White
                            )
                        }
                        IconButton(
                            onClick = { displayedMonth = displayedMonth.plusMonths(1) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.calendar_next_month),
                                tint = Color.White
                            )
                        }
                    }
                }
            }

            Column(modifier = Modifier.padding(12.dp)) {
                val isDark = MoneyTheme.colors.isDark
                // Monthly Summary Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MoneyTheme.colors.subtleSurface)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.calendar_month_spent),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = monthData.monthTotalExpense.toCurrencyString(currencyCode),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontFeatureSettings = "tnum",
                                color = MoneyTheme.colors.expenseColor
                            )
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = stringResource(R.string.calendar_active_days, monthData.activeSpendingDays),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                                color = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Weekday Header Row (Mon -> Sun)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    weekdayLabels.forEachIndexed { idx, label ->
                        val isWeekend = idx >= 5
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = if (isWeekend) {
                                    if (isDark) Color(0xFFFF8A65) else Color(0xFFD84315)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            ),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // 7-Column Calendar Rows (avoids nested LazyVerticalGrid inside LazyColumn)
                val gridCells: List<DailySpendingSummary?> = remember(monthData) {
                    buildList {
                        repeat(monthData.leadingEmptySlots) { add(null) }
                        addAll(monthData.days)
                        val remainder = size % 7
                        if (remainder != 0) {
                            repeat(7 - remainder) { add(null) }
                        }
                    }
                }

                val rows = remember(gridCells) { gridCells.chunked(7) }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    rows.forEach { weekRow ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            weekRow.forEach { daySummary ->
                                if (daySummary == null) {
                                    Spacer(
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp)
                                    )
                                } else {
                                    CalendarDayCell(
                                        summary = daySummary,
                                        isToday = daySummary.date == today,
                                        isSelected = daySummary.date == selectedDate,
                                        currencyCode = currencyCode,
                                        languageCode = languageCode,
                                        onClick = { selectedDate = daySummary.date },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = MoneyTheme.colors.divider)
                Spacer(modifier = Modifier.height(10.dp))

                // Selected Day Detail Section
                selectedDaySummary?.let { day ->
                    AnimatedContent(
                        targetState = day,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "selectedDayDetail"
                    ) { targetDay ->
                        SelectedDayBreakdown(
                            day = targetDay,
                            currencyCode = currencyCode,
                            languageCode = languageCode,
                            onTransactionClick = onTransactionClick,
                            onAddTransactionClick = onAddTransactionClick
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    summary: DailySpendingSummary,
    isToday: Boolean,
    isSelected: Boolean,
    currencyCode: String,
    languageCode: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MoneyTheme.colors.isDark
    val cellBg = if (isDark) {
        when {
            isSelected -> Color(0xFF0E4D42)
            summary.intensityLevel == 4 -> Color(0xFF5D261E)
            summary.intensityLevel == 3 -> Color(0xFF4E2D1B)
            summary.intensityLevel == 2 -> Color(0xFF3A281A)
            summary.intensityLevel == 1 -> Color(0xFF282420)
            else -> MoneyTheme.colors.subtleSurface
        }
    } else {
        when {
            isSelected -> Color(0xFF0B1C1A)
            summary.intensityLevel == 4 -> Color(0xFFFFCCBC)
            summary.intensityLevel == 3 -> Color(0xFFFFE0B2)
            summary.intensityLevel == 2 -> Color(0xFFFFF3E0)
            summary.intensityLevel == 1 -> Color(0xFFFFFBF0)
            else -> Color(0xFFF8F9FA)
        }
    }

    val borderStroke = when {
        isSelected -> BorderStroke(1.5.dp, if (isDark) MaterialTheme.colorScheme.primary else Color(0xFF0B1C1A))
        isToday -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        else -> null
    }

    val compactExpense = remember(summary.totalExpense, currencyCode, languageCode) {
        CalendarSpendingCalculator.formatCompactAmount(
            amount = summary.totalExpense,
            currencyCode = currencyCode,
            languageCode = languageCode
        )
    }

    val dayTextColor = when {
        isSelected -> Color.White
        isToday -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    val amountColor = when {
        isSelected -> Color(0xFFFFAB91)
        isDark -> if (summary.intensityLevel >= 3) Color(0xFFFF8A65) else Color(0xFFFFB74D)
        summary.intensityLevel >= 3 -> Color(0xFFB71C1C)
        else -> Color(0xFFD84315)
    }

    val dominantTx = remember(summary.transactions) {
        summary.transactions
            .filter { it.type.equals("expense", ignoreCase = true) }
            .maxByOrNull { it.amount }
            ?: summary.transactions.firstOrNull()
    }
    val dominantIcon = remember(dominantTx) {
        dominantTx?.let {
            resolveTransactionIcon(
                category = it.category,
                description = it.description,
                type = it.type
            )
        }
    }

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 52.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(cellBg)
            .then(
                if (borderStroke != null) Modifier.border(borderStroke, RoundedCornerShape(10.dp))
                else Modifier
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 4.dp)
    ) {
        // Dominant transaction category icon or income dot in top-right corner
        if (dominantIcon != null) {
            val isIncomeOnly = summary.totalExpense <= 0.0 && summary.totalIncome > 0.0
            Icon(
                imageVector = dominantIcon,
                contentDescription = null,
                tint = when {
                    isSelected -> if (isIncomeOnly) Color(0xFF80CBC4) else Color.White.copy(alpha = 0.85f)
                    isIncomeOnly -> Success
                    else -> amountColor.copy(alpha = 0.85f)
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 1.dp, end = 1.dp)
                    .size(10.dp)
            )
        } else if (summary.totalIncome > 0.0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 1.dp, end = 2.dp)
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) Color(0xFF80CBC4) else Success)
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = summary.dayOfMonth.toString(),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (isToday || isSelected || summary.totalExpense > 0) FontWeight.Bold else FontWeight.Medium,
                    fontFeatureSettings = "tnum",
                    color = dayTextColor,
                    fontSize = 12.sp
                )
            )

            if (compactExpense.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = compactExpense,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        color = amountColor
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SelectedDayBreakdown(
    day: DailySpendingSummary,
    currencyCode: String,
    languageCode: String,
    onTransactionClick: (String) -> Unit,
    onAddTransactionClick: () -> Unit
) {
    val dateLabel = remember(day.date, languageCode) {
        val locale = if (languageCode == "vi") Locale.Builder().setLanguage("vi").setRegion("VN").build() else Locale.ENGLISH
        day.date.format(DateTimeFormatter.ofPattern("EEE, dd/MM/yyyy", locale))
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = dateLabel,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (day.totalIncome > 0.0) {
                    Text(
                        text = "+${day.totalIncome.toCurrencyString(currencyCode)}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                            color = MoneyTheme.colors.incomeColor
                        )
                    )
                }
                if (day.totalExpense > 0.0) {
                    Text(
                        text = "-${day.totalExpense.toCurrencyString(currencyCode)}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                            color = MoneyTheme.colors.expenseColor
                        )
                    )
                }
            }
        }

        if (day.transactions.isEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.calendar_no_spending_day),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                TextButton(
                    onClick = onAddTransactionClick,
                    modifier = Modifier.padding(0.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.add_transaction),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else {
            day.transactions.take(4).forEach { tx ->
                val isExpense = tx.type.equals("expense", ignoreCase = true)
                Surface(
                    onClick = { onTransactionClick(tx.id) },
                    shape = RoundedCornerShape(12.dp),
                    color = MoneyTheme.colors.subtleSurface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isExpense) MoneyTheme.colors.expenseContainer else MoneyTheme.colors.incomeContainer
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = resolveTransactionIcon(
                                    category = tx.category,
                                    description = tx.description,
                                    type = tx.type
                                ),
                                contentDescription = null,
                                tint = if (isExpense) MoneyTheme.colors.expenseColor else MoneyTheme.colors.incomeColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tx.description.ifBlank { tx.category },
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = tx.category,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = (if (isExpense) "-" else "+") + tx.amount.toCurrencyString(currencyCode),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                                color = if (isExpense) MoneyTheme.colors.expenseColor else MoneyTheme.colors.incomeColor
                            )
                        )
                    }
                }
            }
        }
    }
}
