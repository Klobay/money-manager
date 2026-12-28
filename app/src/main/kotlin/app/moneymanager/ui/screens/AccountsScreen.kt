package app.moneymanager.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneymanager.R
import app.moneymanager.data.Books
import app.moneymanager.data.Prefs
import app.moneymanager.domain.Account
import app.moneymanager.domain.Accounts
import app.moneymanager.domain.DefaultCatalog
import app.moneymanager.domain.Money
import app.moneymanager.domain.Transaction
import app.moneymanager.domain.TxQuery
import app.moneymanager.domain.TxType
import app.moneymanager.ui.AppViewModel
import app.moneymanager.ui.i18n.LocalArabic
import app.moneymanager.ui.i18n.Text
import app.moneymanager.ui.i18n.tr
import app.moneymanager.ui.kit.*
import app.moneymanager.ui.theme.Type
import app.moneymanager.ui.theme.colors
import java.math.BigDecimal
import java.time.LocalDateTime
import java.util.UUID
import androidx.compose.material3.Text as RawText

private val starters = DefaultCatalog.accounts.associate { it.id to it.name }

@Composable
@ReadOnlyComposable
fun accountName(a: Account?): String = when {
    a == null -> ""
    starters[a.id] == a.name -> tr(a.name)
    else -> a.name
}

@DrawableRes
fun accountIcon(a: Account): Int = when (a.type) {
    "CASH" -> R.drawable.ic_cash
    "LOCAL" -> R.drawable.ic_phone_portrait
    "BANK", "BANK_TRANSFER", "CARD" -> R.drawable.ic_card
    else -> R.drawable.ic_wallet
}

fun accountTint(a: Account): Color = when (a.type) {
    "CASH" -> Color(0xFF1F9D78)
    "LOCAL" -> Color(0xFF3A6FD8)
    "BANK", "BANK_TRANSFER", "CARD" -> Color(0xFFC98A08)
    else -> hueFor(a.id).copy(alpha = 0.85f)
}

private fun Books.held(id: String, currency: String): BigDecimal = balances[id]?.get(currency) ?: BigDecimal.ZERO

@Composable
private fun balanceText(b: Books, id: String, currency: String): String {
    val others = b.balances[id].orEmpty().filter { (c, v) -> c != currency && v.signum() != 0 }
    val parts = ArrayList<String>()
    if (others.isEmpty() || b.held(id, currency).signum() != 0) parts.add(shortMoney(b.held(id, currency), currency))
    for ((c, v) in others) parts.add(fullMoney(v, c))
    return parts.joinToString("  ")
}

@Composable
fun AccountStrip(books: Books, currency: String, open: (String) -> Unit) {
    val list = books.openAccounts
    LazyRow(Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(24.dp)).background(colors.group)) {
        itemsIndexed(list, key = { _, a -> a.id }) { i, a ->
            val value = books.held(a.id, currency)
            Column(
                Modifier.fillParentMaxWidth(if (list.size <= 3) 1f / list.size else 0.31f).tap { open("account/${a.id}") }
                    .padding(start = 16.dp, end = 6.dp, top = 11.dp, bottom = 12.dp)
            ) {
                RawText(accountName(a), style = Type.small, color = colors.dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val shown = shortMoney(value, currency)
                RawText(shown, style = Type.bodyStrong.fit(shown, 10), color = if (value.signum() < 0) colors.negative else colors.ink, maxLines = 1)
            }
        }
    }
}

@Composable
fun AccountsScreen(vm: AppViewModel, prefs: Prefs, open: (String) -> Unit, onBack: () -> Unit) {
    val books by vm.books.collectAsStateWithLifecycle()
    val overlays = LocalOverlays.current
    Page("Accounts", onBack = onBack, trailing = { GlyphButton(R.drawable.ic_add_outline, "New account", size = 30.dp) { overlays.show { AccountForm(vm, null) } } }) {
        val b = books ?: return@Page
        item(key = "open") {
            Column {
                Group { b.openAccounts.forEachIndexed { i, a -> AccountRow(b, a, prefs, i > 0) { open("account/${a.id}") } } }
                if (b.openAccounts.size > 1) PrimaryButton("Move money", Modifier.fillMaxWidth().padding(top = 16.dp)) { overlays.show { MoveSheet(vm, prefs) } }
                Text("They always add up to your balance. Entries without an account count as cash.", style = Type.small, color = colors.dim, modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 14.dp))
            }
        }
        val hidden = b.accounts.filter { it.archived }
        if (hidden.isNotEmpty()) item(key = "hidden") {
            Column {
                SectionTitle("Hidden")
                Group { hidden.forEachIndexed { i, a -> AccountRow(b, a, prefs, i > 0) { overlays.show { AccountForm(vm, a) } } } }
            }
        }
    }
}

