package com.example.moneymanager.domain.model

data class MonitoredBankApp(
    val packageName: String,
    val bankCode: String,
    val displayName: String
)

/**
 * Registry of supported Vietnamese banking & e-wallet Android packages
 * monitored via [android.service.notification.NotificationListenerService].
 */
object BankAppRegistry {

    const val SHELL_TEST_PACKAGE = "com.android.shell"

    val supportedApps: List<MonitoredBankApp> = listOf(
        MonitoredBankApp("com.VCB", "VCB", "VCB Digibank"),
        MonitoredBankApp("vn.com.techcombank.bb.app", "TCB", "Techcombank Mobile"),
        MonitoredBankApp("com.mbmobile", "MB", "MB Bank"),
        MonitoredBankApp("com.vnpay.bidv", "BIDV", "BIDV SmartBanking"),
        MonitoredBankApp("com.vietinbank.ipay", "CTG", "VietinBank iPay"),
        MonitoredBankApp("com.tpb.mb.gprsandroid", "TPB", "TPBank Mobile"),
        MonitoredBankApp("mobile.acb.com.vn", "ACB", "ACB ONE"),
        MonitoredBankApp("com.vnpay.vpbankonline", "VPB", "VPBank NEO"),
        MonitoredBankApp("com.mservice.momotransfer", "MOMO", "MoMo"),
        MonitoredBankApp("vn.com.vng.zalopay", "ZLP", "ZaloPay")
    )

    val defaultMonitoredPackages: Set<String> =
        supportedApps.map { it.packageName }.toSet()

    fun findByPackage(packageName: String): MonitoredBankApp? =
        supportedApps.firstOrNull { it.packageName.equals(packageName, ignoreCase = false) }
}
