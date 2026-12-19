package com.example.moneymanager.domain.repository

import android.net.Uri
import com.example.moneymanager.domain.model.ReceiptData

interface ReceiptScannerService {
    suspend fun scanReceipt(imageUri: Uri): Result<ReceiptData>
}