@Composable
private fun AccountRow(b: Books, a: Account, prefs: Prefs, divider: Boolean, onClick: () -> Unit) {
    val value = b.held(a.id, prefs.homeCurrency)
    ListRow(
        accountName(a), value = balanceText(b, a.id, prefs.homeCurrency), valueColor = if (value.signum() < 0) colors.negative else if (a.archived) colors.dim else colors.ink,
        valueStyle = Type.bodyStrong, titleStyle = Type.bodyStrong, divider = divider, minHeight = 66.dp, translateTitle = false, chevron = true,
        leading = { GlyphCircle(accountIcon(a), accountTint(a)) }, onClick = onClick
    )
}

@Composable
fun AccountScreen(vm: AppViewModel, id: String, open: (String) -> Unit, onBack: () -> Unit) {
    val books by vm.books.collectAsStateWithLifecycle()
    val loadedPrefs by vm.prefs.collectAsStateWithLifecycle()
    val overlays = LocalOverlays.current
    val b = books
    val prefs = loadedPrefs
    val account = b?.accountsById?.get(id)
    if (b == null || prefs == null || account == null) {
        Box(Modifier.fillMaxSize().background(colors.background))
        if (b != null && account == null) LaunchedEffect(Unit) { onBack() }
        return
    }
    val days = remember(b, id) { TxQuery.groupByDay(b.transactions.filter { Accounts.touches(it, id, b.accountsById.keys) }, b.allocations, emptyList()) }
    val tint = accountTint(account)
    Page(
        accountName(account), onBack = onBack, translateTitle = false, washFirst = tint.copy(alpha = if (colors.dark) 0.34f else 0.12f), washSecond = tint.copy(alpha = if (colors.dark) 0.2f else 0.06f),
        trailing = { GlyphButton(R.drawable.ic_create_outline, "Edit", size = 25.dp) { overlays.show { AccountForm(vm, account) } } }
    ) {
        item(key = "balance") {
            Column(Modifier.padding(start = 4.dp, bottom = 18.dp)) {
                val value = b.held(id, prefs.homeCurrency)
                val shown = fullMoney(value, prefs.homeCurrency)
                RollingText(shown.trimStart('\u200E'), Type.hero.fit(shown, 13), if (value.signum() < 0) colors.negative else colors.ink)
                val others = ArrayList<String>()
                for ((c, v) in b.balances[id].orEmpty()) if (c != prefs.homeCurrency && v.signum() != 0) others.add(fullMoney(v, c))
                if (others.isNotEmpty()) RawText(others.joinToString("  "), style = Type.body, color = colors.dim)
            }
        }
        if (b.openAccounts.size > 1) item(key = "move") { PrimaryButton("Move money", Modifier.fillMaxWidth()) { overlays.show { MoveSheet(vm, prefs, from = id) } } }
        if (days.isEmpty()) item(key = "none") { EmptyNote("Nothing here yet", "Pick this account when you add an entry, or move money into it.") }
        else dayRows(days, b, open, account = id) { t -> overlays.show { EditSheet(vm, prefs, t) } }
    }
}

@Composable
fun AccountChoice(label: String, accounts: List<Account>, selected: String, onPick: (String) -> Unit) {
    if (accounts.size < 2) return
    Column {
        Text(label, style = Type.bodyStrong, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(accounts, key = { it.id }) { a -> Choice(accountName(a), a.id == selected, translate = false) { onPick(a.id) } }
        }
    }
}

