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
import com.example.moneymanager.ui.theme.LightGreenOriginal
import com.example.moneymanager.ui.theme.LightRed
import com.example.moneymanager.ui.theme.MediumGreen
import com.example.moneymanager.ui.theme.Success
import com.example.moneymanager.ui.theme.TextGray
import com.example.moneymanager.ui.theme.TextPrimary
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
    val amountColor = if (isCredit) Success else Error
    val iconBg = if (isCredit) LightGreenOriginal else LightRed
    val timeFormatter = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }

    val (statusLabel, statusBg, statusFg) = when (change.status) {
        BalanceChangeStatus.AUTO_RECORDED -> Triple(
            stringResource(R.string.bank_status_auto_recorded),
            Color(0xFFE0F2F1),
            Color(0xFF00695C)
        )
        BalanceChangeStatus.PENDING_REVIEW -> Triple(
            stringResource(R.string.bank_status_pending),
            Color(0xFFFFF8E1),
            Color(0xFFB26A00)
        )
        BalanceChangeStatus.CONFIRMED -> Triple(
            stringResource(R.string.bank_status_confirmed),
            Color(0xFFE8F5E9),
            Color(0xFF2E7D32)
        )
        BalanceChangeStatus.IGNORED -> Triple(
            stringResource(R.string.bank_status_ignored),
            Color(0xFFF1F3F5),
            Color(0xFF6C757D)
        )
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        shadowElevation = 1.dp,
        border = BorderStroke(
            width = 1.dp,
            color = if (change.status == BalanceChangeStatus.PENDING_REVIEW) {
                Color(0xFFFFD54F)
            } else {
                Color(0xFFECEFF1)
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
                            color = TextPrimary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${timeFormatter.format(Date(change.timestamp))} • SD: ${change.newBalance.toCurrencyString(currencyCode)}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = TextGray,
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
                    color = Color(0xFFF8F9FA)
                ) {
                    Text(
                        text = change.rawMessage,
                        style = MaterialTheme.typography.labelSmall.copy(color = TextGray),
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
