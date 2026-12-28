package app.moneymanager.ui.screens

import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneymanager.R
import app.moneymanager.data.CategoryEntity
import app.moneymanager.data.PersonEntity
import app.moneymanager.data.Prefs
import app.moneymanager.domain.*
import app.moneymanager.ui.AppViewModel
import app.moneymanager.ui.i18n.LocalArabic
import app.moneymanager.ui.i18n.Text
import app.moneymanager.ui.i18n.tr
import app.moneymanager.ui.i18n.translate
import app.moneymanager.ui.kit.*
import app.moneymanager.ui.theme.Smooth
import app.moneymanager.ui.theme.Type
import app.moneymanager.ui.theme.colors
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID
import androidx.compose.material3.Text as RawText

enum class EntryMode(val label: String, @DrawableRes val icon: Int) {
    EXPENSE("Expense", R.drawable.ic_arrow_up_outline),
    INCOME("Income", R.drawable.ic_arrow_down_outline),
    RECEIVED("Money received", R.drawable.ic_people_outline)
}

private enum class Panel { LABEL, SOURCE, PURPOSE, PERSON, DATE }

private val kinds = listOf(
    AllocationKind.ENTRUSTED to "Entrusted to me",
    AllocationKind.PERSONAL_INCOME to "Personal income",
    AllocationKind.BORROWED to "Borrowed",
    AllocationKind.REIMBURSEMENT to "Reimbursement",
    AllocationKind.OTHER to "Other"
)