@Composable
fun MoveSheet(vm: AppViewModel, prefs: Prefs, from: String? = null, edit: Transaction? = null) {
    val overlays = LocalOverlays.current
    val books by vm.books.collectAsStateWithLifecycle()
    val b = books ?: return
    val known = b.accountsById.keys
    val accounts = b.accounts.filter { a -> !a.archived || (edit != null && (a.id == edit.accountId || a.id == edit.toAccountId)) }
    var source by remember { mutableStateOf(Accounts.resolve(edit?.accountId ?: from, known)) }
    var target by remember { mutableStateOf(if (edit != null) Accounts.resolve(edit.toAccountId, known) else accounts.firstOrNull { it.id != source }?.id ?: source) }
    var amount by remember { mutableStateOf(edit?.amount?.stripTrailingZeros()?.toPlainString().orEmpty()) }
    var currency by remember { mutableStateOf(edit?.currency ?: prefs.homeCurrency) }
    var date by remember { mutableStateOf(edit?.date ?: java.time.LocalDate.now()) }
    val parsed = Money.parse(amount)
    val left = b.held(source, currency) + (if (edit != null && edit.currency == currency && Accounts.resolve(edit.accountId, known) == source) edit.amount else BigDecimal.ZERO)
    FormSheet(if (edit == null) "Move money" else "Edit", parsed != null && source != target, onSave = {
        val now = LocalDateTime.now()
        val time = if (edit != null && edit.date == date) edit.dateTime else if (date == now.toLocalDate()) now else date.atTime(12, 0)
        val tx = (edit ?: Transaction(UUID.randomUUID().toString(), TxType.TRANSFER, parsed!!, currency, time))
            .copy(amount = parsed!!, currency = currency, dateTime = time, accountId = source, toAccountId = target)
        if (edit != null) {
            vm.update(tx)
            overlays.toast("Saved") { vm.update(edit) }
        } else vm.add(tx) { overlays.toast("${Money.format(tx.amount, currency)} moved") { vm.remove(tx) } }
        overlays.dismiss()
    }) {
        AccountChoice("From", accounts, source) {
            if (it == target) target = source
            source = it
        }
        AccountChoice("To", accounts, target) {
            if (it == source) source = target
            target = it
        }
        FormGroup {
            FieldRow("Amount", amount, { amount = it }, number = true, placeholder = "0", suffix = currency, error = amountError(amount))
            DateRow("Date", date, divider = true, optional = false) { if (it != null) date = it }
        }
        if (prefs.homeCurrencies.size > 1) CurrencySegment(currency) { currency = it }
        if (parsed != null && parsed > left) Text("${accountName(b.accountsById[source])}: ${fullMoney(left, currency)}", style = Type.small, color = colors.negative, translate = false, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        if (edit != null) Box(Modifier.fillMaxWidth().height(44.dp).tap {
            vm.remove(edit)
            overlays.dismiss()
            overlays.toast("Deleted") { vm.putBack(edit) }
        }, contentAlignment = Alignment.Center) { Text("Delete", color = colors.negative) }
    }
}

@Composable
private fun AccountForm(vm: AppViewModel, old: Account?) {
    val overlays = LocalOverlays.current
    val books by vm.books.collectAsStateWithLifecycle()
    val shownName = accountName(old)
    var name by remember { mutableStateOf(shownName) }
    val used = old != null && books?.balances?.get(old.id).orEmpty().any { it.value.signum() != 0 }
    FormSheet(if (old == null) "New account" else "Account", name.isNotBlank(), onSave = {
        val clean = name.trim()
        val base = old ?: Account("acc-${UUID.randomUUID()}", clean, "OTHER")
        vm.saveAccount(if (clean == shownName) base else base.copy(name = clean))
        overlays.dismiss()
    }) {
        FormGroup { FieldRow("Name", name, { name = it }, placeholder = "Savings") }
        if (old != null && old.id != Accounts.DEFAULT) {
            if (used && !old.archived) Text("Move its money out first if you want to hide it.", style = Type.small, color = colors.dim, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            else Box(Modifier.fillMaxWidth().height(44.dp).tap {
                vm.saveAccount(old.copy(archived = !old.archived))
                overlays.dismiss()
            }, contentAlignment = Alignment.Center) { Text(if (old.archived) "Show this account" else "Hide this account", color = colors.accent) }
        }
    }
}

@Composable
fun moveLine(b: Books?, t: Transaction): String {
    val from = accountName(b?.account(t.accountId))
    val to = accountName(b?.account(t.toAccountId))
    return if (LocalArabic.current) "من $from إلى $to" else "$from to $to"
}

@Composable
fun EditSheet(vm: AppViewModel, prefs: Prefs, t: Transaction) {
    if (t.type == TxType.TRANSFER) MoveSheet(vm, prefs, edit = t) else EntrySheet(vm, prefs, modeFor(t.type), edit = t)
}
