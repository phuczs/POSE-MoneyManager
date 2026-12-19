package com.example.moneymanager.ui.screens.transaction.components

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.moneymanager.R
import com.example.moneymanager.ui.viewmodel.VoiceInputUiState
import com.example.moneymanager.ui.viewmodel.VoiceInputViewModel
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceTransactionBottomSheet(
    languageCode: String = "vi",
    autoStartListening: Boolean = true,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
    viewModel: VoiceInputViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val isSaving by viewModel.isSaving.collectAsState()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var transcriptInput by remember { mutableStateOf("") }
    var speechError by remember { mutableStateOf<String?>(null) }

    val speechPrompt = stringResource(R.string.voice_prompt_hint)
    val speechUnavailableMsg = stringResource(R.string.voice_service_unavailable)

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull().orEmpty().trim()
            if (spoken.isNotBlank()) {
                speechError = null
                transcriptInput = spoken
                viewModel.processTranscript(spoken)
            }
        }
    }

    val launchVoiceRecognizer = {
        val localeTag = if (languageCode == "vi") "vi-VN" else "en-US"
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
            putExtra(RecognizerIntent.EXTRA_PROMPT, speechPrompt)
        }
        try {
            speechError = null
            speechLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            speechError = speechUnavailableMsg
        }
    }

    var hasAutoStarted by remember { mutableStateOf(false) }
    LaunchedEffect(autoStartListening) {
        if (autoStartListening && !hasAutoStarted) {
            hasAutoStarted = true
            delay(150)
            launchVoiceRecognizer()
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            viewModel.resetState()
            onDismiss()
        },
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.voice_input_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = transcriptInput,
                onValueChange = { transcriptInput = it },
                label = { Text(stringResource(R.string.voice_transcript_label)) },
                placeholder = { Text(stringResource(R.string.voice_transcript_example)) },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            if (speechError != null) {
                Text(
                    text = speechError!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = launchVoiceRecognizer,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Mic, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.voice_speak_button))
                }
                Button(
                    onClick = { viewModel.processTranscript(transcriptInput) },
                    enabled = transcriptInput.isNotBlank(),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.voice_analyze_button))
                }
            }

            when (val state = uiState) {
                is VoiceInputUiState.Idle -> Unit

                is VoiceInputUiState.Parsing -> {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                is VoiceInputUiState.Error -> {
                    Text(
                        text = state.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                is VoiceInputUiState.Parsed -> {
                    var type by remember(state) { mutableStateOf(state.data.type) }
                    var amountText by remember(state) {
                        mutableStateOf(
                            if (state.data.amount > 0.0) {
                                if (state.data.amount % 1.0 == 0.0) state.data.amount.toLong().toString()
                                else state.data.amount.toString()
                            } else ""
                        )
                    }
                    var categoryText by remember(state) { mutableStateOf(state.data.category) }
                    var descText by remember(state) { mutableStateOf(state.data.description) }
                    var saveError by remember(state) { mutableStateOf<String?>(null) }

                    val invalidAmountMsg = stringResource(R.string.receipt_error_invalid_amount)

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChip(
                            selected = type == "expense",
                            onClick = { type = "expense" },
                            label = { Text(stringResource(R.string.expense)) }
                        )
                        FilterChip(
                            selected = type == "income",
                            onClick = { type = "income" },
                            label = { Text(stringResource(R.string.income)) }
                        )
                    }

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = {
                            amountText = it
                            saveError = null
                        },
                        label = { Text(stringResource(R.string.amount)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        isError = saveError != null,
                        supportingText = saveError?.let { err -> { Text(err) } },
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = categoryText,
                        onValueChange = { categoryText = it },
                        label = { Text(stringResource(R.string.category)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = descText,
                        onValueChange = { descText = it },
                        label = { Text(stringResource(R.string.description)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            val amountVal = amountText
                                .replace(",", "")
                                .replace(" ", "")
                                .toDoubleOrNull() ?: 0.0
                            viewModel.saveTransaction(
                                amount = amountVal,
                                type = type,
                                category = categoryText,
                                description = descText,
                                onSaved = {
                                    onSaved()
                                    onDismiss()
                                },
                                onError = { err ->
                                    saveError = if (err == "INVALID_AMOUNT") invalidAmountMsg else err
                                }
                            )
                        },
                        enabled = !isSaving,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Default.Save, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.receipt_save_now))
                        }
                    }
                }
            }
        }
    }
}