@Composable
fun EntrySheet(vm: AppViewModel, prefs: Prefs, mode: EntryMode, allocationId: String? = null, edit: Transaction? = null) {
    val overlays = LocalOverlays.current
    val arabic = LocalArabic.current
    val books by vm.books.collectAsStateWithLifecycle()
    val quick by vm.quickLabels.collectAsStateWithLifecycle()
    val id = rememberSaveable { edit?.id ?: UUID.randomUUID().toString() }
    var raw by rememberSaveable { mutableStateOf(edit?.amount?.stripTrailingZeros()?.toPlainString().orEmpty()) }
    var description by rememberSaveable { mutableStateOf(edit?.description.orEmpty()) }
    var categoryId by rememberSaveable { mutableStateOf(edit?.categoryId) }
    var sourceId by rememberSaveable { mutableStateOf(edit?.allocationId ?: allocationId) }
    var accountId by rememberSaveable { mutableStateOf(edit?.accountId ?: if (edit == null) vm.lastAccount(if (mode == EntryMode.INCOME) TxType.INCOME else TxType.EXPENSE) else null) }
    var person by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf(AllocationKind.ENTRUSTED) }
    var currency by rememberSaveable { mutableStateOf(edit?.currency ?: prefs.homeCurrency) }
    var day by rememberSaveable { mutableStateOf((edit?.date ?: LocalDate.now()).toString()) }
    var panel by remember { mutableStateOf<Panel?>(null) }
    var saving by remember { mutableStateOf(false) }

    val date = LocalDate.parse(day)
    val source = sourceId?.let { books?.allocationsById?.get(it) }
    val funding = mode == EntryMode.RECEIVED && source != null
    val shownCurrency = source?.currency ?: currency
    val amount = Calc.value(raw)
    val open = books?.openAccounts.orEmpty()
    val account = books?.account(accountId)
    val choosesAccount = mode != EntryMode.RECEIVED && open.size > 1
    val left = if (mode == EntryMode.EXPENSE && source != null) {
        val remaining = books?.summaries?.get(source.id)?.remaining ?: BigDecimal.ZERO
        remaining + (if (edit != null && edit.allocationId == source.id) edit.amount else BigDecimal.ZERO) - (amount ?: BigDecimal.ZERO)
    } else null
    val over = left != null && amount != null && left.signum() < 0
    val categoryKind = if (mode == EntryMode.INCOME) "INCOME" else "EXPENSE"
    val category = categoryId?.let { books?.categoriesById?.get(it) }

    fun save() {
        val value = amount ?: return
        if (saving) return
        saving = true
        val now = LocalDateTime.now()
        val time = when {
            edit != null && edit.date == date -> edit.dateTime
            date == now.toLocalDate() -> now
            else -> date.atTime(12, 0)
        }
        val what = Money.format(value, shownCurrency)
        if (mode == EntryMode.RECEIVED && !funding) {
            val title = description.trim().ifEmpty { if (arabic) translate("Purchases") else "Purchases" }
            vm.receive(Allocation(id, title, value, currency, time, null, kind), person) { overlays.toast("$what received") { vm.deleteAllocation(id) } }
        } else {
            val type = when (mode) {
                EntryMode.EXPENSE -> TxType.EXPENSE
                EntryMode.INCOME -> TxType.INCOME
                EntryMode.RECEIVED -> TxType.ALLOCATION_FUNDING
            }
            val fallback = if (mode == EntryMode.INCOME) DefaultCatalog.DEFAULT_INCOME_CATEGORY else DefaultCatalog.DEFAULT_EXPENSE_CATEGORY
            val chosen = if (mode == EntryMode.RECEIVED) null else categoryId ?: vm.categoryFor(description, categoryKind) ?: fallback
            val tx = (edit ?: Transaction(id, type, value, shownCurrency, time)).copy(
                amount = value, currency = shownCurrency, dateTime = time, description = description.trim(), categoryId = chosen,
                allocationId = source?.id, personId = source?.personId ?: edit?.personId,
                accountId = if (source != null || mode == EntryMode.RECEIVED) edit?.accountId else account?.id
            )
            if (edit != null) {
                vm.update(tx)
                overlays.toast("Saved") { vm.update(edit) }
            } else vm.add(tx) { overlays.toast(if (mode == EntryMode.EXPENSE) "$what spent" else "$what added") { vm.remove(tx) } }
        }
        overlays.dismiss()
    }

    BackHandler(panel != null) { panel = null }
    val slide = animateFloatAsState(if (panel != null) 1f else 0f, tween(420, easing = Smooth), label = "panel")
    var lastPanel by remember { mutableStateOf(Panel.LABEL) }
    panel?.let { lastPanel = it }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    Box {
        Column(
            Modifier.graphicsLayer {
                translationX = (if (rtl) 0.28f else -0.28f) * slide.value * size.width
                alpha = 1f - slide.value
            }.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
        ) {
            Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) {
                CloseButton(Modifier.align(Alignment.CenterStart)) { overlays.dismiss() }
                Text(
                    when {
                        edit != null -> "Edit"
                        funding -> "Add money"
                        else -> mode.label
                    }, style = Type.headline
                )
                Row(Modifier.align(Alignment.CenterEnd)) {
                    if (edit != null) GlyphButton(R.drawable.ic_trash_outline, "Delete", color = colors.negative, size = 23.dp) {
                        vm.remove(edit)
                        overlays.dismiss()
                        overlays.toast("Deleted") { vm.putBack(edit) }
                    }
                    if (date == LocalDate.now()) GlyphButton(R.drawable.ic_calendar_outline, "Date", color = colors.dim, size = 23.dp) { panel = Panel.DATE }
                    else Box(Modifier.height(44.dp).tap { panel = Panel.DATE }.padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
                        Text(dayLabel(date), style = Type.small, color = colors.accent, translate = false)
                    }
                }
            }
            AmountLine(raw, mode, shownCurrency, fixed = source != null || edit != null) {
                currency = Money.SUPPORTED[(Money.SUPPORTED.indexOf(currency) + 1) % Money.SUPPORTED.size]
            }
            Box(Modifier.fillMaxWidth().height(44.dp), contentAlignment = Alignment.TopCenter) {
                if (mode == EntryMode.EXPENSE || choosesAccount) Row(
                    Modifier.height(36.dp).semantics { testTag = "source" }.tap { panel = Panel.SOURCE }.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    val tint = if (over) colors.negative else colors.dim
                    RawText(source?.title ?: if (choosesAccount) accountName(account) else tr("My money"), style = Type.small, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (left != null) {
                        RawText("·", style = Type.small, color = tint)
                        Text(if (over) "${Money.format(left.abs(), shownCurrency)} over" else "${Money.format(left, shownCurrency)} left", style = Type.small, color = tint, maxLines = 1)
                    }
                    Glyph(R.drawable.ic_chevron_down_outline, tint, size = 12.dp)
                }
            }
            if (mode != EntryMode.RECEIVED) QuickLabels(description, category?.name, quick[categoryKind].orEmpty(), { panel = Panel.LABEL }) { l ->
                if (l == description) {
                    description = ""
                    categoryId = null
                } else {
                    description = l
                    categoryId = vm.categoryFor(l, categoryKind)
                }
            }
            else Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) {
                when {
                    funding -> Unit
                    else -> {
                        OptionPill(description.ifBlank { null }, "What for?") { panel = Panel.PURPOSE }
                        OptionPill(person.ifBlank { null }, "From who?") { panel = Panel.PERSON }
                    }
                }
            }
            Keypad(Modifier.padding(top = 14.dp)) { raw = Calc.press(raw, it) }
            PrimaryButton(
                if (over) "Save anyway" else "Save", Modifier.fillMaxWidth().padding(top = 8.dp).semantics { testTag = "save" }, enabled = amount != null && !saving,
                container = if (over) colors.negative else colors.accent, content = if (over) colors.onNegative else colors.onAccent, onClick = ::save
            )
        }
        if (panel != null || slide.value > 0f) Column(
            Modifier.matchParentSize().graphicsLayer { translationX = (if (rtl) -1f else 1f) * (1f - slide.value) * size.width }
                .background(if (colors.dark) androidx.compose.ui.graphics.Color(0xFF242427) else colors.sheet).padding(horizontal = 16.dp)
        ) {
            val focus = LocalFocusManager.current
            val close = {
                focus.clearFocus()
                panel = null
            }
            PanelHeader(
                when (lastPanel) {
                    Panel.LABEL -> "Label"
                    Panel.SOURCE -> if (mode == EntryMode.INCOME) "Add to" else "Pay from"
                    Panel.PURPOSE -> "What for?"
                    Panel.PERSON -> "From who?"
                    Panel.DATE -> "Date"
                }, close
            )
            when (lastPanel) {
                Panel.LABEL -> LabelPanel(
                    description, categoryId, prefs.labels.takeIf { mode == EntryMode.EXPENSE }.orEmpty(),
                    books?.categories.orEmpty().filter { it.kind == categoryKind && !it.archived }, { vm.categoryFor(it, categoryKind)?.let { c -> books?.categoriesById?.get(c) } },
                    onText = { description = it },
                    onLabel = {
                        description = it
                        vm.categoryFor(it, categoryKind)?.let { c -> categoryId = c }
                        close()
                    },
                    onCategory = {
                        categoryId = it
                        close()
                    }
                )
                Panel.SOURCE -> SourcePanel(
                    if (choosesAccount) open else emptyList(), { books?.balances?.get(it)?.get(shownCurrency) ?: BigDecimal.ZERO }, account?.id, shownCurrency,
                    if (mode == EntryMode.INCOME) emptyList()
                    else books?.allocations.orEmpty().filter { it.status == AllocationStatus.ACTIVE || it.id == sourceId }.filter { edit == null || it.currency == edit.currency },
                    { books?.summaries?.get(it)?.remaining ?: BigDecimal.ZERO }, sourceId, { it.personId?.let { p -> books?.peopleById?.get(p) } },
                    onAccount = {
                        accountId = it
                        sourceId = null
                        close()
                    }
                ) {
                    sourceId = it
                    close()
                }
                Panel.PURPOSE -> PurposePanel(description, kind, { description = it }) { kind = it }
                Panel.PERSON -> PersonPanel(person, books?.people.orEmpty(), { person = it }) {
                    person = it
                    close()
                }
                Panel.DATE -> MonthGrid(date, date, Modifier.padding(top = 8.dp), latest = LocalDate.now()) {
                    day = it.toString()
                    close()
                }
            }
        }
    }
}

