package app.moneymanager.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneymanager.R
import app.moneymanager.data.CategoryEntity
import app.moneymanager.data.PersonEntity
import app.moneymanager.data.Prefs
import app.moneymanager.domain.*
import app.moneymanager.ui.AppViewModel
import app.moneymanager.ui.i18n.Text
import app.moneymanager.ui.i18n.tr
import app.moneymanager.ui.kit.*
import app.moneymanager.ui.theme.Type
import app.moneymanager.ui.theme.colors
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID
import androidx.compose.material3.Text as RawText

@Composable
fun BudgetsScreen(vm: AppViewModel, prefs: Prefs, onBack: (() -> Unit)?) {
    val state by vm.budgets.collectAsStateWithLifecycle()
    val overlays = LocalOverlays.current
    Page("Budgets", onBack = onBack, trailing = { GlyphButton(R.drawable.ic_add_outline, "New budget", size = 30.dp) { overlays.show { BudgetSheet(vm, prefs, null) } } }) {
        val rows = state ?: return@Page
        if (rows.isEmpty()) item(key = "none") { EmptyNote("No budgets yet", "Set a limit for a category or for all personal spending. Money held for other people is excluded by default.") }
        items(rows, key = { it.budget.id }) { r ->
            val p = r.progress
            val used = p.percent.toFloat()
            val hue = if (used >= 100f) colors.negative else if (used >= 80f) Color(0xFFFF9F0A) else colors.positive
            Group(Modifier.animateItem().padding(bottom = 12.dp).tap { overlays.show { BudgetSheet(vm, prefs, r.budget) } }) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            RawText(r.budget.name, style = Type.bodyStrong, maxLines = 1)
                            Text(r.category?.name ?: "All spending", style = Type.small, color = colors.dim)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            RawText(shortMoney(p.remaining.abs(), r.budget.currency), style = Type.headline, color = if (used > 100f) colors.negative else colors.ink)
                            Text(if (used > 100f) "Over by" else "Left", style = Type.small, color = colors.dim)
                        }
                    }
                    Meter(used / 100f, hue, Modifier.padding(vertical = 12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RawText(signedMoney(p.spent, true, r.budget.currency), style = Type.small, color = colors.negative)
                        RawText(" / " + shortMoney(p.limit, r.budget.currency), style = Type.small, color = colors.dim)
                        Spacer(Modifier.weight(1f))
                        Text("${p.daysRemaining} days left", style = Type.small, color = colors.dim)
                    }
                }
            }
        }
    }
}

@Composable
private fun BudgetSheet(vm: AppViewModel, prefs: Prefs, old: Budget?) {
    val overlays = LocalOverlays.current
    val ask = LocalAskNotices.current
    val books by vm.books.collectAsStateWithLifecycle()
    val categories = books?.categories.orEmpty().filter { it.kind == "EXPENSE" && !it.archived }
    var name by remember { mutableStateOf(old?.name.orEmpty()) }
    var limit by remember { mutableStateOf(old?.limit?.stripTrailingZeros()?.toPlainString().orEmpty()) }
    var currency by remember { mutableStateOf(old?.currency ?: prefs.defaultCurrency) }
    var period by remember { mutableStateOf(old?.period ?: BudgetPeriod.MONTHLY) }
    var category by remember { mutableStateOf(old?.categoryId) }
    var start by remember { mutableStateOf<LocalDate?>(old?.customRange?.start ?: LocalDate.now()) }
    var end by remember { mutableStateOf<LocalDate?>(old?.customRange?.end ?: LocalDate.now().plusDays(29)) }
    var entrusted by remember { mutableStateOf(old?.includeEntrusted ?: false) }
    val parsed = Money.parse(limit)
    val from = start
    val to = end
    val range = if (from != null && to != null && !to.isBefore(from)) DateRange(from, to) else null
    FormSheet(if (old == null) "New budget" else "Edit budget", name.isNotBlank() && parsed != null && (period != BudgetPeriod.CUSTOM || range != null), onSave = {
        vm.saveBudget(Budget(old?.id ?: UUID.randomUUID().toString(), name.trim(), category, parsed!!, currency, period, range.takeIf { period == BudgetPeriod.CUSTOM }, entrusted))
        overlays.dismiss()
        ask()
    }) {
        FormGroup {
            FieldRow("Name", name, { name = it }, placeholder = "Food")
            FieldRow("Limit", limit, { limit = it }, divider = true, number = true, placeholder = "0", suffix = currency, error = amountError(limit))
        }
        CurrencySegment(currency) { currency = it }
        Segmented(listOf("Weekly", "Monthly", "Custom"), period.ordinal) { period = BudgetPeriod.entries[it] }
        if (period == BudgetPeriod.CUSTOM) FormGroup {
            DateRow("Start", start, optional = false) { start = it }
            DateRow("End", end, divider = true, optional = false) { end = it }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Choice("All", category == null) { category = null } }
            items(categories, key = { it.id }) { c -> Choice(c.name, category == c.id) { category = c.id } }
        }
        FormGroup { SwitchRow("Include money held for others", entrusted) { entrusted = it } }
        if (old != null) Box(Modifier.fillMaxWidth().height(44.dp).tap {
            overlays.confirm("Delete budget?", "Your transactions stay as they are.") {
                vm.deleteBudget(old.id)
                overlays.dismiss()
                overlays.toast("Deleted") { vm.saveBudget(old) }
            }
        }, contentAlignment = Alignment.Center) { Text("Delete", color = colors.negative) }
    }
}

