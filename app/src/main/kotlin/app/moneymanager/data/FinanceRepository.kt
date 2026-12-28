package app.moneymanager.data

import androidx.room.withTransaction
import app.moneymanager.domain.*
import app.moneymanager.domain.export.ReportData
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn

sealed interface SaveResult {
    data object Saved : SaveResult
    data object Duplicate : SaveResult
    data class NeedsOverspendConfirmation(val check: SpendCheck.WouldOverspend) : SaveResult
    data class Rejected(val reason: String) : SaveResult
}

data class Books(
    val allocations: List<Allocation> = emptyList(),
    val transactions: List<Transaction> = emptyList(),
    val debts: List<Debt> = emptyList(),
    val budgets: List<Budget> = emptyList(),
    val goals: List<Goal> = emptyList(),
    val people: List<PersonEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val recurring: List<Recurring> = emptyList(),
    val accounts: List<Account> = DefaultCatalog.accounts
) {
    val summaries: Map<String, AllocationSummary> = AllocationEngine.summarizeAll(allocations, transactions)
    val peopleById: Map<String, PersonEntity> = people.associateBy { it.id }
    val categoriesById: Map<String, CategoryEntity> = categories.associateBy { it.id }
    val allocationsById: Map<String, Allocation> = allocations.associateBy { it.id }
    val accountsById: Map<String, Account> = accounts.associateBy { it.id }
    val openAccounts: List<Account> = accounts.filter { !it.archived }
    val balances: Map<String, CurrencyTotals> = Accounts.balances(accounts, allocations, transactions, summaries)
    val usesAccounts: Boolean = balances.any { (id, totals) -> id != Accounts.DEFAULT && totals.isNotEmpty() }

    fun account(id: String?): Account? = accountsById[Accounts.resolve(id, accountsById.keys)]
}

class FinanceRepository(private val db: AppDatabase, private val faces: FaceStore, scope: CoroutineScope) {
    private val allocationDao = db.allocations()
    private val txDao = db.transactions()
    private val peopleDao = db.people()
    private val debtDao = db.debts()
    private val dir = db.directory()
    private val recurringDao = db.recurring()

    private val records = combine(
        allocationDao.observeAll().map { l -> l.map { it.toDomain() } },
        txDao.observeAll().map { l -> l.map { it.toDomain() } },
        debtDao.observeAll().map { l -> l.map { it.toDomain() } }
    ) { a, t, d -> Triple(a, t, d) }

    private val plans = combine(
        dir.observeBudgets().map { l -> l.map { it.toDomain() } },
        dir.observeGoals().map { l -> l.map { it.toDomain() } },
        recurringDao.observeAll().map { l -> l.map { it.toDomain() } }
    ) { b, g, r -> Triple(b, g, r) }

