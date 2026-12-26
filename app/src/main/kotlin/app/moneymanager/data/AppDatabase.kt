package app.moneymanager.data

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        PersonEntity::class, AccountEntity::class, CategoryEntity::class, TransactionEntity::class,
        AllocationEntity::class, DebtEntity::class, BudgetEntity::class, GoalEntity::class,
        NoteEntity::class, ExchangeRateEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun allocations(): AllocationDao
    abstract fun transactions(): TransactionDao
    abstract fun people(): PersonDao
    abstract fun debts(): DebtDao
    abstract fun directory(): DirectoryDao
}
