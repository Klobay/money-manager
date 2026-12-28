package app.moneymanager.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        PersonEntity::class, AccountEntity::class, CategoryEntity::class, TransactionEntity::class,
        AllocationEntity::class, DebtEntity::class, BudgetEntity::class, GoalEntity::class,
        NoteEntity::class, ExchangeRateEntity::class, RecurringEntity::class
    ],
    version = 3,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun allocations(): AllocationDao
    abstract fun transactions(): TransactionDao
    abstract fun people(): PersonDao
    abstract fun debts(): DebtDao
    abstract fun directory(): DirectoryDao
    abstract fun recurring(): RecurringDao
}

val Migration1To2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `recurring` (`id` TEXT NOT NULL, `type` TEXT NOT NULL, `amount` TEXT NOT NULL, `currency` TEXT NOT NULL, " +
                "`description` TEXT NOT NULL, `categoryId` TEXT, `every` TEXT NOT NULL, `start` TEXT NOT NULL, `next` TEXT NOT NULL, " +
                "`paused` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        )
    }
}

val Migration2To3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `people` ADD COLUMN `avatar` TEXT")
        db.execSQL("ALTER TABLE `recurring` ADD COLUMN `accountId` TEXT")
    }
}

val Migrations = arrayOf(Migration1To2, Migration2To3)
