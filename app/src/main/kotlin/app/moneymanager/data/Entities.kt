package app.moneymanager.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "people")
data class PersonEntity(
    @PrimaryKey val id: String,
    val name: String,
    val phone: String? = null,
    val label: String? = null,
    val notes: String? = null,
    val archived: Boolean = false,
    val avatar: String? = null
)

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String,
    val sortOrder: Int = 0,
    val archived: Boolean = false
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val kind: String,
    val icon: String,
    val colorHex: String,
    val sortOrder: Int = 0,
    val archived: Boolean = false
)

@Entity(
    tableName = "transactions",
    indices = [Index("dateTime"), Index("allocationId"), Index("debtId"), Index("goalId"), Index("personId")]
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    val type: String,
    val amount: String,
    val currency: String,
    val dateTime: String,
    val description: String = "",
    val categoryId: String? = null,
    val personId: String? = null,
    val accountId: String? = null,
    val toAccountId: String? = null,
    val allocationId: String? = null,
    val debtId: String? = null,
    val goalId: String? = null,
    val groupId: String? = null,
    val notes: String = "",
    val receiptUri: String? = null
)

@Entity(tableName = "allocations", indices = [Index("personId"), Index("receivedAt")])
data class AllocationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val originalAmount: String,
    val currency: String,
    val receivedAt: String,
    val personId: String? = null,
    val kind: String,
    val status: String,
    val accountId: String? = null,
    val categoryId: String? = null,
    val purpose: String = "",
    val notes: String = ""
)

@Entity(tableName = "debts", indices = [Index("personId")])
data class DebtEntity(
    @PrimaryKey val id: String,
    val personId: String? = null,
    val direction: String,
    val originalAmount: String,
    val currency: String,
    val createdAt: String,
    val dueDate: String? = null,
    val description: String = "",
    val interestRate: String? = null,
    val archived: Boolean = false,
    val notes: String = ""
)

@Entity(tableName = "budgets")
data class BudgetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val categoryId: String? = null,
    val limitAmount: String,
    val currency: String,
    val period: String,
    val customStart: String? = null,
    val customEnd: String? = null,
    val includeEntrusted: Boolean = false,
    val thresholds: String = "75,90,100",
    val archived: Boolean = false
)

@Entity(tableName = "goals")
data class GoalEntity(
    @PrimaryKey val id: String,
    val name: String,
    val icon: String = "savings",
    val target: String,
    val currency: String,
    val targetDate: String? = null,
    val description: String = "",
    val status: String = "ACTIVE"
)

@Entity(tableName = "notes", primaryKeys = ["scope"])
data class NoteEntity(val scope: String, val text: String)

@Entity(tableName = "exchange_rates")
data class ExchangeRateEntity(
    @PrimaryKey val id: String,
    val fromCurrency: String,
    val toCurrency: String,
    val rate: String,
    val asOf: String,
    val source: String = "manual"
)

@Entity(tableName = "recurring")
data class RecurringEntity(
    @PrimaryKey val id: String,
    val type: String,
    val amount: String,
    val currency: String,
    val description: String,
    val categoryId: String?,
    val every: String,
    val start: String,
    val next: String,
    val paused: Boolean,
    val accountId: String? = null
)
