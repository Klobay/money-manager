package app.moneymanager.domain

import java.math.BigDecimal
import java.security.MessageDigest
import java.time.LocalDate
import java.time.LocalDateTime

data class BackupData(
    val allocations: List<Allocation>,
    val transactions: List<Transaction>,
    val debts: List<Debt>,
    val goals: List<Goal>,
    val people: Map<String, String>,
    val categories: Map<String, String>,
    val accounts: Map<String, String>,
    val notes: Map<String, String>,
    val budgets: List<Budget> = emptyList(),
    val rates: List<ExchangeRate> = emptyList(),
    val personRecords: List<Person> = emptyList(),
    val categoryRecords: List<Category> = emptyList(),
    val accountRecords: List<Account> = emptyList(),
    val recurring: List<Recurring> = emptyList()
)

sealed interface BackupResult {
    data class Ok(val data: BackupData) : BackupResult
    data class Failed(val reasons: List<String>) : BackupResult
}

object Backup {
    const val FORMAT = "money-manager-backup"
    const val VERSION = 1

    fun export(d: BackupData, exportedAt: LocalDateTime): String {
        val payload = payload(d)
        return Json.write(
            linkedMapOf("format" to FORMAT, "version" to VERSION, "exportedAt" to exportedAt.toString(), "checksum" to sha256(Json.write(payload)), "data" to payload)
        )
    }

    @Suppress("UNCHECKED_CAST")
    fun import(text: String): BackupResult {
        val root = try { Json.parse(text) as? Map<String, Any?> } catch (e: Exception) { null }
            ?: return BackupResult.Failed(listOf("This file is not a valid backup"))
        if (root["format"] != FORMAT) return BackupResult.Failed(listOf("This file is not a Money Manager backup"))
        val version = (root["version"] as? BigDecimal)?.toInt() ?: return BackupResult.Failed(listOf("Missing backup version"))
        if (version > VERSION) return BackupResult.Failed(listOf("This backup was made by a newer app version"))
        val payload = root["data"] as? Map<String, Any?> ?: return BackupResult.Failed(listOf("Backup has no data"))
        val checksum = root["checksum"] as? String
        if (checksum == null || checksum != sha256(Json.write(payload))) {
            return BackupResult.Failed(listOf("Checksum mismatch: the file was changed or damaged"))
        }
        val data = try { decode(payload) } catch (e: Exception) { return BackupResult.Failed(listOf("Backup file is damaged: ${e.message}")) }
        val problems = problems(data)
        return if (problems.isEmpty()) BackupResult.Ok(data) else BackupResult.Failed(problems)
    }

    fun problems(d: BackupData): List<String> {
        val out = mutableListOf<String>()
        val allocIds = d.allocations.map { it.id }.toSet()
        val debtIds = d.debts.map { it.id }.toSet()
        val goalIds = d.goals.map { it.id }.toSet()
        listOf("allocation" to d.allocations.map { it.id }, "transaction" to d.transactions.map { it.id }, "debt" to d.debts.map { it.id }, "goal" to d.goals.map { it.id })
            .forEach { (n, ids) -> if (ids.size != ids.toSet().size) out += "Duplicate $n ids" }
        d.transactions.forEach { t ->
            if (t.allocationId != null && t.allocationId !in allocIds) out += "Transaction ${t.id} references a missing allocation"
            if (t.debtId != null && t.debtId !in debtIds) out += "Transaction ${t.id} references a missing debt"
            if (t.goalId != null && t.goalId !in goalIds) out += "Transaction ${t.id} references a missing goal"
        }
        (d.allocations.mapNotNull { it.personId } + d.debts.mapNotNull { it.personId } + d.transactions.mapNotNull { it.personId })
            .filter { it !in d.people }.distinct().forEach { out += "Reference to missing person $it" }
        return out
    }