@Composable
fun GoalsScreen(vm: AppViewModel, prefs: Prefs, onBack: (() -> Unit)?) {
    val state by vm.goals.collectAsStateWithLifecycle()
    val overlays = LocalOverlays.current
    Page("Goals", onBack = onBack, trailing = { GlyphButton(R.drawable.ic_add_outline, "New goal", size = 30.dp) { overlays.show { GoalForm(vm, prefs, null) } } }) {
        val rows = state ?: return@Page
        if (rows.isEmpty()) item(key = "none") { EmptyNote("No savings goals yet", "Contributions are earmarked from your balance, not counted as expenses.") }
        if (rows.isNotEmpty()) item(key = "goals") {
            Group {
                rows.sortedBy { it.goal.status.ordinal }.forEachIndexed { i, r ->
                    val done = r.goal.status != GoalStatus.ACTIVE
                    ListRow(
                        r.goal.name, subtitle = if (done) r.goal.status.name.lowercase().replaceFirstChar { it.uppercase() } else r.goal.targetDate?.let { dayLabel(it) } ?: "${r.progress.percent.toInt()}%",
                        value = shortMoney(r.progress.saved, r.goal.currency), valueStyle = Type.bodyStrong, valueColor = if (done) colors.dim else colors.ink, titleStyle = Type.bodyStrong,
                        divider = i > 0, minHeight = 68.dp, translateTitle = false, leading = { Ring(r.progress.percent.toFloat() / 100f, hueFor(r.goal.id), 44.dp, 4.dp) { Glyph(R.drawable.ic_flag, hueFor(r.goal.id), size = 17.dp) } }
                    ) { overlays.show { GoalSheet(vm, prefs, r.goal.id) } }
                }
            }
        }
    }
}

