package app.moneymanager.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneymanager.R
import app.moneymanager.data.FaceStore
import app.moneymanager.data.PersonEntity
import app.moneymanager.domain.CurrencyTotals
import app.moneymanager.domain.DebtDirection
import app.moneymanager.domain.DebtStatus
import app.moneymanager.domain.Faces
import app.moneymanager.domain.TxQuery
import app.moneymanager.ui.AllocationView
import app.moneymanager.ui.AppViewModel
import app.moneymanager.ui.i18n.Text
import app.moneymanager.ui.i18n.tr
import app.moneymanager.ui.kit.*
import app.moneymanager.ui.theme.Type
import app.moneymanager.ui.theme.colors
import app.moneymanager.ui.theme.over
import java.util.UUID
import androidx.compose.material3.Text as RawText

@Composable
fun PersonScreen(vm: AppViewModel, id: String, open: (String) -> Unit, onBack: () -> Unit) {
    val books by vm.books.collectAsStateWithLifecycle()
    val people by vm.people.collectAsStateWithLifecycle()
    val debts by vm.debts.collectAsStateWithLifecycle()
    val loadedPrefs by vm.prefs.collectAsStateWithLifecycle()
    val overlays = LocalOverlays.current
    val b = books
    val all = people
    val prefs = loadedPrefs
    val view = all?.firstOrNull { it.person.id == id }
    if (b == null || prefs == null || view == null) {
        Box(Modifier.fillMaxSize().background(colors.background))
        if (all != null && view == null) LaunchedEffect(Unit) { onBack() }
        return
    }
    val person = view.person
    val hue = hueFor(person.name)
    val money = remember(b, id) { b.allocations.filter { it.personId == id }.map { AllocationView(it, b.summaries.getValue(it.id), person) } }
    val owed = debts.orEmpty().filter { it.debt.personId == id }
    val days = remember(b, id) {
        val held = b.allocations.filter { it.personId == id }
        val heldIds = held.mapTo(HashSet()) { it.id }
        val debtIds = b.debts.filter { it.personId == id }.mapTo(HashSet()) { it.id }
        TxQuery.groupByDay(b.transactions.filter { it.personId == id || it.allocationId in heldIds || it.debtId in debtIds }, b.allocations, held)
    }
    val figures = buildList {
        fun put(label: String, totals: CurrencyTotals, tint: Color?) {
            val parts = totals.filterValues { it.signum() != 0 }
            if (parts.isNotEmpty()) add(Triple(label, parts, tint))
        }
        put("Still held for them", view.summary.remainingInTheirAllocations, null)
        put("Spent from their money", view.summary.spentFromTheirAllocations, colors.negative)
        put("They owe me", view.summary.owedToMe, colors.positive)
        put("I owe them", view.summary.iOweThem, colors.negative)
    }

    Page(
        person.name, onBack = onBack, translateTitle = false, largeTitle = false,
        washFirst = hue.over(Color.Black, 0.5f).copy(alpha = if (colors.dark) 0.62f else 0.16f), washSecond = hue.over(Color.Black, 0.25f).copy(alpha = if (colors.dark) 0.5f else 0.08f),
        trailing = {
            GlyphButton(R.drawable.ic_ellipsis_horizontal_circle_outline, "More", size = 28.dp) {
                overlays.show {
                    ActionList(person.name, listOf(
                        SheetAction("Edit", R.drawable.ic_create_outline) { overlays.show { PersonSheet(vm, person) } },
                        SheetAction("Change picture", R.drawable.ic_happy) { overlays.show { FacePicker(vm, person) } },
                        SheetAction("Delete", R.drawable.ic_trash_outline, destructive = true) {
                            overlays.confirm("Delete person?", "Their records stay in the app but are no longer linked to this person.") { vm.deletePerson(id) }
                        }
                    ))
                }
            }
        }
    ) {
        item(key = "person") {
            Column(Modifier.fillMaxWidth().padding(bottom = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.tap { overlays.show { FacePicker(vm, person) } }.semantics { testTag = "face" }) {
                    PersonFace(person.name, person.avatar, 118.dp)
                    Box(
                        Modifier.align(Alignment.BottomEnd).size(34.dp).clip(CircleShape).background(colors.background).padding(3.dp).clip(CircleShape).background(colors.fillStrong),
                        contentAlignment = Alignment.Center
                    ) { Glyph(R.drawable.ic_create_outline, colors.ink, size = 15.dp, label = "Change picture") }
                }
                RawText(person.name, style = Type.large.fit(person.name, 18), maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
                val about = listOfNotNull(person.label, person.phone).joinToString(" · ")
                if (about.isNotEmpty()) RawText(about, style = Type.body, color = colors.dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (figures.isNotEmpty()) item(key = "figures") {
            Group {
                figures.forEachIndexed { i, (label, totals, tint) ->
                    val parts = ArrayList<String>()
                    for ((currency, value) in totals) parts.add(fullMoney(if (label == "Spent from their money") value.negate() else value, currency))
                    ListRow(label, value = parts.joinToString("  "), valueColor = tint ?: colors.ink, valueStyle = Type.bodyStrong, divider = i > 0, dividerInset = 16.dp, minHeight = 54.dp, titleStyle = Type.body)
                }
            }
        }
        if (money.isNotEmpty()) {
            item(key = "money") { SectionTitle("Money they gave you") }
            allocationRows(money, open, showPerson = false)
        }
        if (owed.isNotEmpty()) item(key = "debts") {
            Column {
                SectionTitle("Debts")
                Group {
                    owed.forEachIndexed { i, d ->
                        val owe = d.debt.direction == DebtDirection.I_OWE
                        val settled = d.debt.archived || d.summary.status == DebtStatus.PAID
                        ListRow(
                            d.debt.description.ifBlank { tr(if (owe) "I owe" else "Owed to me") }, subtitle = if (settled) "Settled" else d.dueText(),
                            value = shortMoney(if (settled) d.summary.original else d.summary.outstanding, d.debt.currency),
                            valueColor = if (settled) colors.dim else if (owe) colors.negative else colors.positive, valueStyle = Type.bodyStrong,
                            divider = i > 0, dividerInset = 16.dp, minHeight = 64.dp, translateTitle = false, chevron = true
                        ) { overlays.show { DebtSheet(vm, d.debt.id) } }
                    }
                }
            }
        }
        if (days.isEmpty()) item(key = "none") { EmptyNote("Nothing here yet", "Money, spending and debts with this person show up here.") }
        else {
            item(key = "history") { SectionTitle("History", top = 30.dp) }
            dayRows(days, b, open, firstTop = 0.dp, showOwner = false) { t -> overlays.show { EditSheet(vm, prefs, t) } }
        }
    }
}

@Composable
fun PersonSheet(vm: AppViewModel, old: PersonEntity?) {
    val overlays = LocalOverlays.current
    var name by remember { mutableStateOf(old?.name.orEmpty()) }
    var label by remember { mutableStateOf(old?.label.orEmpty()) }
    var phone by remember { mutableStateOf(old?.phone.orEmpty()) }
    FormSheet(if (old == null) "Add person" else "Person", name.isNotBlank(), onSave = {
        val base = old ?: PersonEntity(UUID.randomUUID().toString(), name.trim())
        vm.savePerson(base.copy(name = name.trim(), label = label.trim().ifBlank { null }, phone = phone.trim().ifBlank { null }))
        overlays.dismiss()
    }) {
        FormGroup {
            FieldRow("Name", name, { name = it })
            FieldRow("Relationship", label, { label = it }, divider = true, placeholder = "Brother")
            FieldRow("Phone", phone, { phone = it }, divider = true, phone = true)
        }
    }
}

@Composable
fun FacePicker(vm: AppViewModel, person: PersonEntity) {
    val overlays = LocalOverlays.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            overlays.dismiss()
            vm.setPhoto(person, uri) { overlays.toast("That picture couldn't be opened") }
        }
    }
    fun choose(avatar: String) {
        vm.savePerson(person.copy(avatar = avatar))
        overlays.dismiss()
    }
    Column {
        SheetHeader("Picture") { overlays.dismiss() }
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton("Use a photo", Modifier.weight(1f)) { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                SecondaryButton("Use the letter", Modifier.weight(1f)) { choose(FaceStore.LETTER) }
            }
            Faces.all.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    row.forEach { face ->
                        val on = face == person.avatar
                        Box(
                            Modifier.size(78.dp).semantics { testTag = "face-$face"; selected = on }.tap { choose(face) }.then(if (on) Modifier.border(3.dp, colors.accent, CircleShape) else Modifier),
                            contentAlignment = Alignment.Center
                        ) { PersonFace(person.name, face, 68.dp) }
                    }
                }
            }
        }
    }
}
