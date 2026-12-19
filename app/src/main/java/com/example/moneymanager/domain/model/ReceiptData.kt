package com.example.moneymanager.domain.model

data class ReceiptData(
    val merchantName: String = "",
    val totalAmount: Double = 0.0,
    val currency: String = "VND",
    val date: String = "", // yyyy-MM-dd
    val category: String = "",
    val type: String = "expense",
    val paymentMethod: String = "",
    val items: List<ReceiptItem> = emptyList(),
    val rawText: String = "",
    val confidenceScore: Float = 0f
)