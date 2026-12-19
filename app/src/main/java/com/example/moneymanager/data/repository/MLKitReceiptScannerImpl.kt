package com.example.moneymanager.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Log
import com.example.moneymanager.domain.model.ReceiptData
import com.example.moneymanager.domain.model.ReceiptItem
import com.example.moneymanager.domain.parser.ReceiptParserEngine
import com.example.moneymanager.domain.repository.ReceiptScannerService
import com.google.gson.JsonParser
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.roundToInt

@Singleton
class MLKitReceiptScannerImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val geminiRepository: GeminiRepository,
    private val parserEngine: ReceiptParserEngine
) : ReceiptScannerService {

    companion object {
        private const val TAG = "ReceiptScanner"
        private const val MAX_IMAGE_DIMENSION = 1600
    }

    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    override suspend fun scanReceipt(imageUri: Uri): Result<ReceiptData> =
        withContext(Dispatchers.IO) {
            try {
                // 1. Try Gemini Multimodal Vision first when API key is configured
                if (geminiRepository.isAvailable) {
                    val bitmap = loadScaledBitmap(imageUri)
                    if (bitmap != null) {
                        try {
                            val aiResult = scanWithGeminiVision(bitmap)
                            if (aiResult != null && aiResult.totalAmount > 0.0) {
                                Log.d(TAG, "Receipt parsed via Gemini Vision: ${aiResult.merchantName} -${aiResult.totalAmount}")
                                return@withContext Result.success(aiResult)
                            }
                        } finally {
                            if (!bitmap.isRecycled) bitmap.recycle()
                        }
                    }
                    Log.w(TAG, "Gemini Vision returned incomplete result, falling back to ML Kit")
                }

                // 2. Fallback: Offline ML Kit OCR + Local ReceiptParserEngine
                scanWithMlKitFallback(imageUri)
            } catch (e: Exception) {
                Log.e(TAG, "scanReceipt failed", e)
                Result.failure(e)
            }
        }

    private suspend fun scanWithGeminiVision(bitmap: Bitmap): ReceiptData? {
        val prompt = """
            Analyze this receipt / bill image (Vietnamese or English) and extract structured transaction data.
            Return ONLY a valid JSON object matching this exact schema:
            {
              "merchantName": "Store or restaurant name at the top (NOT 'PHIẾU TẠM TÍNH', 'HÓA ĐƠN', address, or receipt number)",
              "totalAmount": 510000,
              "currency": "VND",
              "date": "YYYY-MM-DD",
              "category": "One of: Ăn uống, Mua sắm, Di chuyển, Hóa đơn, Giải trí, Sức khỏe, Khác",
              "paymentMethod": "Tiền mặt | Thẻ | Chuyển khoản | ''",
              "items": [
                {
                  "name": "Item name",
                  "quantity": 1,
                  "unitPrice": 115000,
                  "price": 115000
                }
              ],
              "confidenceScore": 0.95
            }

            Strict rules:
            1. totalAmount MUST be the final payable total ("Tổng cộng", "Thành tiền", "Tổng thanh toán", "Total"). NEVER use receipt IDs ("Số: ..."), phone numbers, table numbers, or cash change.
            2. For VND, parse thousand separators ("510.000" or "510,000") as a plain number 510000.
            3. If date is missing or unclear, return "".
            4. Extract every purchased line item accurately with quantity, unitPrice, and total price.
        """.trimIndent()

        val rawResponse = geminiRepository.generateFromImage(
            bitmap = bitmap,
            prompt = prompt,
            isJsonMode = true
        ).getOrNull() ?: return null

        return parseGeminiJson(rawResponse)
    }

    private fun parseGeminiJson(rawJson: String): ReceiptData? {
        return try {
            val cleaned = rawJson.trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()

            val obj = JsonParser.parseString(cleaned).asJsonObject
            val merchantName = obj.get("merchantName")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
            val totalAmount = obj.get("totalAmount")?.takeIf { !it.isJsonNull }?.asDouble ?: 0.0
            val currency = obj.get("currency")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty().ifBlank { "VND" }
            val date = obj.get("date")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
            val category = obj.get("category")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty().ifBlank { "Khác" }
            val paymentMethod = obj.get("paymentMethod")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
            val confidence = obj.get("confidenceScore")?.takeIf { !it.isJsonNull }?.asFloat ?: 0.9f

            val items = mutableListOf<ReceiptItem>()
            val itemsArray = obj.getAsJsonArray("items")
            itemsArray?.forEach { elem ->
                if (elem.isJsonObject) {
                    val itemObj = elem.asJsonObject
                    val name = itemObj.get("name")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
                    val qty = itemObj.get("quantity")?.takeIf { !it.isJsonNull }?.asInt?.coerceAtLeast(1) ?: 1
                    val total = itemObj.get("price")?.takeIf { !it.isJsonNull }?.asDouble ?: 0.0
                    val unit = itemObj.get("unitPrice")?.takeIf { !it.isJsonNull }?.asDouble
                        ?: if (qty > 0) total / qty else total
                    if (name.isNotBlank() && total > 0.0) {
                        items.add(
                            ReceiptItem(
                                name = name,
                                quantity = qty,
                                unitPrice = unit,
                                totalPrice = total
                            )
                        )
                    }
                }
            }

            val resolvedTotal = if (totalAmount > 0.0) totalAmount else items.sumOf { it.totalPrice }

            ReceiptData(
                merchantName = merchantName,
                totalAmount = resolvedTotal,
                currency = currency,
                date = date,
                category = category,
                type = "expense",
                paymentMethod = paymentMethod,
                items = items,
                rawText = cleaned,
                confidenceScore = confidence.coerceIn(0f, 1f)
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse Gemini Vision JSON: ${e.message}")
            null
        }
    }

    private suspend fun scanWithMlKitFallback(imageUri: Uri): Result<ReceiptData> {
        val inputImage = InputImage.fromFilePath(context, imageUri)
        val visionText = recognizer.process(inputImage).await()
        val rawText = visionText.text.trim()

        if (rawText.isBlank()) {
            return Result.failure(IllegalStateException("NO_TEXT_DETECTED"))
        }
        return Result.success(parserEngine.parse(rawText))
    }

    private fun loadScaledBitmap(uri: Uri): Bitmap? {
        return try {
            val rawBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val maxSide = max(info.size.width, info.size.height)
                    if (maxSide > MAX_IMAGE_DIMENSION) {
                        val scale = MAX_IMAGE_DIMENSION.toFloat() / maxSide
                        decoder.setTargetSize(
                            (info.size.width * scale).roundToInt(),
                            (info.size.height * scale).roundToInt()
                        )
                    }
                }
            } else {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            } ?: return null

            val maxSide = max(rawBitmap.width, rawBitmap.height)
            if (maxSide <= MAX_IMAGE_DIMENSION) {
                rawBitmap
            } else {
                val scale = MAX_IMAGE_DIMENSION.toFloat() / maxSide
                val scaled = Bitmap.createScaledBitmap(
                    rawBitmap,
                    (rawBitmap.width * scale).roundToInt(),
                    (rawBitmap.height * scale).roundToInt(),
                    true
                )
                if (scaled != rawBitmap && !rawBitmap.isRecycled) rawBitmap.recycle()
                scaled
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not decode receipt bitmap: ${e.message}")
            null
        }
    }
}