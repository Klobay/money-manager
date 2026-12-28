package app.moneymanager.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AllocationDao {
    @Query("SELECT * FROM allocations ORDER BY receivedAt DESC")
    fun observeAll(): Flow<List<AllocationEntity>>

    @Query("SELECT * FROM allocations WHERE id = :id")
    suspend fun get(id: String): AllocationEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: AllocationEntity): Long

    @Update
    suspend fun update(entity: AllocationEntity)

    @Query("DELETE FROM allocations WHERE id = :id")
    suspend fun delete(id: String)

    @Query("UPDATE allocations SET personId = NULL WHERE personId = :personId")
    suspend fun clearPerson(personId: String)
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY dateTime DESC, id")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE allocationId = :allocationId ORDER BY dateTime DESC, id")
    suspend fun forAllocation(allocationId: String): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE debtId = :debtId")
    suspend fun forDebt(debtId: String): List<TransactionEntity>

    @Query("DELETE FROM transactions WHERE goalId = :goalId")
    suspend fun deleteForGoal(goalId: String)

    @Query("SELECT * FROM transactions ORDER BY dateTime DESC, id")
    suspend fun all(): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(entities: List<TransactionEntity>)

    @Update
    suspend fun update(entity: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM transactions WHERE allocationId = :allocationId")
    suspend fun deleteForAllocation(allocationId: String)

    @Query("DELETE FROM transactions WHERE debtId = :debtId")
    suspend fun deleteForDebt(debtId: String)

    @Query("UPDATE transactions SET personId = NULL WHERE personId = :personId")
    suspend fun clearPerson(personId: String)
}

@Dao
interface PersonDao {
    @Query("SELECT * FROM people WHERE archived = 0 ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<PersonEntity>>

    @Query("SELECT * FROM people WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun findByName(name: String): PersonEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: PersonEntity): Long

    @Query("SELECT * FROM people")
    suspend fun all(): List<PersonEntity>

    @Query("DELETE FROM people WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface DebtDao {
    @Query("SELECT * FROM debts ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DebtEntity>>

    @Query("SELECT * FROM debts WHERE id = :id")
    suspend fun get(id: String): DebtEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: DebtEntity): Long

    @Update
    suspend fun update(entity: DebtEntity)

    @Query("DELETE FROM debts WHERE id = :id")
    suspend fun delete(id: String)

    @Query("UPDATE debts SET personId = NULL WHERE personId = :personId")
    suspend fun clearPerson(personId: String)
}

@Dao
interface DirectoryDao {
    @Query("SELECT * FROM categories WHERE archived = 0 ORDER BY sortOrder, name")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM accounts ORDER BY sortOrder, name")
    fun observeAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM budgets WHERE archived = 0 ORDER BY name COLLATE NOCASE")
    fun observeBudgets(): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM goals ORDER BY name COLLATE NOCASE")
    fun observeGoals(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM categories ORDER BY sortOrder, name")
    fun observeAllCategories(): Flow<List<CategoryEntity>>

    @Query("DELETE FROM budgets WHERE id = :id")
    suspend fun deleteBudget(id: String)

    @Query("DELETE FROM goals WHERE id = :id")
    suspend fun deleteGoal(id: String)

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun categoryCount(): Int

    @Query("SELECT accountId FROM transactions WHERE accountId IS NOT NULL UNION SELECT toAccountId FROM transactions WHERE toAccountId IS NOT NULL UNION SELECT accountId FROM allocations WHERE accountId IS NOT NULL")
    suspend fun usedAccounts(): List<String>

    @Query("SELECT * FROM categories ORDER BY sortOrder, name") suspend fun categories(): List<CategoryEntity>
    @Query("SELECT * FROM accounts ORDER BY sortOrder, name") suspend fun accounts(): List<AccountEntity>
    @Query("SELECT * FROM debts") suspend fun debts(): List<DebtEntity>
    @Query("SELECT * FROM budgets WHERE archived = 0") suspend fun liveBudgets(): List<BudgetEntity>
    @Query("SELECT * FROM budgets") suspend fun budgets(): List<BudgetEntity>
    @Query("SELECT * FROM goals") suspend fun goals(): List<GoalEntity>
    @Query("SELECT * FROM notes") suspend fun notes(): List<NoteEntity>
    @Query("SELECT * FROM exchange_rates") suspend fun rates(): List<ExchangeRateEntity>
    @Query("SELECT * FROM allocations") suspend fun allocations(): List<AllocationEntity>

    @Query(
        "SELECT EXISTS(SELECT 1 FROM allocations) OR EXISTS(SELECT 1 FROM transactions) OR EXISTS(SELECT 1 FROM debts) OR " +
            "EXISTS(SELECT 1 FROM goals) OR EXISTS(SELECT 1 FROM budgets) OR EXISTS(SELECT 1 FROM people)"
    )
    suspend fun hasUserData(): Boolean

    @Query("DELETE FROM transactions") suspend fun clearTransactions()
    @Query("DELETE FROM allocations") suspend fun clearAllocations()
    @Query("DELETE FROM debts") suspend fun clearDebts()
    @Query("DELETE FROM goals") suspend fun clearGoals()
    @Query("DELETE FROM budgets") suspend fun clearBudgets()
    @Query("DELETE FROM notes") suspend fun clearNotes()
    @Query("DELETE FROM exchange_rates") suspend fun clearRates()
    @Query("DELETE FROM people") suspend fun clearPeople()
    @Query("DELETE FROM categories") suspend fun clearCategories()
    @Query("DELETE FROM accounts") suspend fun clearAccounts()

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertCategories(items: List<CategoryEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAccounts(items: List<AccountEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertPeople(items: List<PersonEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertDebts(items: List<DebtEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertBudgets(items: List<BudgetEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertGoals(items: List<GoalEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertNotes(items: List<NoteEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertRates(items: List<ExchangeRateEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAllocations(items: List<AllocationEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertTransactions(items: List<TransactionEntity>)
}

@Dao
interface RecurringDao {
    @Query("SELECT * FROM recurring ORDER BY next, id")
    fun observeAll(): Flow<List<RecurringEntity>>

    @Query("SELECT * FROM recurring")
    suspend fun all(): List<RecurringEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(items: List<RecurringEntity>)

    @Query("DELETE FROM recurring WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM recurring")
    suspend fun clear()
}
