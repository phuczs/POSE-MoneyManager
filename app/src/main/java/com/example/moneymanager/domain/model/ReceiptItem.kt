package com.example.moneymanager.domain.model

import com.google.gson.annotations.SerializedName

data class ReceiptItem(
    val name: String,
    val quantity: Int = 1,
    val unitPrice: Double = 0.0,
    @SerializedName("price")
    val totalPrice: Double = unitPrice * quantity
)