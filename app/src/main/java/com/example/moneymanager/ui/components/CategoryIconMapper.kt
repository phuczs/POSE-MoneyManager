package com.example.moneymanager.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.ui.graphics.vector.ImageVector
import java.util.Locale

private data class IconRule(
    val keywords: List<String>,
    val icon: ImageVector
)

private val transactionIconRules = listOf(
    IconRule(
        keywords = listOf("cafe", "coffee", "cà phê", "ca phe", "highlands", "starbucks", "phuc long", "trà sữa", "tra sua", "matcha"),
        icon = Icons.Default.LocalCafe
    ),
    IconRule(
        keywords = listOf("ăn", "uống", "food", "drink", "restaurant", "dining", "cơm", "com ", "phở", "pho", "bún", "bun", "bữa", "nhà hàng", "kfc", "pizza"),
        icon = Icons.Default.Restaurant
    ),
    IconRule(
        keywords = listOf("grocer", "siêu thị", "sieu thi", "chợ", "cho ", "winmart", "vinmart", "bách hóa", "bach hoa", "coopmart"),
        icon = Icons.Default.ShoppingCart
    ),
    IconRule(
        keywords = listOf("grab", "taxi", "car", "transport", "di chuyển", "di chuyen", "đi lại", "di lai", "xăng", "xang", "petrol", "bus", "gửi xe", "gui xe", "xe "),
        icon = Icons.Default.DirectionsCar
    ),
    IconRule(
        keywords = listOf("flight", "máy bay", "may bay", "travel", "du lịch", "du lich", "hotel", "khách sạn"),
        icon = Icons.Default.Flight
    ),
    IconRule(
        keywords = listOf("shop", "mua sắm", "mua sam", "shopee", "lazada", "tiki", "sendo", "quần áo", "fashion", "uniqlo", "zara"),
        icon = Icons.Default.ShoppingBag
    ),
    IconRule(
        keywords = listOf("wifi", "internet", "mạng", "mang", "fpt", "vnpt", "viettel", "4g", "5g"),
        icon = Icons.Default.Wifi
    ),
    IconRule(
        keywords = listOf("điện", "dien", "nước", "nuoc", "evn", "gas", "bill", "hóa đơn", "hoa don", "utilit", "sinh hoạt"),
        icon = Icons.Default.Bolt
    ),
    IconRule(
        keywords = listOf("nhà", "nha", "rent", "thuê", "thue", "trọ", "tro", "home", "phòng"),
        icon = Icons.Default.Home
    ),
    IconRule(
        keywords = listOf("entertain", "giải trí", "giai tri", "netflix", "spotify", "movie", "phim", "cinema", "game", "chơi"),
        icon = Icons.Default.Movie
    ),
    IconRule(
        keywords = listOf("health", "y tế", "y te", "sức khỏe", "suc khoe", "bệnh viện", "thuốc", "thuoc", "pharmacy", "nha khoa", "gym"),
        icon = Icons.Default.LocalHospital
    ),
    IconRule(
        keywords = listOf("edu", "học", "hoc", "sách", "sach", "book", "course", "trường"),
        icon = Icons.Default.School
    ),
    IconRule(
        keywords = listOf("salary", "lương", "luong", "payroll", "thu nhập", "thu nhap"),
        icon = Icons.Default.Payments
    ),
    IconRule(
        keywords = listOf("bonus", "thưởng", "thuong", "gift", "quà", "qua", "lì xì", "li xi"),
        icon = Icons.Default.CardGiftcard
    ),
    IconRule(
        keywords = listOf("invest", "đầu tư", "dau tu", "lãi", "lai", "tiết kiệm", "tiet kiem", "saving"),
        icon = Icons.AutoMirrored.Filled.TrendingUp
    ),
    IconRule(
        keywords = listOf("refund", "hoàn tiền", "hoan tien", "cashback"),
        icon = Icons.Default.CurrencyExchange
    ),
    IconRule(
        keywords = listOf("bank", "ngân hàng", "ngan hang", "chuyển khoản", "chuyen khoan", "atm"),
        icon = Icons.Default.AccountBalance
    )
)

/**
 * Resolves a lively, context-aware vector icon from a transaction's [category],
 * [description], and [type] ("income" or "expense") instead of generic arrows.
 */
fun resolveTransactionIcon(
    category: String,
    description: String = "",
    type: String = "expense"
): ImageVector {
    val combined = "${description.trim()} ${category.trim()}".lowercase(Locale.ROOT)
    for (rule in transactionIconRules) {
        if (rule.keywords.any { combined.contains(it) }) {
            return rule.icon
        }
    }
    return if (type.equals("income", ignoreCase = true)) {
        Icons.Default.Savings
    } else {
        Icons.AutoMirrored.Filled.ReceiptLong
    }
}
