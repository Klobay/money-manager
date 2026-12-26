package app.moneymanager.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.moneymanager.MoneyManagerApp
import app.moneymanager.data.CategoryEntity
import app.moneymanager.data.FinanceRepository
import app.moneymanager.data.PersonEntity
import app.moneymanager.data.SaveResult
import app.moneymanager.domain.Allocation
import app.moneymanager.domain.Budget
import app.moneymanager.domain.BudgetEngine
import app.moneymanager.domain.BudgetProgress
import app.moneymanager.domain.CategoryShare
import app.moneymanager.domain.Debt
import app.moneymanager.domain.DebtEngine
import app.moneymanager.domain.DebtSummary
import app.moneymanager.domain.Goal
import app.moneymanager.domain.GoalEngine
import app.moneymanager.domain.GoalProgress
import app.moneymanager.domain.Insights
import app.moneymanager.domain.Ledger
import app.moneymanager.domain.Lookup
import app.moneymanager.domain.MonthComparison
import app.moneymanager.domain.PersonEngine
import app.moneymanager.domain.PersonSummary
import app.moneymanager.domain.PersonalSummary
import app.moneymanager.domain.DateRange
import app.moneymanager.domain.Periods
import app.moneymanager.domain.PeriodKind
import app.moneymanager.domain.Transaction
import app.moneymanager.domain.TrendPoint
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DebtRow(val debt: Debt, val summary: DebtSummary, val personName: String?, val repayments: List<Transaction>)
data class BudgetRow(val budget: Budget, val progress: BudgetProgress, val categoryName: String?)
data class GoalRow(val goal: Goal, val progress: GoalProgress, val history: List<Transaction>)
data class PersonRow(val person: PersonEntity, val summary: PersonSummary)

data class ReportsState(
    val month: YearMonth = YearMonth.now(),
    val personal: PersonalSummary? = null,
    val shares: List<CategoryShare> = emptyList(),
    val comparison: Map<String, MonthComparison> = emptyMap(),
    val trend: List<TrendPoint> = emptyList(),
    val hasData: Boolean = false,
    val lookup: Lookup = Lookup(),
    val allocations: List<Allocation> = emptyList(),
    val transactions: List<Transaction> = emptyList()
)

class ManageViewModel(private val repo: FinanceRepository) : ViewModel() {
    private fun <T> kotlinx.coroutines.flow.Flow<T>.share(initial: T) =
        flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

    val debts: StateFlow<List<DebtRow>> = combine(repo.debts, repo.transactions, repo.lookup) { debts, txs, lookup ->
        debts.map { d ->
            DebtRow(d, DebtEngine.summarize(d, txs, LocalDate.now()), d.personId?.let(lookup.people::get), DebtEngine.repayments(d, txs).sortedByDescending { it.dateTime })
        }
    }.share(emptyList())

    val budgets: StateFlow<List<BudgetRow>> = combine(repo.budgets, repo.allocations, repo.transactions, repo.lookup) { budgets, allocs, txs, lookup ->
        budgets.map { b -> BudgetRow(b, BudgetEngine.progress(b, LocalDate.now(), allocs, txs), b.categoryId?.let(lookup.categories::get)) }
    }.share(emptyList())

    val goals: StateFlow<List<GoalRow>> = combine(repo.goals, repo.transactions) { goals, txs ->
        goals.map { g -> GoalRow(g, GoalEngine.progress(g, txs, LocalDate.now()), txs.filter { it.goalId == g.id }.sortedByDescending { it.dateTime }) }
    }.share(emptyList())

    val people: StateFlow<List<PersonRow>> = combine(repo.people, repo.allocations, repo.debts, repo.transactions) { people, allocs, debts, txs ->
        people.map { p -> PersonRow(p, PersonEngine.summarize(p.id, allocs, debts, txs, LocalDate.now())) }
    }.share(emptyList())

    val categories: StateFlow<List<CategoryEntity>> = repo.allCategories.share(emptyList())
    val expenseCategories: StateFlow<List<CategoryEntity>> = repo.categories.combine(repo.lookup) { c, _ -> c.filter { it.kind == "EXPENSE" } }.share(emptyList())

    val reports: StateFlow<ReportsState> = combine(repo.allocations, repo.transactions, repo.debts, repo.lookup) { allocs, txs, debts, lookup ->
        val today = LocalDate.now()
        val month = YearMonth.from(today)
        val range = DateRange(month.atDay(1), month.atEndOfMonth())
        ReportsState(
            month, Ledger.summary(allocs, txs, debts, range, today),
            Insights.categoryBreakdown(allocs, txs, range), Insights.monthOverMonth(allocs, txs, today, today),
            Insights.trend(allocs, txs, month, 6, today), txs.isNotEmpty() || allocs.isNotEmpty(), lookup, allocs, txs
        )
    }.share(ReportsState())

    suspend fun personIdFor(name: String) = repo.personIdForName(name)
    suspend fun createDebt(debt: Debt, principalTxId: String) = repo.createDebt(debt, principalTxId)
    suspend fun repay(tx: Transaction, allowOverpay: Boolean): SaveResult = repo.recordRepayment(tx, allowOverpay)
    fun archiveDebt(id: String, archived: Boolean) = viewModelScope.launch { repo.setDebtArchived(id, archived) }
    fun saveBudget(b: Budget) = viewModelScope.launch { repo.saveBudget(b) }
    fun deleteBudget(id: String) = viewModelScope.launch { repo.deleteBudget(id) }
    fun saveGoal(g: Goal) = viewModelScope.launch { repo.saveGoal(g) }
    fun deleteGoal(id: String) = viewModelScope.launch { repo.deleteGoal(id) }
    suspend fun goalTx(tx: Transaction) = repo.addGoalTransaction(tx)
    fun savePerson(p: PersonEntity) = viewModelScope.launch { repo.savePerson(p) }
    fun deletePerson(id: String) = viewModelScope.launch { repo.deletePerson(id) }
    fun deleteDebt(id: String) = viewModelScope.launch { repo.deleteDebt(id) }
    fun saveCategory(c: CategoryEntity) = viewModelScope.launch { repo.saveCategory(c) }
}

val ManageFactory = viewModelFactory {
    initializer { ManageViewModel((this[APPLICATION_KEY] as MoneyManagerApp).repository) }
}
