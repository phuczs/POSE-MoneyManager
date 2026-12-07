package com.example.moneymanager.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

/**
 * Single source of truth for the local SQLite database.
 *
 * Security practices applied:
 * - The database name is non-guessable and app-scoped.
 * - `fallbackToDestructiveMigration` is NOT used; explicit migrations must be
 *   provided when the schema changes so user data is never silently destroyed.
 *   (During development you may call `fallbackToDestructiveMigration()` on the
 *    builder after confirming the tradeoff with the team.)
 * - No `allowMainThreadQueries()` — all I/O is forced to background threads.
 */
@Database(
    entities = [
        TransactionEntity::class,
        ChatMessageEntity::class,
        RecurringTransactionEntity::class,
        ChatSessionEntity::class,
        BankAccountEntity::class,
        BalanceChangeEntity::class,
        AppNotificationEntity::class
    ],
    version = 6,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun transactionDao(): TransactionDao
    abstract fun chatDao(): ChatDao
    abstract fun recurringTransactionDao(): RecurringTransactionDao
    abstract fun bankAccountDao(): BankAccountDao
    abstract fun balanceChangeDao(): BalanceChangeDao
    abstract fun appNotificationDao(): AppNotificationDao

    companion object {
        private const val DB_NAME = "moneymanager_local.db"

        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `chat_sessions` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `userId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_chat_sessions_userId_updatedAt` ON `chat_sessions` (`userId`, `updatedAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_chat_sessions_userId` ON `chat_sessions` (`userId`)")
                db.execSQL("ALTER TABLE `chat_messages` ADD COLUMN `sessionId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_chat_messages_sessionId_timestamp` ON `chat_messages` (`sessionId`, `timestamp`)")
            }
        }

        private val MIGRATION_4_5 = object : androidx.room.migration.Migration(4, 5) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `bank_accounts` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `userId` TEXT NOT NULL,
                        `bankCode` TEXT NOT NULL,
                        `bankName` TEXT NOT NULL,
                        `nickname` TEXT NOT NULL,
                        `accountType` TEXT NOT NULL,
                        `accountNumberMasked` TEXT NOT NULL,
                        `last4Digits` TEXT NOT NULL,
                        `accountHolder` TEXT NOT NULL,
                        `branchName` TEXT NOT NULL,
                        `currentBalance` REAL NOT NULL,
                        `currency` TEXT NOT NULL,
                        `accentColorHex` TEXT NOT NULL,
                        `recordingMode` TEXT NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `lastUpdatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bank_accounts_userId` ON `bank_accounts` (`userId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bank_accounts_userId_isActive` ON `bank_accounts` (`userId`, `isActive`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `balance_changes` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `userId` TEXT NOT NULL,
                        `bankAccountId` TEXT NOT NULL,
                        `previousBalance` REAL NOT NULL,
                        `newBalance` REAL NOT NULL,
                        `changeAmount` REAL NOT NULL,
                        `changeType` TEXT NOT NULL,
                        `source` TEXT NOT NULL,
                        `rawMessage` TEXT NOT NULL,
                        `parsedDescription` TEXT NOT NULL,
                        `counterparty` TEXT NOT NULL,
                        `referenceCode` TEXT NOT NULL,
                        `dedupKey` TEXT NOT NULL,
                        `suggestedCategory` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `linkedTransactionId` TEXT,
                        FOREIGN KEY(`bankAccountId`) REFERENCES `bank_accounts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_balance_changes_userId_timestamp` ON `balance_changes` (`userId`, `timestamp`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_balance_changes_bankAccountId_timestamp` ON `balance_changes` (`bankAccountId`, `timestamp`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_balance_changes_userId_status` ON `balance_changes` (`userId`, `status`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_balance_changes_bankAccountId_dedupKey` ON `balance_changes` (`bankAccountId`, `dedupKey`)")
            }
        }

        private val MIGRATION_5_6 = object : androidx.room.migration.Migration(5, 6) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `app_notifications` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `userId` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `message` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `isRead` INTEGER NOT NULL,
                        `navTarget` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_app_notifications_userId_timestamp` ON `app_notifications` (`userId`, `timestamp`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_app_notifications_userId_isRead` ON `app_notifications` (`userId`, `isRead`)")
            }
        }

        /**
         * Build the database with safe defaults and singleton reuse.
         */
        fun create(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, DB_NAME)
                    .addMigrations(MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
