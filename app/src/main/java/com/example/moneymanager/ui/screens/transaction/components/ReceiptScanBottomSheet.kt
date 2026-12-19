package com.example.moneymanager.ui.screens.transaction.components

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.example.moneymanager.R
import com.example.moneymanager.domain.model.ReceiptData
import com.example.moneymanager.ui.viewmodel.ReceiptScanUiState
import com.example.moneymanager.ui.viewmodel.ReceiptScannerViewModel
import kotlinx.coroutines.delay
import java.io.File
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

enum class ReceiptLaunchMode {
    NONE,
    CAMERA,
    GALLERY
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptScanBottomSheet(
    onDismiss: () -> Unit,
    autoLaunchMode: ReceiptLaunchMode = ReceiptLaunchMode.NONE,
    onApplyReceipt: ((ReceiptData) -> Unit)? = null,
    onSavedImmediately: (() -> Unit)? = null,
    viewModel: ReceiptScannerViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val isSaving by viewModel.isSaving.collectAsState()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            viewModel.scanImage(uri)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.scanImage(uri)
        }
    }

    val launchCamera = {
        val uri = createTempReceiptUri(context)
        pendingCameraUri = uri
        cameraLauncher.launch(uri)
    }

    val launchGallery = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    var hasAutoLaunched by remember(autoLaunchMode) { mutableStateOf(false) }
    LaunchedEffect(autoLaunchMode) {
        if (!hasAutoLaunched && autoLaunchMode != ReceiptLaunchMode.NONE) {
            hasAutoLaunched = true
            delay(150)
            when (autoLaunchMode) {
                ReceiptLaunchMode.CAMERA -> launchCamera()
                ReceiptLaunchMode.GALLERY -> launchGallery()
                ReceiptLaunchMode.NONE -> Unit
            }
        }
    }

    val sheetSurface = Color(0xFFFAFAFA)
    val textDark = Color(0xFF1A1C1E)
    val borderLight = Color(0xFFE0E3E7)

    ModalBottomSheet(
        onDismissRequest = {
            viewModel.resetState()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = sheetSurface,
        contentColor = textDark
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.receipt_scan_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = textDark
            )

            when (val state = uiState) {
                is ReceiptScanUiState.Idle -> {
                    Text(
                        text = stringResource(R.string.receipt_scan_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF5F6368)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = launchCamera,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.receipt_take_photo))
                        }
                        OutlinedButton(
                            onClick = launchGallery,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.receipt_pick_gallery))
                        }
                    }
                }

                is ReceiptScanUiState.Scanning -> {
                    ScanningImagePreview(imageUri = state.imageUri)
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        text = stringResource(R.string.receipt_scanning_status),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                is ReceiptScanUiState.Error -> {
                    val errorText = if (state.isNoText) {
                        stringResource(R.string.receipt_error_no_text)
                    } else {
                        state.message.ifBlank { stringResource(R.string.receipt_error_generic) }
                    }
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = errorText,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(onClick = launchCamera, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.receipt_retry_camera))
                        }
                        OutlinedButton(onClick = launchGallery, modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.receipt_pick_another))
                        }
                    }
                }

                is ReceiptScanUiState.Success -> {
                    val vndFormatter = remember {
                        val symbols = DecimalFormatSymbols(Locale.US).apply {
                            groupingSeparator = '.'
                        }
                        DecimalFormat("#,###", symbols)
                    }

                    val fieldColors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = textDark,
                        unfocusedTextColor = textDark,
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = borderLight,
                        focusedLabelColor = MaterialTheme.colorScheme.primary,
                        unfocusedLabelColor = Color(0xFF5F6368)
                    )

                    var merchantName by remember(state) { mutableStateOf(state.receipt.merchantName) }
                    var amountText by remember(state) {
                        mutableStateOf(
                            if (state.receipt.totalAmount > 0.0) {
                                vndFormatter.format(state.receipt.totalAmount.toLong())
                            } else ""
                        )
                    }
                    var dateText by remember(state) { mutableStateOf(state.receipt.date) }
                    var categoryText by remember(state) { mutableStateOf(state.receipt.category) }
                    var showJson by remember(state) { mutableStateOf(false) }
                    var saveError by remember(state) { mutableStateOf<String?>(null) }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncImage(
                            model = state.imageUri,
                            contentDescription = stringResource(R.string.receipt_scan_title),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(76.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.receipt_confidence_format,
                                        (state.receipt.confidenceScore * 100).toInt()
                                    ),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Icon(
                                    imageVector = Icons.Default.Verified,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            if (categoryText.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.receipt_suggested_category_format,
                                            categoryText
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = merchantName,
                        onValueChange = { merchantName = it },
                        label = { Text(stringResource(R.string.receipt_field_merchant)) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = {
                            amountText = it
                            saveError = null
                        },
                        label = {
                            Text(
                                stringResource(
                                    R.string.receipt_field_amount_format,
                                    state.receipt.currency
                                )
                            )
                        },
                        placeholder = { Text(stringResource(R.string.receipt_field_amount_hint)) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = saveError != null,
                        supportingText = saveError?.let { err -> { Text(err) } },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = dateText,
                            onValueChange = { dateText = it },
                            label = { Text(stringResource(R.string.receipt_field_date)) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = categoryText,
                            onValueChange = { categoryText = it },
                            label = { Text(stringResource(R.string.receipt_field_category)) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (state.receipt.items.isNotEmpty()) {
                        Text(
                            text = stringResource(
                                R.string.receipt_items_header_format,
                                state.receipt.items.size
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = textDark
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, borderLight),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                                state.receipt.items.forEachIndexed { idx, item ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${item.name} x${item.quantity}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = textDark,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = vndFormatter.format(item.totalPrice.toLong()),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = textDark
                                        )
                                    }
                                    if (idx < state.receipt.items.lastIndex) {
                                        HorizontalDivider(color = borderLight)
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { showJson = !showJson }) {
                            Icon(
                                Icons.Default.Code,
                                contentDescription = null,
                                tint = Color(0xFF3C4043)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(
                                    if (showJson) R.string.receipt_hide_json else R.string.receipt_view_json
                                ),
                                color = Color(0xFF3C4043),
                                fontWeight = FontWeight.Medium
                            )
                        }
                        TextButton(onClick = { viewModel.resetState() }) {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = null,
                                tint = Color(0xFF3C4043)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.receipt_rescan),
                                color = Color(0xFF3C4043),
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    if (showJson) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFFF1F3F4))
                                .padding(12.dp)
                        ) {
                            Text(
                                text = state.jsonString,
                                color = textDark,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace
                                )
                            )
                        }
                    }

                    fun buildEditedReceipt(): ReceiptData {
                        val finalAmount = amountText
                            .replace(",", "")
                            .replace(".", "")
                            .replace(" ", "")
                            .toDoubleOrNull() ?: state.receipt.totalAmount
                        return state.receipt.copy(
                            merchantName = merchantName.trim(),
                            totalAmount = finalAmount,
                            date = dateText.trim(),
                            category = categoryText.trim()
                        )
                    }

                    val invalidAmountMsg = stringResource(R.string.receipt_error_invalid_amount)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (onApplyReceipt != null) {
                            OutlinedButton(
                                onClick = {
                                    val edited = buildEditedReceipt()
                                    viewModel.resetState()
                                    onApplyReceipt(edited)
                                    onDismiss()
                                },
                                enabled = !isSaving,
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.receipt_apply))
                            }
                        }

                        Button(
                            onClick = {
                                val edited = buildEditedReceipt()
                                viewModel.saveReceiptImmediately(
                                    receipt = edited,
                                    onSaved = {
                                        onSavedImmediately?.invoke()
                                        onDismiss()
                                    },
                                    onError = { err ->
                                        saveError = if (err == "INVALID_AMOUNT") invalidAmountMsg else err
                                    }
                                )
                            },
                            enabled = !isSaving,
                            shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                            } else {
                                Icon(Icons.Default.Save, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.receipt_save_now),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScanningImagePreview(imageUri: Uri) {
    val transition = rememberInfiniteTransition(label = "scanner_bar")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scanner_y"
    )
    val primaryColor = MaterialTheme.colorScheme.primary
    val previewHeight = 200.dp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(previewHeight)
            .clip(RoundedCornerShape(12.dp))
    ) {
        AsyncImage(
            model = imageUri,
            contentDescription = stringResource(R.string.receipt_scanning_status),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .offset(y = (previewHeight - 4.dp) * progress)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, primaryColor, Color.Transparent)
                    )
                )
        )
    }
}

private fun createTempReceiptUri(context: Context): Uri {
    val cutoff = System.currentTimeMillis() - 24L * 60 * 60 * 1000
    context.cacheDir.listFiles { file ->
        file.name.startsWith("receipt_") && file.name.endsWith(".jpg") && file.lastModified() < cutoff
    }?.forEach { it.delete() }

    val file = File(context.cacheDir, "receipt_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(
        context,
        "${context.packageName}.provider",
        file
    )
}