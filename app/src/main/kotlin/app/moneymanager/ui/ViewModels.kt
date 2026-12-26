package app.moneymanager.ui

import kotlinx.coroutines.flow.first
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.moneymanager.MoneyManagerApp
import app.moneymanager.data.AllocationWithSummary
import app.moneymanager.data.CategoryEntity
import app.moneymanager.data.PersonEntity
import app.moneymanager.data.FinanceRepository
import app.moneymanager.data.SaveResult
import app.moneymanager.domain.Allocation
import app.moneymanager.domain.CloseOutOption
import app.moneymanager.domain.CurrencyTotals
import app.moneymanager.domain.Ledger
import app.moneymanager.domain.Transaction
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeState(
    val loaded: Boolean = false,
    val items: List<AllocationWithSummary> = emptyList(),
    val entrustedRemaining: CurrencyTotals = emptyMap(),
    val available: CurrencyTotals = emptyMap(),
    val monthIncome: CurrencyTotals = emptyMap(),
    val monthExpenses: CurrencyTotals = emptyMap()
)

class HomeViewModel(private val repo: FinanceRepository, private val settings: app.moneymanager.data.SettingsStore? = null) : ViewModel() {
    val state: StateFlow<HomeState> = combine(repo.allocationSummaries, repo.allocations, repo.transactions) { items, allocs, txs ->
        val sum = Ledger.summary(allocs, txs, emptyList(), null, LocalDate.now())
        val today = LocalDate.now()
        val month = app.moneymanager.domain.DateRange(today.withDayOfMonth(1), today.withDayOfMonth(today.lengthOfMonth()))
        val m = Ledger.summary(allocs, txs, emptyList(), month, today)
        HomeState(true, items, sum.entrustedRemaining, sum.availableBalance, m.income, m.personalExpenses)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())

    val hideBalance: StateFlow<Boolean> =
        (settings?.hideBalance ?: kotlinx.coroutines.flow.flowOf(false)).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)
    val homeCurrency: StateFlow<String> =
        (settings?.homeCurrency ?: kotlinx.coroutines.flow.flowOf("DZD")).stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000),
            kotlinx.coroutines.runBlocking { settings?.homeCurrency?.first() ?: "DZD" }
        )
    val homeCurrencies: StateFlow<List<String>> =
        (settings?.homeCurrencies ?: kotlinx.coroutines.flow.flowOf(app.moneymanager.domain.Money.SUPPORTED)).stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000),
            kotlinx.coroutines.runBlocking { settings?.homeCurrencies?.first() ?: app.moneymanager.domain.Money.SUPPORTED }
        )

    fun setHideBalance(v: Boolean) = viewModelScope.launch { settings?.setHideBalance(v) }
    fun setHomeCurrency(c: String) = viewModelScope.launch { settings?.setHomeCurrency(c) }

    val lookup: StateFlow<app.moneymanager.domain.Lookup> =
        repo.lookup.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), app.moneymanager.domain.Lookup())

    val transactions: StateFlow<List<Transaction>> =
        repo.transactions.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val people: StateFlow<List<PersonEntity>> =
        repo.people.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val categories: StateFlow<List<CategoryEntity>> =
        repo.categories.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun updateTransaction(tx: Transaction) = viewModelScope.launch { repo.updateTransaction(tx) }
    fun deleteTransaction(id: String) = viewModelScope.launch { repo.deleteTransaction(id) }

    suspend fun createAllocation(allocation: Allocation, personName: String): SaveResult {
        val personId = repo.personIdForName(personName)
        return repo.createAllocation(allocation.copy(personId = personId))
    }
}

data class DetailState(
    val loaded: Boolean = false,
    val item: AllocationWithSummary? = null,
    val transactions: List<Transaction> = emptyList(),
    val others: List<Allocation> = emptyList()
)

class AllocationDetailViewModel(private val repo: FinanceRepository, private val id: String) : ViewModel() {
    val state: StateFlow<DetailState> = combine(repo.allocationSummaries, repo.transactions) { items, txs ->
        val item = items.firstOrNull { it.allocation.id == id }
        DetailState(
            true, item,
            txs.filter { it.allocationId == id }.sortedByDescending { it.dateTime },
            items.map { it.allocation }.filter { it.id != id && it.status.name == "ACTIVE" }
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailState())

    val people: StateFlow<List<PersonEntity>> =
        repo.people.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun updateTransaction(tx: Transaction) = viewModelScope.launch { repo.updateTransaction(tx) }
    fun updateAllocation(a: Allocation, personName: String) = viewModelScope.launch { repo.updateAllocation(a, personName) }

    suspend fun addExpense(tx: Transaction, confirmOverspend: Boolean) = repo.addAllocationExpense(tx, confirmOverspend)
    suspend fun addFunding(tx: Transaction) = repo.addAllocationFunding(tx)
    fun deleteTransaction(txId: String) = viewModelScope.launch { repo.deleteTransaction(txId) }
    fun complete(option: CloseOutOption, target: String?) = viewModelScope.launch { repo.completeAllocation(id, option, target) }
    fun archive() = viewModelScope.launch { repo.archiveAllocation(id) }
    fun restore() = viewModelScope.launch { repo.restoreAllocation(id) }
    fun delete() = viewModelScope.launch { repo.deleteAllocationWithTransactions(id) }
}

val HomeFactory = viewModelFactory {
    initializer {
        val app = this[APPLICATION_KEY] as MoneyManagerApp
        HomeViewModel(app.repository, app.settings)
    }
}

val DetailFactory = viewModelFactory {
    initializer {
        val handle: SavedStateHandle = createSavedStateHandle()
        AllocationDetailViewModel((this[APPLICATION_KEY] as MoneyManagerApp).repository, checkNotNull(handle["id"]))
    }
}
