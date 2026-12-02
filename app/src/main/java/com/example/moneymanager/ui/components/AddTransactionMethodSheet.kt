package com.example.moneymanager.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.moneymanager.R
import com.example.moneymanager.ui.theme.BackgroundGray
import com.example.moneymanager.ui.theme.MediumGreen
import com.example.moneymanager.ui.theme.TextGray
import com.example.moneymanager.ui.theme.TextPrimary
import com.example.moneymanager.ui.viewmodel.HabitualSuggestion
import com.example.moneymanager.util.toCurrencyString

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddTransactionMethodSheet(
    quickAddText: String,
    onQuickAddTextChange: (String) -> Unit,
    isQuickAddLoading: Boolean,
    errorMessage: String? = null,
    habitualSuggestion: HabitualSuggestion?,
    currencyCode: String,
    languageCode: String,
    onSubmitQuickAdd: () -> Unit,
    onExecuteHabit: (HabitualSuggestion) -> Unit,
    onSelectManualAdd: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var expandQuickAdd by remember { mutableStateOf(true) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.add_method_chooser_title),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            )
            Text(
                text = stringResource(R.string.add_method_chooser_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = TextGray
            )

            // Option 1: Quick Add (AI / Natural Language)
            Surface(
                onClick = { expandQuickAdd = !expandQuickAdd },
                shape = RoundedCornerShape(18.dp),
                color = if (expandQuickAdd) MediumGreen.copy(alpha = 0.06f) else Color(0xFFF8F9FA),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (expandQuickAdd) MediumGreen.copy(alpha = 0.45f) else Color(0xFFE9ECEF)
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MediumGreen.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MediumGreen,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.add_method_quick_title),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                            )
                            Text(
                                text = stringResource(R.string.add_method_quick_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextGray
                            )
                        }
                    }

                    AnimatedVisibility(visible = expandQuickAdd) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = quickAddText,
                                    onValueChange = onQuickAddTextChange,
                                    placeholder = {
                                        Text(
                                            text = stringResource(R.string.quick_add_placeholder),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextGray.copy(alpha = 0.75f)
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = MediumGreen.copy(alpha = 0.5f),
                                        unfocusedBorderColor = Color(0xFFE0E0E0),
                                        focusedContainerColor = Color.White,
                                        unfocusedContainerColor = Color.White
                                    ),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                    keyboardActions = KeyboardActions(
                                        onSend = { if (!isQuickAddLoading) onSubmitQuickAdd() }
                                    ),
                                    enabled = !isQuickAddLoading
                                )

                                Box(contentAlignment = Alignment.Center) {
                                    if (isQuickAddLoading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .padding(2.dp),
                                            color = MediumGreen,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        IconButton(
                                            onClick = onSubmitQuickAdd,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .background(MediumGreen, CircleShape)
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Send,
                                                contentDescription = "Quick Add",
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            if (!errorMessage.isNullOrBlank()) {
                                Text(
                                    text = errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = com.example.moneymanager.ui.theme.Error
                                )
                            }

                            if (habitualSuggestion != null) {
                                AssistChip(
                                    onClick = { onExecuteHabit(habitualSuggestion) },
                                    label = {
                                        val amountString = habitualSuggestion.amount.toCurrencyString(currencyCode)
                                        Text(
                                            text = stringResource(
                                                R.string.quick_add_format,
                                                habitualSuggestion.description,
                                                amountString
                                            ),
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFFA17106)
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            tint = Color(0xFFFBC02D),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    colors = AssistChipDefaults.assistChipColors(
                                        containerColor = Color(0xFFFFF9E6)
                                    ),
                                    border = BorderStroke(1.dp, Color(0xFFFFD54F))
                                )
                            } else {
                                val samplePrompts = remember(languageCode) {
                                    if (languageCode == "vi") {
                                        listOf("Ăn sáng 35k", "Cafe 30k", "Đổ xăng 50k")
                                    } else {
                                        listOf("Breakfast $5", "Coffee $4", "Taxi $12")
                                    }
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    samplePrompts.forEach { sample ->
                                        AssistChip(
                                            onClick = { onQuickAddTextChange(sample) },
                                            label = { Text(sample, style = MaterialTheme.typography.labelSmall) },
                                            colors = AssistChipDefaults.assistChipColors(
                                                containerColor = BackgroundGray.copy(alpha = 0.65f)
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Option 2: Full Manual Add Form
            Surface(
                onClick = onSelectManualAdd,
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFFF8F9FA),
                border = BorderStroke(1.dp, Color(0xFFE9ECEF))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFE3F2FD)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.EditNote,
                            contentDescription = null,
                            tint = Color(0xFF1565C0),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.add_method_manual_title),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        )
                        Text(
                            text = stringResource(R.string.add_method_manual_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextGray
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = TextGray
                    )
                }
            }
        }
    }
}
