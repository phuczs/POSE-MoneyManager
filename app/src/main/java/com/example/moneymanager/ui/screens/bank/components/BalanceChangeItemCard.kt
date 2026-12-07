package com.example.moneymanager.ui.screens.bank.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.moneymanager.R
import com.example.moneymanager.domain.model.BalanceChange
import com.example.moneymanager.domain.model.BalanceChangeStatus
import com.example.moneymanager.domain.model.BalanceChangeType
import com.example.moneymanager.ui.theme.Error
import com.example.moneymanager.ui.theme.MediumGreen
import com.example.moneymanager.ui.theme.MoneyTheme
import com.example.moneymanager.ui.theme.Success
import com.example.moneymanager.util.toCurrencyString
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BalanceChangeItemCard(
    change: BalanceChange,
    currencyCode: String,
    onCreateTransaction: () -> Unit,
    onIgnore: () -> Unit,
    onViewLinkedTransaction: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isCredit = change.changeType == BalanceChangeType.CREDIT
    val amountColor = if (isCredit) MoneyTheme.colors.incomeColor else MoneyTheme.colors.expenseColor
    val iconBg = if (isCredit) MoneyTheme.colors.incomeContainer else MoneyTheme.colors.expenseContainer
    val timeFormatter = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }

    val (statusLabel, statusBg, statusFg) = when (change.status) {
        BalanceChangeStatus.AUTO_RECORDED -> Triple(
            stringResource(R.string.bank_status_auto_recorded),
            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            MaterialTheme.colorScheme.primary
        )
        BalanceChangeStatus.PENDING_REVIEW -> Triple(
            stringResource(R.string.bank_status_pending),
            MoneyTheme.colors.warningContainer,
            MoneyTheme.colors.warningColor
        )
        BalanceChangeStatus.CONFIRMED -> Triple(
            stringResource(R.string.bank_status_confirmed),
            MoneyTheme.colors.incomeContainer,
            MoneyTheme.colors.incomeColor
        )
        BalanceChangeStatus.IGNORED -> Triple(
            stringResource(R.string.bank_status_ignored),
            MoneyTheme.colors.neutralChipBg,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    val isDark = MoneyTheme.colors.isDark
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        border = BorderStroke(
            width = 1.dp,
            color = if (change.status == BalanceChangeStatus.PENDING_REVIEW) {
                if (isDark) Color(0xFF664B1C) else Color(0xFFFFD54F)
            } else {
                MoneyTheme.colors.subtleBorder
            }
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isCredit) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                        contentDescription = null,
                        tint = amountColor,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = change.parsedDescription,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${timeFormatter.format(Date(change.timestamp))} • SD: ${change.newBalance.toCurrencyString(currencyCode)}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontFeatureSettings = "tnum"
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(horizontalAlignment = Alignment.End) {
                    val sign = if (isCredit) "+" else "-"
                    Text(
                        text = "$sign${change.changeAmount.toCurrencyString(currencyCode)}",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                            color = amountColor
                        )
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = statusBg
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (change.status == BalanceChangeStatus.PENDING_REVIEW) {
                                    Icons.Default.Schedule
                                } else {
                                    Icons.Default.CheckCircle
                                },
                                contentDescription = null,
                                tint = statusFg,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = statusFg,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                        }
                    }
                }
            }

            if (change.rawMessage.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MoneyTheme.colors.subtleSurface
                ) {
                    Text(
                        text = change.rawMessage,
                        style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            if (change.status == BalanceChangeStatus.PENDING_REVIEW) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onIgnore,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(stringResource(R.string.bank_action_ignore))
                    }
                    Button(
                        onClick = onCreateTransaction,
                        modifier = Modifier.weight(1.3f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MediumGreen)
                    ) {
                        Text(stringResource(R.string.bank_action_create_tx))
                    }
                }
            } else if (!change.linkedTransactionId.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = change.suggestedCategory,
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = MediumGreen,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    TextButton(
                        onClick = { onViewLinkedTransaction(change.linkedTransactionId) }
                    ) {
                        Text(stringResource(R.string.bank_action_view_tx))
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}
