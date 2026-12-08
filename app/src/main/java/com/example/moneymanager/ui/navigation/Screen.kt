package com.example.moneymanager.ui.navigation


sealed class Screen(val route: String) {
    // Auth screens
    object Login : Screen("login_screen")
    object Register : Screen("register_screen")
    object Onboarding : Screen("onboarding_screen")
    
    // Main app screens
    object Dashboard : Screen("dashboard_screen")
    object Transactions : Screen("transactions_screen") {
        const val routeWithArgs = "transactions_screen?tab={tab}"
        fun createRoute(tab: String = "transactions"): String = "transactions_screen?tab=$tab"
    }
    object AddTransaction : Screen("add_transaction_screen")
    object EditTransaction : Screen("edit_transaction_screen/{transactionId}") {
        fun createRoute(transactionId: String): String {
            return "edit_transaction_screen/$transactionId"
        }
    }
    object Categories : Screen("categories_screen")
    object Profile : Screen("profile_screen")
    object Statistics : Screen("statistics")
    object Budgets : Screen("budgets_screen")
    object Chat : Screen("chat_screen")
    object RecurringTransactions : Screen("recurring_transactions_screen")
    object FinancialDna : Screen("financial_dna_screen")
    object Notifications : Screen("notifications_screen")
    object BankAccounts : Screen("bank_accounts_screen")
    object BankDetail : Screen("bank_detail_screen/{bankAccountId}") {
        const val routeWithArgs = "bank_detail_screen/{bankAccountId}?confirmChangeId={confirmChangeId}"
        fun createRoute(bankAccountId: String, confirmChangeId: String = ""): String =
            if (confirmChangeId.isBlank()) {
                "bank_detail_screen/$bankAccountId"
            } else {
                "bank_detail_screen/$bankAccountId?confirmChangeId=$confirmChangeId"
            }
    }
    object BankSandbox : Screen("bank_sandbox_screen") {
        const val routeWithArgs = "bank_sandbox_screen?bankAccountId={bankAccountId}"
        fun createRoute(bankAccountId: String = ""): String = "bank_sandbox_screen?bankAccountId=$bankAccountId"
    }
    object BankSyncSettings : Screen("bank_sync_settings_screen")
}
