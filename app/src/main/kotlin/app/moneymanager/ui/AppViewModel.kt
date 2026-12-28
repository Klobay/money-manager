package app.moneymanager.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.moneymanager.MoneyManagerApp
import app.moneymanager.data.Books
import app.moneymanager.data.CategoryEntity
import app.moneymanager.data.PersonEntity
import app.moneymanager.data.SettingsStore
import app.moneymanager.domain.*
import java.math.BigDecimal
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AllocationView(val allocation: Allocation, val summary: AllocationSummary, val person: PersonEntity?) {
    val personName: String? get() = person?.name
}

class HomeState(
    val available: CurrencyTotals,
    val income: CurrencyTotals,
    val spent: CurrencyTotals,
    val allocations: List<AllocationView>,
    val recent: List<Transaction>,
    val empty: Boolean
)

data class ActivityFilter(val month: YearMonth? = null, val personId: String? = null, val categoryId: String? = null) {
    val on: Boolean get() = month != null || personId != null || categoryId != null
}

class ActivityState(val days: List<DaySummary>, val hasAny: Boolean)

class DebtView(val debt: Debt, val summary: DebtSummary, val person: PersonEntity?, val repayments: List<Transaction>) {
    val personName: String? get() = person?.name
}

class BudgetView(val budget: Budget, val progress: BudgetProgress, val category: CategoryEntity?)

class GoalView(val goal: Goal, val progress: GoalProgress, val history: List<Transaction>)

class PersonView(val person: PersonEntity, val summary: PersonSummary)

enum class Span(val label: String, val count: Int) { WEEKS("Weeks", 8), MONTHS("Months", 6), YEARS("Years", 5) }

data class ReportQuery(val span: Span = Span.MONTHS, val index: Int = Span.MONTHS.count - 1, val currency: String? = null)