    val books: SharedFlow<Books> = combine(records, plans, peopleDao.observeAll(), dir.observeAllCategories(), dir.observeAccounts()) { (a, t, d), (b, g, r), p, c, acc ->
        Books(a, t, d, b, g, p, c, r, acc.map { it.toDomain() })
    }.flowOn(Dispatchers.Default).shareIn(scope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    suspend fun ensureDefaults() {
        db.withTransaction {
            if (dir.categoryCount() == 0) dir.insertCategories(DefaultCatalog.categories.mapIndexed { i, c -> c.toEntity(i) })
            tidyDirectory()
        }
    }

    private suspend fun tidyDirectory() {
        val stored = dir.accounts().map { it.toDomain() }
        val accounts = Accounts.upgrade(stored, dir.usedAccounts().toSet())
        if (accounts != stored) dir.insertAccounts(accounts.mapIndexed { i, a -> a.toEntity(i) })
        val people = peopleDao.all()
        val used = people.mapNotNullTo(ArrayList()) { it.avatar }
        val changed = people.filter { it.avatar == null }.map { p -> p.copy(avatar = Faces.guess(p.name, p.label, used).also { used += it }) }
        if (changed.isNotEmpty()) dir.insertPeople(changed)
    }

    private suspend fun newFace(name: String, label: String?) = Faces.guess(name, label, peopleDao.all().mapNotNull { it.avatar })

    suspend fun addTransaction(tx: Transaction): SaveResult =
        if (txDao.insert(tx.toEntity()) == -1L) SaveResult.Duplicate else SaveResult.Saved

    suspend fun reportData(): ReportData {
        val people = peopleDao.all().associate { it.id to it.name }
        return ReportData(
            dir.allocations().map { it.toDomain() }, txDao.all().map { it.toDomain() }, dir.debts().map { it.toDomain() },
            people, dir.categories().associate { it.id to it.name }, dir.accounts().associate { it.id to it.name }
        )
    }

    suspend fun snapshot(): BackupData {
        val people = peopleDao.all()
        val cats = dir.categories()
        val accs = dir.accounts()
        return BackupData(
            allocations = dir.allocations().map { it.toDomain() }, transactions = txDao.all().map { it.toDomain() },
            debts = dir.debts().map { it.toDomain() }, goals = dir.goals().map { it.toDomain() },
            people = people.associate { it.id to it.name }, categories = cats.associate { it.id to it.name },
            accounts = accs.associate { it.id to it.name }, notes = dir.notes().associate { it.scope to it.text },
            budgets = dir.budgets().map { it.toDomain() }, rates = dir.rates().map { it.toDomain() },
            personRecords = people.map { Person(it.id, it.name, it.phone, it.label, it.notes, it.archived, it.avatar, faces.encode(it.avatar)) },
            categoryRecords = cats.map { Category(it.id, it.name, it.kind, it.icon, it.colorHex, it.archived) },
            accountRecords = accs.map { it.toDomain() },
            recurring = recurringDao.all().map { it.toDomain() }
        )
    }

    suspend fun snapshotBooks() = Books(
        dir.allocations().map { it.toDomain() }, txDao.all().map { it.toDomain() }, dir.debts().map { it.toDomain() }, dir.liveBudgets().map { it.toDomain() },
        dir.goals().map { it.toDomain() }, peopleDao.all().filter { !it.archived }, dir.categories(), recurringDao.all().map { it.toDomain() }, dir.accounts().map { it.toDomain() }
    )

    suspend fun hasUserData(): Boolean = dir.hasUserData()

    suspend fun exportBackupText(): String = Backup.export(snapshot(), LocalDateTime.now())

    suspend fun restore(d: BackupData) {
        db.withTransaction {
            dir.clearTransactions()
            dir.clearAllocations()
            dir.clearDebts()
            dir.clearGoals()
            dir.clearBudgets()
            dir.clearNotes()
            dir.clearRates()
            dir.clearPeople()
            dir.clearCategories()
            dir.clearAccounts()
            recurringDao.clear()
            val peopleRecords = d.personRecords.ifEmpty { d.people.map { (id, name) -> Person(id, name) } }
            val catRecords = d.categoryRecords.ifEmpty { d.categories.map { (id, name) -> Category(id, name, "EXPENSE", "category", "#64748B") } }
            val accRecords = d.accountRecords.ifEmpty { d.accounts.map { (id, name) -> Account(id, name, "OTHER") } }
            dir.insertPeople(peopleRecords.map { PersonEntity(it.id, it.name, it.phone, it.label, it.notes, it.archived, faces.restore(it.avatar, it.photo)) })
            dir.insertCategories(catRecords.mapIndexed { i, c -> c.toEntity(i) })
            dir.insertAccounts(accRecords.mapIndexed { i, a -> a.toEntity(i) })
            dir.insertAllocations(d.allocations.map { it.toEntity() })
            dir.insertDebts(d.debts.map { it.toEntity() })
            dir.insertGoals(d.goals.map { it.toEntity() })
            dir.insertBudgets(d.budgets.map { it.toEntity() })
            dir.insertRates(d.rates.map { it.toEntity() })
            dir.insertNotes(d.notes.map { (k, v) -> NoteEntity(k, v) })
            dir.insertTransactions(d.transactions.map { it.toEntity() })
            recurringDao.save(d.recurring.map { it.toEntity() })
            tidyDirectory()
        }
        faces.keepOnly(peopleDao.all().mapNotNull { it.avatar })
    }

    suspend fun personIdForName(name: String): String? {
        val clean = name.trim()
        if (clean.isEmpty()) return null
        return db.withTransaction {
            peopleDao.findByName(clean)?.id ?: UUID.randomUUID().toString().also {
                peopleDao.insert(PersonEntity(it, clean, avatar = newFace(clean, null)))
            }
        }
    }

    suspend fun createAllocation(allocation: Allocation): SaveResult =
        if (allocationDao.insert(allocation.toEntity()) == -1L) SaveResult.Duplicate else SaveResult.Saved

    suspend fun addAllocationExpense(expense: Transaction, confirmOverspend: Boolean): SaveResult {
        require(expense.type == TxType.EXPENSE && expense.allocationId != null)
        return db.withTransaction {
            val alloc = allocationDao.get(expense.allocationId!!)?.toDomain()
                ?: return@withTransaction SaveResult.Rejected("Allocation no longer exists")
            if (alloc.currency != expense.currency) return@withTransaction SaveResult.Rejected("Currency must match the allocation")
            if (alloc.status == AllocationStatus.ARCHIVED) return@withTransaction SaveResult.Rejected("Allocation is archived")
            val summary = AllocationEngine.summarize(alloc, txDao.forAllocation(alloc.id).map { it.toDomain() })
            val check = AllocationEngine.checkSpend(summary, expense.amount)
            if (check is SpendCheck.WouldOverspend && !confirmOverspend) return@withTransaction SaveResult.NeedsOverspendConfirmation(check)
            if (txDao.insert(expense.toEntity()) == -1L) SaveResult.Duplicate else SaveResult.Saved
        }
    }

    suspend fun addAllocationFunding(funding: Transaction): SaveResult {
        require(funding.type == TxType.ALLOCATION_FUNDING && funding.allocationId != null)
        return if (txDao.insert(funding.toEntity()) == -1L) SaveResult.Duplicate else SaveResult.Saved
    }

    suspend fun updateTransaction(tx: Transaction) = txDao.update(tx.toEntity())

    suspend fun deleteTransaction(id: String) = txDao.delete(id)

    suspend fun completeAllocation(allocationId: String, option: CloseOutOption, targetAllocationId: String?) {
        db.withTransaction {
            val alloc = allocationDao.get(allocationId)?.toDomain() ?: return@withTransaction
            val txs = txDao.forAllocation(allocationId).map { it.toDomain() }
            val summary = AllocationEngine.summarize(alloc, txs)
            val plan = AllocationEngine.planCloseOut(alloc, summary, option, LocalDateTime.now(), targetAllocationId) { UUID.randomUUID().toString() }
            txDao.insertAll(plan.map { it.toEntity() })
            allocationDao.update(alloc.copy(status = AllocationStatus.COMPLETED).toEntity())
        }
    }

    suspend fun archiveAllocation(allocationId: String) {
        val alloc = allocationDao.get(allocationId) ?: return
        allocationDao.update(alloc.copy(status = AllocationStatus.ARCHIVED.name))
    }

    suspend fun restoreAllocation(allocationId: String) {
        val alloc = allocationDao.get(allocationId) ?: return
        if (alloc.status == AllocationStatus.ARCHIVED.name) allocationDao.update(alloc.copy(status = AllocationStatus.ACTIVE.name))
    }

    suspend fun deleteAllocationWithTransactions(allocationId: String) {
        db.withTransaction {
            txDao.deleteForAllocation(allocationId)
            allocationDao.delete(allocationId)
        }
    }

    suspend fun createDebt(debt: Debt, principalTxId: String): SaveResult = db.withTransaction {
        if (debtDao.insert(debt.toEntity()) == -1L) return@withTransaction SaveResult.Duplicate
        val type = if (debt.direction == DebtDirection.I_OWE) TxType.DEBT_BORROWED else TxType.MONEY_LENT
        txDao.insert(
            Transaction(
                principalTxId, type, debt.originalAmount, debt.currency, debt.createdAt.atStartOfDay(),
                debt.description, personId = debt.personId, debtId = debt.id
            ).toEntity()
        )
        SaveResult.Saved
    }

    suspend fun recordRepayment(tx: Transaction, allowOverpay: Boolean): SaveResult {
        require(tx.type == TxType.DEBT_REPAYMENT || tx.type == TxType.LOAN_REPAYMENT_RECEIVED)
        return db.withTransaction {
            val debt = debtDao.get(checkNotNull(tx.debtId))?.toDomain() ?: return@withTransaction SaveResult.Rejected("Debt no longer exists")
            if (debt.currency != tx.currency) return@withTransaction SaveResult.Rejected("Currency must match the debt")
            val summary = DebtEngine.summarize(debt, txDao.forDebt(debt.id).map { it.toDomain() }, LocalDate.now())
            if (!allowOverpay && DebtEngine.wouldOverpay(summary, tx.amount)) {
                return@withTransaction SaveResult.Rejected("This is more than the outstanding ${Money.format(summary.outstanding, debt.currency)}")
            }
            if (txDao.insert(tx.toEntity()) == -1L) SaveResult.Duplicate else SaveResult.Saved
        }
    }

    suspend fun setDebtArchived(id: String, archived: Boolean) {
        val e = debtDao.get(id) ?: return
        debtDao.update(e.copy(archived = archived))
    }

    suspend fun saveBudget(b: Budget) = dir.insertBudgets(listOf(b.toEntity()))
    suspend fun deleteBudget(id: String) = dir.deleteBudget(id)
    suspend fun saveGoal(g: Goal) = dir.insertGoals(listOf(g.toEntity()))
    suspend fun deleteGoal(id: String) = db.withTransaction {
        txDao.deleteForGoal(id)
        dir.deleteGoal(id)
    }

    suspend fun saveRecurring(r: Recurring) = recurringDao.save(listOf(r.toEntity()))

    suspend fun deleteRecurring(id: String) = recurringDao.delete(id)

    suspend fun postRecurring(today: LocalDate): List<Transaction> = db.withTransaction {
        val posted = ArrayList<Transaction>()
        for (rule in recurringDao.all().map { it.toDomain() }) {
            val dates = RecurringEngine.due(rule, today)
            if (dates.isEmpty()) continue
            dates.forEach { date -> RecurringEngine.entry(rule, date).let { if (txDao.insert(it.toEntity()) != -1L) posted += it } }
            recurringDao.save(listOf(RecurringEngine.advance(rule, dates).toEntity()))
        }
        posted
    }

    suspend fun savePerson(p: PersonEntity) {
        dir.insertPeople(listOf(if (p.avatar == null) p.copy(avatar = newFace(p.name, p.label)) else p))
        faces.keepOnly(peopleDao.all().mapNotNull { it.avatar })
    }

    suspend fun storePhoto(uri: android.net.Uri): String? = faces.store(uri)

    suspend fun saveAccount(a: Account) {
        val stored = dir.accounts()
        val at = stored.firstOrNull { it.id == a.id }?.sortOrder ?: ((stored.maxOfOrNull { it.sortOrder } ?: -1) + 1)
        dir.insertAccounts(listOf(a.toEntity(at)))
    }

    suspend fun deletePerson(id: String) = db.withTransaction {
        allocationDao.clearPerson(id)
        debtDao.clearPerson(id)
        txDao.clearPerson(id)
        peopleDao.delete(id)
    }

    suspend fun deleteDebt(id: String) = db.withTransaction {
        txDao.deleteForDebt(id)
        debtDao.delete(id)
    }

    suspend fun updateAllocation(a: Allocation, personName: String) {
        val pid = personIdForName(personName)
        db.withTransaction {
            allocationDao.update(a.copy(personId = pid).toEntity())
            txDao.forAllocation(a.id).forEach { txDao.update(it.copy(personId = pid)) }
        }
    }

    suspend fun saveCategories(items: List<CategoryEntity>) = dir.insertCategories(items)
}
