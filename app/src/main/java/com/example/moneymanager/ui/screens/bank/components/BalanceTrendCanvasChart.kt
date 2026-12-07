package com.example.moneymanager.ui.screens.bank.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.moneymanager.R
import com.example.moneymanager.domain.model.BalanceChange
import com.example.moneymanager.ui.theme.MediumGreen
import com.example.moneymanager.ui.theme.MoneyTheme
import com.example.moneymanager.util.toCurrencyString
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BalanceTrendCanvasChart(
    changes: List<BalanceChange>,
    currentBalance: Double,
    currencyCode: String,
    accentColor: Color = MediumGreen,
    modifier: Modifier = Modifier
) {
    val points = remember(changes, currentBalance) {
        val chronological = changes.sortedBy { it.timestamp }.takeLast(8)
        if (chronological.isEmpty()) {
            listOf(
                Pair(System.currentTimeMillis() - 86_400_000L, currentBalance),
                Pair(System.currentTimeMillis(), currentBalance)
            )
        } else {
            buildList {
                add(Pair(chronological.first().timestamp - 3_600_000L, chronological.first().previousBalance))
                chronological.forEach { add(Pair(it.timestamp, it.newBalance)) }
            }
        }
    }

    val minVal = remember(points) { points.minOf { it.second } }
    val maxVal = remember(points) { points.maxOf { it.second } }
    val dateFmt = remember { SimpleDateFormat("dd/MM", Locale.getDefault()) }

    val surfaceColor = MaterialTheme.colorScheme.surface
    val baselineColor = MoneyTheme.colors.divider

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = surfaceColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.bank_balance_chart_title),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                )
                Text(
                    text = maxVal.toCurrencyString(currencyCode),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFeatureSettings = "tnum",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
            ) {
                val range = (maxVal - minVal).takeIf { it > 0.01 } ?: 1.0
                val padX = 6.dp.toPx()
                val padTop = 10.dp.toPx()
                val padBottom = 10.dp.toPx()
                val usableWidth = (size.width - padX * 2).coerceAtLeast(1f)
                val usableHeight = (size.height - padTop - padBottom).coerceAtLeast(1f)
                val stepX = if (points.size > 1) usableWidth / (points.size - 1) else usableWidth

                val offsets = points.mapIndexed { idx, (_, value) ->
                    val ratio = ((value - minVal) / range).toFloat().coerceIn(0f, 1f)
                    val x = if (points.size > 1) padX + idx * stepX else size.width / 2f
                    val y = size.height - padBottom - ratio * usableHeight
                    Offset(x, y)
                }

                // Subtle horizontal baseline
                drawLine(
                    color = baselineColor,
                    start = Offset(padX, size.height - padBottom),
                    end = Offset(size.width - padX, size.height - padBottom),
                    strokeWidth = 1.dp.toPx()
                )

                val linePath = Path().apply {
                    offsets.forEachIndexed { idx, pt ->
                        if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                    }
                }

                val fillPath = Path().apply {
                    addPath(linePath)
                    lineTo(offsets.last().x, size.height - padBottom)
                    lineTo(offsets.first().x, size.height - padBottom)
                    close()
                }

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.28f),
                            accentColor.copy(alpha = 0.02f)
                        )
                    )
                )

                drawPath(
                    path = linePath,
                    color = accentColor,
                    style = Stroke(
                        width = 3.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                offsets.forEachIndexed { idx, pt ->
                    drawCircle(
                        color = surfaceColor,
                        radius = if (idx == offsets.lastIndex) 5.5.dp.toPx() else 3.5.dp.toPx(),
                        center = pt
                    )
                    drawCircle(
                        color = accentColor,
                        radius = if (idx == offsets.lastIndex) 4.dp.toPx() else 2.2.dp.toPx(),
                        center = pt
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = dateFmt.format(Date(points.first().first)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Start
                )
                Text(
                    text = minVal.toCurrencyString(currencyCode),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1.4f),
                    textAlign = TextAlign.Center
                )
                Text(
                    text = dateFmt.format(Date(points.last().first)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.End
                )
            }
        }
    }
}