@Composable
private fun GoalSheet(vm: AppViewModel, prefs: Prefs, id: String) {
    val all by vm.goals.collectAsStateWithLifecycle()
    val overlays = LocalOverlays.current
    val view = all?.firstOrNull { it.goal.id == id } ?: return
    val goal = view.goal
    var adding by remember { mutableStateOf(true) }
    var amount by remember { mutableStateOf("") }
    val parsed = Money.parse(amount)
    val tooMuch = !adding && parsed != null && parsed > view.progress.saved
    fun status(next: GoalStatus) = vm.saveGoal(goal.copy(status = next))
    Column {
        SheetHeader("Goal", trailing = {
            GlyphButton(R.drawable.ic_ellipsis_horizontal_circle_outline, "More", size = 26.dp) {
                overlays.show {
                    ActionList(goal.name, buildList {
                        add(SheetAction("Edit", R.drawable.ic_create_outline) { overlays.show { GoalForm(vm, prefs, goal) } })
                        if (goal.status == GoalStatus.ACTIVE) {
                            add(SheetAction("Pause", R.drawable.ic_close_outline) { status(GoalStatus.PAUSED) })
                            add(SheetAction("Complete", R.drawable.ic_checkmark_circle) { status(GoalStatus.COMPLETED) })
                        } else add(SheetAction("Resume", R.drawable.ic_refresh) { status(GoalStatus.ACTIVE) })
                        if (goal.status != GoalStatus.ARCHIVED) add(SheetAction("Archive", R.drawable.ic_archive) { status(GoalStatus.ARCHIVED) })
                        add(SheetAction("Delete", R.drawable.ic_trash_outline, destructive = true) {
                            overlays.confirm("Delete goal?", "The money saved here goes back to your balance.") { vm.deleteGoal(id) }
                        })
                    })
                }
            }
        }) { overlays.dismiss() }
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Ring(view.progress.percent.toFloat() / 100f, hueFor(id), 172.dp, 16.dp) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val shown = fullMoney(view.progress.saved, goal.currency)
                    RawText(shown, style = Type.figure.fit(shown, 8), maxLines = 1)
                    Text("of ${fullMoney(goal.target, goal.currency)}", style = Type.small, color = colors.dim)
                }
            }
            RawText(goal.name, style = Type.title, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 14.dp))
            view.progress.suggestedMonthly?.let { Text("Save about ${Money.format(it, goal.currency)} / month", style = Type.small, color = colors.dim) }
            if (goal.status == GoalStatus.ACTIVE) Column(Modifier.padding(top = 18.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Segmented(listOf("Add", "Withdraw"), if (adding) 0 else 1) { adding = it == 0 }
                FormGroup { FieldRow("Amount", amount, { amount = it }, number = true, placeholder = "0", suffix = goal.currency, error = amountError(amount) || tooMuch) }
                PrimaryButton("Save", Modifier.fillMaxWidth(), enabled = parsed != null && !tooMuch) {
                    val type = if (adding) TxType.GOAL_CONTRIBUTION else TxType.GOAL_WITHDRAWAL
                    val tx = Transaction(UUID.randomUUID().toString(), type, parsed!!, goal.currency, LocalDateTime.now(), goalId = id)
                    vm.add(tx) { overlays.toast("Saved") { vm.remove(tx) } }
                    amount = ""
                }
            } else Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun GoalForm(vm: AppViewModel, prefs: Prefs, old: Goal?) {
    val overlays = LocalOverlays.current
    var name by remember { mutableStateOf(old?.name.orEmpty()) }
    var target by remember { mutableStateOf(old?.target?.stripTrailingZeros()?.toPlainString().orEmpty()) }
    var currency by remember { mutableStateOf(old?.currency ?: prefs.defaultCurrency) }
    var date by remember { mutableStateOf(old?.targetDate) }
    val parsed = Money.parse(target)
    FormSheet(if (old == null) "New goal" else "Edit goal", name.isNotBlank() && parsed != null, onSave = {
        vm.saveGoal(Goal(old?.id ?: UUID.randomUUID().toString(), name.trim(), parsed!!, currency, date, old?.status ?: GoalStatus.ACTIVE))
        overlays.dismiss()
    }) {
        FormGroup {
            FieldRow("Name", name, { name = it }, placeholder = "Laptop")
            FieldRow("Target", target, { target = it }, divider = true, number = true, placeholder = "0", suffix = currency, error = amountError(target))
            DateRow("Date", date, divider = true) { date = it }
        }
        if (old == null) CurrencySegment(currency) { currency = it }
    }
}

@Composable
fun PeopleScreen(vm: AppViewModel, onBack: (() -> Unit)?) {
    val state by vm.people.collectAsStateWithLifecycle()
    val overlays = LocalOverlays.current
    Page("People", onBack = onBack, trailing = { GlyphButton(R.drawable.ic_add_outline, "Add person", size = 30.dp) { overlays.show { PersonSheet(vm, null) } } }) {
        val rows = state ?: return@Page
        if (rows.isEmpty()) item(key = "none") { EmptyNote("No people yet", "People are added automatically when you name who gave you money or who you owe.") }
        if (rows.isNotEmpty()) item(key = "people") {
            Group {
                rows.forEachIndexed { i, r ->
                    val held = r.summary.remainingInTheirAllocations.entries.firstOrNull { it.value.signum() != 0 }
                    ListRow(
                        r.person.name, subtitle = r.person.label ?: r.person.phone, value = held?.let { shortMoney(it.value, it.key) }, valueStyle = Type.bodyStrong,
                        titleStyle = Type.bodyStrong, divider = i > 0, minHeight = 66.dp, translateTitle = false, chevron = true, leading = { PersonBadge(r.person.name) }
                    ) { overlays.show { PersonSheet(vm, r.person.id) } }
                }
            }
        }
    }
}

@Composable
private fun PersonSheet(vm: AppViewModel, id: String?) {
    val overlays = LocalOverlays.current
    val all by vm.people.collectAsStateWithLifecycle()
    val view = remember { all?.firstOrNull { it.person.id == id } }
    var name by remember { mutableStateOf(view?.person?.name.orEmpty()) }
    var label by remember { mutableStateOf(view?.person?.label.orEmpty()) }
    var phone by remember { mutableStateOf(view?.person?.phone.orEmpty()) }
    FormSheet(if (view == null) "Add person" else "Person", name.isNotBlank(), onSave = {
        val base = view?.person ?: PersonEntity(UUID.randomUUID().toString(), name.trim())
        vm.savePerson(base.copy(name = name.trim(), label = label.trim().ifBlank { null }, phone = phone.trim().ifBlank { null }))
        overlays.dismiss()
    }) {
        view?.summary?.let { s ->
            FormGroup {
                PersonFigure("Still held for them", s.remainingInTheirAllocations, colors.ink, false)
                PersonFigure("Spent from their money", s.spentFromTheirAllocations, colors.negative, true)
                PersonFigure("They owe me", s.owedToMe, colors.positive, true)
                PersonFigure("I owe them", s.iOweThem, colors.negative, true)
            }
        }
        FormGroup {
            FieldRow("Name", name, { name = it })
            FieldRow("Relationship", label, { label = it }, divider = true)
            FieldRow("Phone", phone, { phone = it }, divider = true, phone = true)
        }
        if (view != null) Box(Modifier.fillMaxWidth().height(44.dp).tap {
            overlays.confirm("Delete person?", "Their records stay in the app but are no longer linked to this person.") {
                vm.deletePerson(view.person.id)
                overlays.dismiss()
            }
        }, contentAlignment = Alignment.Center) { Text("Delete", color = colors.negative) }
    }
}

@Composable
private fun PersonFigure(label: String, totals: CurrencyTotals, tint: Color, divider: Boolean) {
    val parts = ArrayList<String>()
    for ((currency, value) in totals) if (value.signum() != 0) parts.add(fullMoney(value, currency))
    ListRow(label, value = if (parts.isEmpty()) "0" else parts.joinToString("  "), valueColor = if (parts.isEmpty()) colors.dim else tint, divider = divider, dividerInset = 16.dp, minHeight = 50.dp, titleStyle = Type.body)
}

private val iconChoices = listOf(
    "shopping_cart", "restaurant", "local_cafe", "directions_bus", "directions_car", "local_gas_station", "train", "flight", "shopping_bag", "checkroom", "storefront", "home", "key", "bolt",
    "water_drop", "wifi", "phone_android", "laptop_mac", "build", "health_and_safety", "medical_services", "fitness_center", "sports_esports", "movie", "music_note", "school", "child_care", "pets",
    "favorite", "spa", "card_giftcard", "payments", "savings", "trending_up", "category"
)
private val colorChoices = listOf("#25A34A", "#DD7A10", "#1A93C4", "#0A7CF0", "#C2417F", "#8A5AE0", "#C98A08", "#E2453D", "#0D9488", "#64708A")

@Composable
fun CategoriesScreen(vm: AppViewModel, onBack: () -> Unit) {
    val books by vm.books.collectAsStateWithLifecycle()
    val overlays = LocalOverlays.current
    Page("Categories", onBack = onBack, trailing = { GlyphButton(R.drawable.ic_add_outline, "New category", size = 30.dp) { overlays.show { CategorySheet(vm, null) } } }) {
        val all = books?.categories ?: return@Page
        listOf("Expense" to all.filter { it.kind == "EXPENSE" && !it.archived }, "Income" to all.filter { it.kind == "INCOME" && !it.archived }, "Archived" to all.filter { it.archived })
            .filter { it.second.isNotEmpty() }.forEachIndexed { s, (title, list) ->
                item(key = title) {
                    Column {
                        SectionTitle(title, top = if (s == 0) 4.dp else 30.dp)
                        Group {
                            list.forEachIndexed { i, c ->
                                ListRow(c.name, divider = i > 0, minHeight = 56.dp, chevron = true, leading = { GlyphCircle(categoryIcon(c.icon), c.tint, 38.dp) }) { overlays.show { CategorySheet(vm, c) } }
                            }
                        }
                    }
                }
            }
    }
}

@Composable
private fun CategorySheet(vm: AppViewModel, category: CategoryEntity?) {
    val overlays = LocalOverlays.current
    val shownName = category?.name?.let { tr(it) }.orEmpty()
    var name by remember { mutableStateOf(shownName) }
    var kind by remember { mutableStateOf(category?.kind ?: "EXPENSE") }
    var icon by remember { mutableStateOf(category?.icon ?: "category") }
    var color by remember { mutableStateOf(category?.colorHex ?: colorChoices.first()) }
    FormSheet(if (category == null) "New category" else "Category", name.isNotBlank(), onSave = {
        val clean = if (category != null && name == shownName) category.name else name.trim()
        val base = category ?: CategoryEntity(UUID.randomUUID().toString(), clean, kind, icon, color, sortOrder = 999)
        vm.saveCategory(base.copy(name = clean, kind = kind, icon = icon, colorHex = color))
        overlays.dismiss()
    }) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { GlyphCircle(categoryIcon(icon), parseColor(color), 72.dp) }
        FormGroup { FieldRow("Name", name, { name = it }) }
        if (category == null) Segmented(listOf("Expense", "Income"), if (kind == "EXPENSE") 0 else 1) { kind = if (it == 0) "EXPENSE" else "INCOME" }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) { items((listOf(category?.colorHex) + colorChoices).filterNotNull().distinct()) { c -> Box(Modifier.tap { color = c }) { GlyphCircle(if (c == color) R.drawable.ic_checkmark_outline else R.drawable.ic_splash_empty, parseColor(c), 44.dp) } } }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) { items(iconChoices) { n -> Box(Modifier.tap { icon = n }) { GlyphCircle(categoryIcon(n), if (n == icon) parseColor(color) else Color(0xFF7C7C84), 44.dp) } } }
        if (category != null) FormGroup {
            if (!category.archived) {
                ListRow("Move up", minHeight = 52.dp, titleStyle = Type.body, trailing = { Glyph(R.drawable.ic_arrow_up_outline, colors.dim, size = 20.dp) }) { vm.moveCategory(category, -1) }
                ListRow("Move down", minHeight = 52.dp, titleStyle = Type.body, divider = true, dividerInset = 16.dp, trailing = { Glyph(R.drawable.ic_arrow_down_outline, colors.dim, size = 20.dp) }) { vm.moveCategory(category, 1) }
            }
            ListRow(if (category.archived) "Restore" else "Archive", minHeight = 52.dp, titleStyle = Type.body, divider = !category.archived, dividerInset = 16.dp) {
                vm.saveCategory(category.copy(archived = !category.archived))
                overlays.dismiss()
            }
        }
    }
}

