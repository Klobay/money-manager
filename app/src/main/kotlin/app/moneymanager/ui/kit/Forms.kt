package app.moneymanager.ui.kit

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.moneymanager.R
import app.moneymanager.domain.Money
import app.moneymanager.ui.i18n.LocalArabic
import app.moneymanager.ui.i18n.Text
import app.moneymanager.ui.i18n.appLocale
import app.moneymanager.ui.i18n.tr
import app.moneymanager.ui.theme.Smooth
import app.moneymanager.ui.theme.Type
import app.moneymanager.ui.theme.colors
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import androidx.compose.material3.Text as RawText

@Composable
fun SheetHeader(title: String, trailing: (@Composable () -> Unit)? = null, onClose: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
        CloseButton(Modifier.align(Alignment.CenterStart), onClose)
        Text(title, style = Type.headline, maxLines = 1, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 64.dp))
        Box(Modifier.align(Alignment.CenterEnd)) { trailing?.invoke() }
    }
}

@Composable
fun CloseButton(modifier: Modifier = Modifier, onClose: () -> Unit) {
    Box(modifier.size(44.dp).tap(onClick = onClose), contentAlignment = Alignment.Center) {
        Box(Modifier.size(34.dp).clip(CircleShape).background(colors.fillStrong), contentAlignment = Alignment.Center) {
            Glyph(R.drawable.ic_close_outline, colors.dim, size = 21.dp, label = "Close")
        }
    }
}

@Composable
fun FormSheet(title: String, canSave: Boolean, saveLabel: String = "Save", onSave: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val overlays = LocalOverlays.current
    Column {
        SheetHeader(title) { overlays.dismiss() }
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp), content = content
        )
        PrimaryButton(saveLabel, Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp), enabled = canSave) { onSave() }
    }
}

@Composable
fun FormGroup(content: @Composable ColumnScope.() -> Unit) = Group(container = colors.fill, content = content)

@Composable
fun FieldRow(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    divider: Boolean = false,
    placeholder: String = "",
    number: Boolean = false,
    phone: Boolean = false,
    suffix: String? = null,
    error: Boolean = false
) {
    val style = Type.body.copy(color = if (error) colors.negative else colors.ink, textAlign = TextAlign.End)
    Row(
        Modifier.fillMaxWidth().then(if (divider) Modifier.rowDivider(colors.separator, 16.dp) else Modifier).heightIn(min = 54.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(label, style = Type.body)
        BasicTextField(
            value, onChange, Modifier.weight(1f).padding(vertical = 14.dp), textStyle = style, singleLine = true, cursorBrush = SolidColor(colors.accent),
            keyboardOptions = KeyboardOptions(
                keyboardType = if (number) KeyboardType.Decimal else if (phone) KeyboardType.Phone else KeyboardType.Text,
                capitalization = if (number || phone) KeyboardCapitalization.None else KeyboardCapitalization.Sentences
            ),
            decorationBox = { field ->
                Box(contentAlignment = Alignment.CenterEnd) {
                    if (value.isEmpty()) Text(placeholder, color = colors.faint, maxLines = 1)
                    field()
                }
            }
        )
        if (suffix != null) RawText(suffix, style = Type.body, color = colors.dim)
    }
}

fun amountError(text: String) = text.isNotBlank() && Money.parse(text) == null

@Composable
fun Segmented(options: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    BoxWithConstraints(modifier.fillMaxWidth().clip(CircleShape).background(colors.fill).padding(3.dp)) {
        val cell = maxWidth / options.size
        val offset by animateDpAsState(cell * selected, tween(320, easing = Smooth), label = "segment")
        Box(Modifier.offset(x = offset).width(cell).height(38.dp).clip(CircleShape).background(colors.raised))
        Row {
            options.forEachIndexed { i, label ->
                Box(
                    Modifier.weight(1f).height(38.dp).semantics { this.selected = i == selected }
                        .clickable(remember { MutableInteractionSource() }, null, role = Role.Tab) { onSelect(i) },
                    contentAlignment = Alignment.Center
                ) { Text(label, style = if (i == selected) Type.small.copy(fontWeight = Type.bodyStrong.fontWeight) else Type.small, maxLines = 1) }
            }
        }
    }
}

@Composable
fun CurrencySegment(selected: String, onSelect: (String) -> Unit) =
    Segmented(Money.SUPPORTED, Money.SUPPORTED.indexOf(selected).coerceAtLeast(0)) { onSelect(Money.SUPPORTED[it]) }

@Composable
fun Choice(text: String, selected: Boolean, translate: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.height(44.dp).semantics { this.selected = selected }.tap(onClick = onClick).clip(CircleShape)
            .background(if (selected) colors.accent else colors.fill).padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, style = Type.bodyMedium, color = if (selected) colors.onAccent else colors.ink, maxLines = 1, translate = translate) }
}