@Composable
private fun AmountLine(raw: String, mode: EntryMode, currency: String, fixed: Boolean, onCurrency: () -> Unit) {
    val math = Calc.isMath(raw)
    val text = if (math) Calc.value(raw)?.let { Money.number(it) } ?: "0" else Calc.shown(raw)
    val tint = if (raw.isEmpty()) colors.faint else if (mode == EntryMode.EXPENSE) colors.negative else colors.positive
    val sign = if (raw.isEmpty()) "" else if (mode == EntryMode.EXPENSE) "−" else "+"
    val size = when {
        text.length > 10 -> 44.sp
        text.length > 7 -> 54.sp
        else -> Type.entry.fontSize
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(Modifier.fillMaxWidth().height(26.dp), contentAlignment = Alignment.BottomCenter) {
            if (math) RawText(
                Calc.shown(raw), style = Type.headline.copy(fontWeight = Type.bodyMedium.fontWeight).fit(raw, 26), color = colors.dim, maxLines = 1,
                modifier = Modifier.padding(horizontal = 12.dp).semantics { testTag = "sum" }
            )
        }
        Row(Modifier.fillMaxWidth().height(78.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            RawText(sign + text, style = Type.entry.copy(fontSize = size), color = tint, maxLines = 1, modifier = Modifier.semantics { testTag = "amount" })
            Row(Modifier.height(44.dp).tap(!fixed, onCurrency).padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                RawText(currency, style = Type.title, color = colors.dim)
                if (!fixed) Glyph(R.drawable.ic_chevron_down_outline, colors.dim, Modifier.padding(start = 3.dp), size = 13.dp)
            }
        }
    }
}

@Composable
private fun QuickLabels(chosen: String, category: String?, labels: List<String>, onMore: () -> Unit, onPick: (String) -> Unit) {
    val own = chosen.ifBlank { null }?.takeIf { it !in labels }
    val scroll = key(labels) { rememberLazyListState() }
    LazyRow(Modifier.fillMaxWidth().height(44.dp), scroll, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
        if (own != null) item(key = "own") { Choice(own, true, translate = false, onClick = onMore) }
        else if (chosen.isBlank() && category != null) item(key = "category") { Choice(category, true, onClick = onMore) }
        items(labels, key = { "l-$it" }) { l -> Choice(l, l == chosen, translate = l in StarterLabels) { onPick(l) } }
        item(key = "more") { Choice(if (labels.isEmpty() && own == null && category == null) "Label" else "More", false, onClick = onMore) }
    }
}

@Composable
private fun RowScope.OptionPill(value: String?, placeholder: String, onClick: () -> Unit) {
    Box(
        Modifier.weight(1f, fill = false).height(44.dp).tap(onClick = onClick).clip(CircleShape).background(colors.fillStrong).padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        if (value != null) RawText(value, style = Type.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        else Text(placeholder, style = Type.bodyMedium, color = colors.dim, maxLines = 1)
    }
}

@Composable
private fun Keypad(modifier: Modifier, onKey: (Char) -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(modifier.fillMaxWidth()) {
            listOf("123/", "456*", "789-", ".0<+").forEach { row ->
                Row { row.forEach { c -> Key(c, Modifier.weight(if (Calc.isMath(c.toString())) 0.72f else 1f)) { onKey(c) } } }
            }
        }
    }
}

@Composable
private fun Key(symbol: Char, modifier: Modifier, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val fill = colors.fillStrong
    val shade = animateFloatAsState(if (pressed) 1f else 0f, tween(if (pressed) 0 else 320), label = "key")
    Box(
        modifier.height(54.dp).semantics { testTag = "key-$symbol" }.clickable(source, null, role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center
    ) {
        Box(Modifier.matchParentSize().graphicsLayer { alpha = shade.value }.clip(CircleShape).background(fill))
        if (symbol == '<') Glyph(R.drawable.ic_backspace_outline, colors.ink, size = 27.dp, label = "Delete")
        else when (symbol) {
            '/' -> RawText("÷", style = Type.key, color = colors.accent)
            '*' -> RawText("×", style = Type.key, color = colors.accent)
            '-' -> RawText("−", style = Type.key, color = colors.accent)
            '+' -> RawText("+", style = Type.key, color = colors.accent)
            else -> RawText(symbol.toString(), style = Type.key)
        }
    }
}

@Composable
private fun PanelHeader(title: String, onBack: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) {
        Row(Modifier.align(Alignment.CenterStart).height(44.dp).tap(onClick = onBack), verticalAlignment = Alignment.CenterVertically) {
            Glyph(R.drawable.ic_chevron_back_outline, colors.accent, size = 26.dp, mirror = true)
            Text("Done", style = Type.headline, color = colors.accent)
        }
        Text(title, style = Type.headline, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Tick() = Glyph(R.drawable.ic_checkmark_outline, colors.accent, size = 22.dp)

@Composable
private fun LabelPanel(
    text: String,
    categoryId: String?,
    labels: List<String>,
    categories: List<CategoryEntity>,
    guess: (String) -> CategoryEntity?,
    onText: (String) -> Unit,
    onLabel: (String) -> Unit,
    onCategory: (String) -> Unit
) {
    LazyColumn(contentPadding = PaddingValues(top = 10.dp, bottom = 24.dp)) {
        item { FormGroup { FieldRow("Description", text, onText, placeholder = "Type your own") } }
        if (labels.isNotEmpty()) item { Spacer(Modifier.height(16.dp)) }
        itemsIndexed(labels, key = { _, l -> "label-$l" }) { i, l ->
            val match = guess(l)
            ListRow(
                l, Modifier.clip(groupShape(i == 0, i == labels.lastIndex)).background(colors.fill), divider = i > 0, minHeight = 56.dp,
                leading = { GlyphCircle(categoryIcon(match?.icon), match?.tint ?: parseColor(null), 38.dp) }, trailing = if (l == text) ({ Tick() }) else null
            ) { onLabel(l) }
        }
        item { Text("Category", style = Type.bodyStrong, modifier = Modifier.padding(start = 4.dp, top = 22.dp, bottom = 8.dp)) }
        itemsIndexed(categories, key = { _, c -> "category-${c.id}" }) { i, c ->
            ListRow(
                c.name, Modifier.clip(groupShape(i == 0, i == categories.lastIndex)).background(colors.fill), divider = i > 0, minHeight = 56.dp,
                leading = { GlyphCircle(categoryIcon(c.icon), c.tint, 38.dp) }, trailing = if (c.id == categoryId) ({ Tick() }) else null
            ) { onCategory(c.id) }
        }
    }
}

@Composable
private fun SourcePanel(
    accounts: List<Account>, balance: (String) -> BigDecimal, account: String?, currency: String, allocations: List<Allocation>, left: (String) -> BigDecimal, selected: String?,
    owner: (Allocation) -> PersonEntity?, onAccount: (String?) -> Unit, onPick: (String?) -> Unit
) {
    LazyColumn(contentPadding = PaddingValues(top = 10.dp, bottom = 24.dp)) {
        item {
            Group(container = colors.fill) {
                if (accounts.isEmpty()) ListRow("My money", minHeight = 56.dp, trailing = if (selected == null) ({ Tick() }) else null) { onPick(null) }
                accounts.forEachIndexed { i, a ->
                    ListRow(
                        accountName(a), value = shortMoney(balance(a.id), currency), valueColor = colors.dim, divider = i > 0, minHeight = 58.dp, translateTitle = false,
                        leading = { GlyphCircle(accountIcon(a), accountTint(a), 38.dp) }, trailing = if (selected == null && a.id == account) ({ Tick() }) else null
                    ) { onAccount(a.id) }
                }
            }
        }
        if (allocations.isNotEmpty()) item { Text("Held for others", style = Type.bodyStrong, modifier = Modifier.padding(start = 4.dp, top = 22.dp, bottom = 8.dp)) }
        itemsIndexed(allocations, key = { _, a -> a.id }) { i, a ->
            val person = owner(a)
            ListRow(
                a.title, Modifier.clip(groupShape(i == 0, i == allocations.lastIndex)).background(colors.fill), value = shortMoney(left(a.id), a.currency), valueColor = colors.dim,
                divider = i > 0, dividerInset = if (person != null) 68.dp else 16.dp, minHeight = 58.dp, translateTitle = false,
                leading = if (person != null) ({ PersonFace(person.name, person.avatar, 38.dp) }) else null, trailing = if (a.id == selected) ({ Tick() }) else null
            ) { onPick(a.id) }
        }
    }
}

@Composable
private fun PurposePanel(text: String, kind: AllocationKind, onText: (String) -> Unit, onKind: (AllocationKind) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(top = 10.dp, bottom = 24.dp)) {
        item { FormGroup { FieldRow("Title", text, onText, placeholder = "Shopping") } }
        item { Text("This money is", style = Type.bodyStrong, modifier = Modifier.padding(start = 4.dp, top = 22.dp, bottom = 8.dp)) }
        item {
            FormGroup {
                kinds.forEachIndexed { i, (k, label) ->
                    ListRow(label, divider = i > 0, dividerInset = 16.dp, minHeight = 54.dp, titleStyle = Type.body, trailing = if (k == kind) ({ Tick() }) else null) { onKind(k) }
                }
            }
        }
    }
}

@Composable
private fun PersonPanel(text: String, people: List<PersonEntity>, onText: (String) -> Unit, onPick: (String) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(top = 10.dp, bottom = 24.dp)) {
        item { FormGroup { FieldRow("Name", text, onText, placeholder = "New person") } }
        if (people.isNotEmpty()) item { Spacer(Modifier.height(16.dp)) }
        itemsIndexed(people, key = { _, p -> p.id }) { i, p ->
            ListRow(
                p.name, Modifier.clip(groupShape(i == 0, i == people.lastIndex)).background(colors.fill), divider = i > 0, minHeight = 56.dp, translateTitle = false,
                leading = { PersonFace(p.name, p.avatar, 40.dp) }, trailing = if (p.name == text) ({ Tick() }) else null
            ) { onPick(p.name) }
        }
    }
}