class ReportState(
    val query: ReportQuery,
    val currency: String,
    val currencies: List<String>,
    val ranges: List<DateRange>,
    val totals: List<BigDecimal>,
    val shares: List<CategoryShare>,
    val income: BigDecimal,
    val entrustedSpent: BigDecimal,
    val held: BigDecimal,
    val hasData: Boolean
) {
    val index: Int get() = query.index.coerceIn(totals.indices)
}

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(val app: MoneyManagerApp) : ViewModel() {
    private val repo = app.repository
    val settings = app.settings

    private fun <T> Flow<T>.keep(): StateFlow<T?> =
        flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val prefs = settings.prefs.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val books: StateFlow<Books?> = repo.books.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val home: StateFlow<HomeState?> = repo.books.map { b ->
        val today = LocalDate.now()
        val month = YearMonth.from(today)
        val all = Ledger.summary(b.allocations, b.transactions, emptyList(), null, today, b.summaries)
        val now = Ledger.summary(b.allocations, b.transactions, emptyList(), DateRange(month.atDay(1), month.atEndOfMonth()), today, b.summaries)
        HomeState(
            all.availableBalance, now.income, now.personalExpenses, views(b) { it.status == AllocationStatus.ACTIVE },
            b.transactions.take(3), b.allocations.isEmpty() && b.transactions.isEmpty()
        )
    }.keep()

    val finished: StateFlow<List<AllocationView>?> = repo.books.map { b -> views(b) { it.status != AllocationStatus.ACTIVE } }.keep()

    val search = MutableStateFlow("")

    val filter = MutableStateFlow(ActivityFilter())

    val activity: StateFlow<ActivityState?> = combine(repo.books, search, filter) { b, q, f -> Triple(b, q, f) }.mapLatest { (b, q, f) ->
        val lookup = Lookup(b.peopleById.mapValues { it.value.name }, b.categoriesById.mapValues { it.value.name }, b.accountsById.mapValues { it.value.name })
        val range = f.month?.let { DateRange(it.atDay(1), it.atEndOfMonth()) }
        val found = if (q.isBlank() && !f.on) b.transactions
        else TxQuery.apply(b.transactions, TxFilter(range, categoryIds = setOfNotNull(f.categoryId), personIds = setOfNotNull(f.personId), search = q), lookup)
        val received = if (q.isNotBlank() || f.categoryId != null) emptyList()
        else b.allocations.filter { (range == null || it.receivedAt.toLocalDate() in range) && (f.personId == null || it.personId == f.personId) }
        ActivityState(TxQuery.groupByDay(found, b.allocations, received), b.transactions.isNotEmpty() || b.allocations.isNotEmpty())
    }.keep()

    val quickLabels: StateFlow<Map<String, List<String>>> = combine(repo.books, settings.prefs) { b, p ->
        val since = LocalDate.now().minusDays(120)
        fun used(type: TxType) = b.transactions.asSequence()
            .filter { it.type == type && it.date >= since && it.description.length in 1..18 && !it.id.startsWith("repeat-") }
            .groupBy { it.description.trim().lowercase() }.values.sortedByDescending { it.size }.map { it.first().description.trim() }
        fun merge(a: List<String>, more: List<String>) = (a + more).distinctBy { it.lowercase() }.take(6)
        mapOf("EXPENSE" to merge(used(TxType.EXPENSE), p.labels), "INCOME" to merge(used(TxType.INCOME), emptyList()))
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val debts: StateFlow<List<DebtView>?> = repo.books.map { b ->
        val byDebt = b.transactions.filter { it.debtId != null }.groupBy { it.debtId }
        val today = LocalDate.now()
        b.debts.map { d ->
            val txs = byDebt[d.id].orEmpty()
            DebtView(d, DebtEngine.summarize(d, txs, today), d.personId?.let(b.peopleById::get), DebtEngine.repayments(d, txs))
        }
    }.keep()

    val budgets: StateFlow<List<BudgetView>?> = repo.books.map { b ->
        b.budgets.map { BudgetView(it, BudgetEngine.progress(it, LocalDate.now(), b.allocations, b.transactions), it.categoryId?.let(b.categoriesById::get)) }
    }.keep()

    val goals: StateFlow<List<GoalView>?> = repo.books.map { b ->
        val byGoal = b.transactions.filter { it.goalId != null }.groupBy { it.goalId }
        b.goals.map { g -> byGoal[g.id].orEmpty().let { GoalView(g, GoalEngine.progress(g, it, LocalDate.now()), it) } }
    }.keep()

    val people: StateFlow<List<PersonView>?> = repo.books.map { b ->
        b.people.map { PersonView(it, PersonEngine.summarize(it.id, b.allocations, b.debts, b.transactions, LocalDate.now())) }
    }.keep()

    val reportQuery = MutableStateFlow(ReportQuery())

    val report: StateFlow<ReportState?> = combine(repo.books, reportQuery, settings.prefs) { b, q, p -> Triple(b, q, p.homeCurrency) }.mapLatest { (b, q, home) ->
        val today = LocalDate.now()
        val currencies = Money.SUPPORTED.filter { c -> c == home || b.transactions.any { it.currency == c } || b.allocations.any { it.currency == c } }
        val currency = q.currency?.takeIf { it in currencies } ?: home
        val ranges = ranges(q.span, today)
        val range = ranges[q.index.coerceIn(ranges.indices)]
        val summary = Ledger.summary(b.allocations, b.transactions, emptyList(), range, today, b.summaries)
        ReportState(
            q, currency, currencies, ranges, Insights.spending(b.allocations, b.transactions, ranges, currency),
            Insights.categoryBreakdown(b.allocations, b.transactions, range).filter { it.currency == currency },
            summary.income[currency] ?: BigDecimal.ZERO, summary.entrustedSpent[currency] ?: BigDecimal.ZERO,
            summary.entrustedRemaining[currency] ?: BigDecimal.ZERO, b.transactions.isNotEmpty() || b.allocations.isNotEmpty()
        )
    }.keep()

    private fun views(b: Books, keep: (Allocation) -> Boolean) = b.allocations.filter(keep).map { a ->
        AllocationView(a, b.summaries.getValue(a.id), a.personId?.let(b.peopleById::get))
    }

    private fun ranges(span: Span, today: LocalDate): List<DateRange> = (span.count - 1 downTo 0).map { back ->
        when (span) {
            Span.WEEKS -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(back.toLong()).let { DateRange(it, it.plusDays(6)) }
            Span.MONTHS -> YearMonth.from(today).minusMonths(back.toLong()).let { DateRange(it.atDay(1), it.atEndOfMonth()) }
            Span.YEARS -> (today.year - back).let { DateRange(LocalDate.of(it, 1, 1), LocalDate.of(it, 12, 31)) }
        }
    }

    fun setSpan(span: Span) = reportQuery.update { it.copy(span = span, index = span.count - 1) }

    fun edit(block: suspend SettingsStore.() -> Unit) = viewModelScope.launch { settings.block() }

    fun categoryFor(description: String, kind: String): String? {
        val b = books.value ?: return null
        val clean = description.trim()
        b.transactions.firstOrNull { it.categoryId != null && it.description.equals(clean, true) && b.categoriesById[it.categoryId]?.kind == kind }?.let { return it.categoryId }
        return b.categories.firstOrNull { it.kind == kind && !it.archived && it.name.equals(clean, true) }?.id
    }

    fun lastAccount(type: TxType): String {
        val b = books.value ?: return Accounts.DEFAULT
        val last = b.transactions.firstOrNull { it.type == type && it.allocationId == null && !it.id.startsWith("repeat-") }?.accountId
        return b.account(last)?.takeIf { !it.archived }?.id ?: Accounts.DEFAULT
    }

    fun saveAccount(a: Account) = viewModelScope.launch { repo.saveAccount(a) }

    fun setPhoto(p: PersonEntity, uri: android.net.Uri, onFail: () -> Unit) = viewModelScope.launch {
        val avatar = repo.storePhoto(uri)
        if (avatar == null) onFail() else repo.savePerson(p.copy(avatar = avatar))
    }

    fun add(tx: Transaction, onSaved: () -> Unit) = viewModelScope.launch {
        if (tx.type == TxType.EXPENSE && tx.allocationId != null) repo.addAllocationExpense(tx, true) else repo.addTransaction(tx)
        onSaved()
    }

    fun update(tx: Transaction) = viewModelScope.launch { repo.updateTransaction(tx) }

    fun remove(tx: Transaction) = viewModelScope.launch { repo.deleteTransaction(tx.id) }

    fun putBack(tx: Transaction) = viewModelScope.launch { repo.addTransaction(tx) }

    fun receive(allocation: Allocation, person: String, onSaved: () -> Unit) = viewModelScope.launch {
        repo.createAllocation(allocation.copy(personId = repo.personIdForName(person)))
        onSaved()
    }

    fun updateAllocation(a: Allocation, person: String) = viewModelScope.launch { repo.updateAllocation(a, person) }

    fun complete(id: String, option: CloseOutOption, target: String? = null) = viewModelScope.launch { repo.completeAllocation(id, option, target) }

    fun archive(id: String, archived: Boolean) = viewModelScope.launch { if (archived) repo.archiveAllocation(id) else repo.restoreAllocation(id) }

    fun deleteAllocation(id: String) = viewModelScope.launch { repo.deleteAllocationWithTransactions(id) }

    fun createDebt(debt: Debt, person: String, principalId: String) = viewModelScope.launch {
        repo.createDebt(debt.copy(personId = repo.personIdForName(person)), principalId)
    }

    fun repay(tx: Transaction) = viewModelScope.launch { repo.recordRepayment(tx, true) }

    fun archiveDebt(id: String, archived: Boolean) = viewModelScope.launch { repo.setDebtArchived(id, archived) }

    fun deleteDebt(id: String) = viewModelScope.launch { repo.deleteDebt(id) }

    fun saveBudget(b: Budget) = viewModelScope.launch { repo.saveBudget(b) }

    fun deleteBudget(id: String) = viewModelScope.launch { repo.deleteBudget(id) }

    fun saveGoal(g: Goal) = viewModelScope.launch { repo.saveGoal(g) }

    fun deleteGoal(id: String) = viewModelScope.launch { repo.deleteGoal(id) }

    fun saveRecurring(r: Recurring) = viewModelScope.launch {
        repo.saveRecurring(r)
        app.refreshDay()
    }

    fun deleteRecurring(id: String) = viewModelScope.launch { repo.deleteRecurring(id) }

    fun savePerson(p: PersonEntity) = viewModelScope.launch { repo.savePerson(p) }

    fun deletePerson(id: String) = viewModelScope.launch { repo.deletePerson(id) }

    fun saveCategory(c: CategoryEntity) = viewModelScope.launch { repo.saveCategories(listOf(c)) }

    fun moveCategory(c: CategoryEntity, step: Int) {
        val list = books.value?.categories?.filter { it.kind == c.kind && !it.archived }.orEmpty().toMutableList()
        val from = list.indexOfFirst { it.id == c.id }
        val to = from + step
        if (from < 0 || to !in list.indices) return
        list.add(to, list.removeAt(from))
        viewModelScope.launch { repo.saveCategories(list.mapIndexed { i, x -> x.copy(sortOrder = i) }) }
    }

    suspend fun exportBackup(): String = repo.exportBackupText()

    suspend fun restoreBackup(data: BackupData) = repo.restore(data)

    suspend fun reportData() = repo.reportData()

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as MoneyManagerApp
                AppViewModel(app)
            }
        }
    }
}