    private fun sha256(s: String) = MessageDigest.getInstance("SHA-256").digest(s.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

    private fun payload(d: BackupData): Map<String, Any?> = linkedMapOf(
        "people" to d.people, "categories" to d.categories, "accounts" to d.accounts, "notes" to d.notes,
        "personRecords" to d.personRecords.map { mapOf("id" to it.id, "name" to it.name, "phone" to it.phone, "label" to it.label, "notes" to it.notes, "archived" to it.archived, "avatar" to it.avatar, "photo" to it.photo) },
        "accountRecords" to d.accountRecords.map { mapOf("id" to it.id, "name" to it.name, "type" to it.type, "archived" to it.archived) },
        "categoryRecords" to d.categoryRecords.map { mapOf("id" to it.id, "name" to it.name, "kind" to it.kind, "icon" to it.icon, "colorHex" to it.colorHex, "archived" to it.archived) },
        "allocations" to d.allocations.map {
            mapOf(
                "id" to it.id, "title" to it.title, "originalAmount" to it.originalAmount.toPlainString(), "currency" to it.currency,
                "receivedAt" to it.receivedAt.toString(), "personId" to it.personId, "kind" to it.kind.name, "status" to it.status.name,
                "accountId" to it.accountId, "categoryId" to it.categoryId, "purpose" to it.purpose, "notes" to it.notes
            )
        },
        "transactions" to d.transactions.map {
            mapOf(
                "id" to it.id, "type" to it.type.name, "amount" to it.amount.toPlainString(), "currency" to it.currency,
                "dateTime" to it.dateTime.toString(), "description" to it.description, "categoryId" to it.categoryId,
                "personId" to it.personId, "accountId" to it.accountId, "toAccountId" to it.toAccountId,
                "allocationId" to it.allocationId, "debtId" to it.debtId, "goalId" to it.goalId, "groupId" to it.groupId, "notes" to it.notes
            )
        },
        "debts" to d.debts.map {
            mapOf(
                "id" to it.id, "personId" to it.personId, "direction" to it.direction.name, "originalAmount" to it.originalAmount.toPlainString(),
                "currency" to it.currency, "createdAt" to it.createdAt.toString(), "dueDate" to it.dueDate?.toString(),
                "description" to it.description, "interestRate" to it.interestRate?.toPlainString(), "archived" to it.archived, "notes" to it.notes
            )
        },
        "budgets" to d.budgets.map {
            mapOf(
                "id" to it.id, "name" to it.name, "categoryId" to it.categoryId, "limit" to it.limit.toPlainString(), "currency" to it.currency,
                "period" to it.period.name, "customStart" to it.customRange?.start?.toString(), "customEnd" to it.customRange?.end?.toString(),
                "includeEntrusted" to it.includeEntrusted, "thresholds" to it.thresholds
            )
        },
        "goals" to d.goals.map {
            mapOf(
                "id" to it.id, "name" to it.name, "target" to it.target.toPlainString(), "currency" to it.currency,
                "targetDate" to it.targetDate?.toString(), "status" to it.status.name
            )
        },
        "rates" to d.rates.map {
            mapOf("from" to it.from, "to" to it.to, "rate" to it.rate.toPlainString(), "asOf" to it.asOf.toString(), "source" to it.source)
        },
        "recurring" to d.recurring.map {
            mapOf(
                "id" to it.id, "type" to it.type.name, "amount" to it.amount.toPlainString(), "currency" to it.currency, "description" to it.description,
                "categoryId" to it.categoryId, "every" to it.every.name, "start" to it.start.toString(), "next" to it.next.toString(), "paused" to it.paused, "accountId" to it.accountId
            )
        }
    )

    @Suppress("UNCHECKED_CAST")
    private fun decode(root: Map<String, Any?>): BackupData {
        fun rows(key: String) = (root[key] as? List<Map<String, Any?>>) ?: emptyList()
        fun strMap(key: String) = (root[key] as? Map<String, Any?>)?.mapValues { it.value as String } ?: emptyMap()
        fun Map<String, Any?>.s(k: String) = this[k] as? String
        fun Map<String, Any?>.req(k: String) = this[k] as? String ?: error("Missing field $k")
        fun Map<String, Any?>.dec(k: String) = BigDecimal(req(k))
        fun Map<String, Any?>.b(k: String) = this[k] as? Boolean ?: false
        return BackupData(
            allocations = rows("allocations").map {
                Allocation(
                    it.req("id"), it.req("title"), it.dec("originalAmount"), it.req("currency"), LocalDateTime.parse(it.req("receivedAt")),
                    it.s("personId"), AllocationKind.valueOf(it.req("kind")), AllocationStatus.valueOf(it.req("status")),
                    it.s("accountId"), it.s("categoryId"), it.s("purpose") ?: "", it.s("notes") ?: ""
                )
            },
            transactions = rows("transactions").map {
                Transaction(
                    it.req("id"), TxType.valueOf(it.req("type")), it.dec("amount"), it.req("currency"), LocalDateTime.parse(it.req("dateTime")),
                    it.s("description") ?: "", it.s("categoryId"), it.s("personId"), it.s("accountId"), it.s("toAccountId"),
                    it.s("allocationId"), it.s("debtId"), it.s("goalId"), it.s("groupId"), it.s("notes") ?: ""
                )
            },
            debts = rows("debts").map {
                Debt(
                    it.req("id"), it.s("personId"), DebtDirection.valueOf(it.req("direction")), it.dec("originalAmount"), it.req("currency"),
                    LocalDate.parse(it.req("createdAt")), it.s("dueDate")?.let(LocalDate::parse), it.s("description") ?: "",
                    it.s("interestRate")?.let(::BigDecimal), it.b("archived"), it.s("notes") ?: ""
                )
            },
            goals = rows("goals").map {
                Goal(it.req("id"), it.req("name"), it.dec("target"), it.req("currency"), it.s("targetDate")?.let(LocalDate::parse), GoalStatus.valueOf(it.req("status")))
            },
            people = strMap("people"), categories = strMap("categories"), accounts = strMap("accounts"), notes = strMap("notes"),
            budgets = rows("budgets").map {
                val start = it.s("customStart"); val end = it.s("customEnd")
                Budget(
                    it.req("id"), it.req("name"), it.s("categoryId"), it.dec("limit"), it.req("currency"), BudgetPeriod.valueOf(it.req("period")),
                    if (start != null && end != null) DateRange(LocalDate.parse(start), LocalDate.parse(end)) else null,
                    it.b("includeEntrusted"), (it["thresholds"] as? List<Any?>)?.map { t -> (t as BigDecimal).toInt() } ?: listOf(75, 90, 100)
                )
            },
            rates = rows("rates").map { ExchangeRate(it.req("from"), it.req("to"), it.dec("rate"), LocalDate.parse(it.req("asOf")), it.s("source") ?: "manual") },
            personRecords = rows("personRecords").map { Person(it.req("id"), it.req("name"), it.s("phone"), it.s("label"), it.s("notes"), it.b("archived"), it.s("avatar"), it.s("photo")) },
            accountRecords = rows("accountRecords").map { Account(it.req("id"), it.req("name"), it.req("type"), it.b("archived")) },
            categoryRecords = rows("categoryRecords").map { Category(it.req("id"), it.req("name"), it.req("kind"), it.req("icon"), it.req("colorHex"), it.b("archived")) },
            recurring = rows("recurring").map {
                Recurring(
                    it.req("id"), TxType.valueOf(it.req("type")), it.dec("amount"), it.req("currency"), it.s("description") ?: "", it.s("categoryId"),
                    RepeatEvery.valueOf(it.req("every")), LocalDate.parse(it.req("start")), LocalDate.parse(it.req("next")), it.b("paused"), it.s("accountId")
                )
            }
        )
    }
}