@Composable
fun PersonField(value: String, onChange: (String) -> Unit, people: List<String>, label: String = "Person") {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FormGroup { FieldRow(label, value, onChange, placeholder = "Name") }
        if (people.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(people, key = { it }) { p -> Choice(p, p.equals(value.trim(), ignoreCase = true), translate = false) { onChange(p) } }
        }
    }
}

@Composable
fun SwitchRow(label: String, checked: Boolean, divider: Boolean = false, subtitle: String? = null, onChange: (Boolean) -> Unit) {
    ListRow(label, subtitle = subtitle, divider = divider, dividerInset = 16.dp, minHeight = 56.dp, trailing = { Toggle(checked) }) { onChange(!checked) }
}

@Composable
fun Toggle(checked: Boolean) {
    val x by animateDpAsState(if (checked) 22.dp else 2.dp, tween(240, easing = Smooth), label = "toggle")
    Box(Modifier.size(50.dp, 30.dp).clip(CircleShape).background(if (checked) colors.accent else colors.fillStrong)) {
        Box(Modifier.offset(x = x, y = 2.dp).size(26.dp).clip(CircleShape).background(Color.White))
    }
}

@Composable
fun dayLabel(date: LocalDate): String {
    val today = LocalDate.now()
    val arabic = LocalArabic.current
    return when (date) {
        today -> tr("Today")
        today.minusDays(1) -> tr("Yesterday")
        else -> remember(date, arabic) {
            date.format(DateTimeFormatter.ofPattern(if (date.year == today.year) "EEE, d MMM" else "d MMM yyyy", appLocale(arabic)))
        }
    }
}

@Composable
fun DateRow(label: String, date: LocalDate?, divider: Boolean = false, optional: Boolean = true, onChange: (LocalDate?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column {
        ListRow(label, value = date?.let { dayLabel(it) } ?: tr("None"), valueColor = if (date == null) colors.faint else colors.accent, titleStyle = Type.body, divider = divider, dividerInset = 16.dp, minHeight = 54.dp) { open = !open }
        AnimatedVisibility(open) {
            Column {
                MonthGrid(date ?: LocalDate.now(), date, Modifier.padding(horizontal = 12.dp)) { onChange(it); open = false }
                if (optional && date != null) Box(Modifier.fillMaxWidth().height(44.dp).tap { onChange(null); open = false }, contentAlignment = Alignment.Center) {
                    Text("Clear", color = colors.negative)
                }
            }
        }
    }
}

@Composable
fun MonthGrid(start: LocalDate, selected: LocalDate?, modifier: Modifier = Modifier, latest: LocalDate? = null, onPick: (LocalDate) -> Unit) {
    var month by remember { mutableStateOf(YearMonth.from(start)) }
    val locale = appLocale(LocalArabic.current)
    val today = LocalDate.now()
    Column(modifier.padding(bottom = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            RawText(
                "${month.month.getDisplayName(TextStyle.FULL_STANDALONE, locale)} ${month.year}", style = Type.headline,
                modifier = Modifier.weight(1f).padding(start = 8.dp)
            )
            GlyphButton(R.drawable.ic_chevron_back_outline, "Previous", size = 22.dp, mirror = true) { month = month.minusMonths(1) }
            GlyphButton(R.drawable.ic_chevron_forward_outline, "Next", size = 22.dp, mirror = true) { month = month.plusMonths(1) }
        }
        val lead = month.atDay(1).dayOfWeek.value - 1
        val cells = lead + month.lengthOfMonth()
        for (week in 0 until (cells + 6) / 7) Row(Modifier.fillMaxWidth()) {
            for (d in 0 until 7) {
                val n = week * 7 + d - lead + 1
                val date = if (n in 1..month.lengthOfMonth()) month.atDay(n) else null
                val allowed = date != null && (latest == null || !date.isAfter(latest))
                Box(
                    Modifier.weight(1f).height(44.dp).then(if (allowed) Modifier.tap { onPick(date!!) } else Modifier), contentAlignment = Alignment.Center
                ) {
                    if (date != null) {
                        val on = date == selected
                        if (on) Box(Modifier.size(40.dp).clip(CircleShape).background(colors.accent))
                        RawText(
                            n.toString(), style = if (on || date == today) Type.bodyStrong else Type.body,
                            color = if (on) colors.onAccent else if (!allowed) colors.faint else if (date == today) colors.accent else colors.ink
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun Meter(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    val shown = animateFloatAsState(fraction.coerceIn(0f, 1f), tween(600, easing = Smooth), label = "meter")
    Box(modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(color.copy(alpha = 0.26f))) {
        Box(Modifier.fillMaxSize().graphicsLayer {
            scaleX = shown.value
            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(if (rtl) 1f else 0f, 0.5f)
        }.background(color))
    }
}