@Composable
fun LabelsScreen(vm: AppViewModel, prefs: Prefs, onBack: () -> Unit) {
    val overlays = LocalOverlays.current
    Page("Labels", onBack = onBack, trailing = { GlyphButton(R.drawable.ic_add_outline, "Add label", size = 30.dp) { overlays.show { LabelSheet(vm, prefs, null) } } }) {
        if (prefs.labels.isEmpty()) item(key = "none") { EmptyNote("No labels yet", "Labels like Water or Coffee fill an expense in one tap.") }
        else item(key = "labels") {
            Group {
                prefs.labels.forEachIndexed { i, l ->
                    val c = vm.categoryFor(l, "EXPENSE")?.let { vm.books.value?.categoriesById?.get(it) }
                    ListRow(l, divider = i > 0, minHeight = 56.dp, chevron = true, leading = { GlyphCircle(categoryIcon(c?.icon), c?.tint ?: parseColor(null), 38.dp) }) { overlays.show { LabelSheet(vm, prefs, l) } }
                }
            }
        }
    }
}

@Composable
private fun LabelSheet(vm: AppViewModel, prefs: Prefs, label: String?) {
    val overlays = LocalOverlays.current
    var text by remember { mutableStateOf(label.orEmpty()) }
    val clean = text.trim()
    val free = prefs.labels.none { it != label && it.equals(clean, true) }
    FormSheet(if (label == null) "Add label" else "Edit label", clean.isNotEmpty() && free, onSave = {
        val next = if (label == null) prefs.labels + clean else prefs.labels.map { if (it == label) clean else it }
        vm.edit { setSavedDescriptions(next) }
        overlays.dismiss()
    }) {
        FormGroup { FieldRow("Label", text, { text = it }, error = !free) }
        if (label != null) Box(Modifier.fillMaxWidth().height(44.dp).tap {
            vm.edit { setSavedDescriptions(prefs.labels - label) }
            overlays.dismiss()
            overlays.toast("Deleted") { vm.edit { setSavedDescriptions(prefs.labels) } }
        }, contentAlignment = Alignment.Center) { Text("Delete", color = colors.negative) }
    }
}
