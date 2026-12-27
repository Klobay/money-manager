package app.moneymanager.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneymanager.domain.DateRange
import app.moneymanager.ui.AppViewModel
import app.moneymanager.ui.ReportState
import app.moneymanager.ui.Span
import app.moneymanager.ui.i18n.LocalArabic
import app.moneymanager.ui.i18n.Text
import app.moneymanager.ui.i18n.appLocale
import app.moneymanager.ui.i18n.tr
import app.moneymanager.ui.kit.*
import app.moneymanager.ui.theme.Smooth
import app.moneymanager.ui.theme.Type
import app.moneymanager.ui.theme.colors
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.update
import androidx.compose.material3.Text as RawText

private fun shortName(span: Span, range: DateRange, locale: Locale): String = when (span) {
    Span.WEEKS -> "${range.start.dayOfMonth}/${range.start.monthValue}"
    Span.MONTHS -> range.start.month.getDisplayName(TextStyle.SHORT_STANDALONE, locale)
    Span.YEARS -> range.start.year.toString()
}

private fun longName(span: Span, range: DateRange, locale: Locale): String = when (span) {
    Span.WEEKS -> range.start.format(DateTimeFormatter.ofPattern("d MMM", locale)) + " – " + range.end.format(DateTimeFormatter.ofPattern("d MMM", locale))
    Span.MONTHS -> range.start.month.getDisplayName(TextStyle.FULL_STANDALONE, locale)
    Span.YEARS -> range.start.year.toString()
}

@Composable
fun ReportsScreen(vm: AppViewModel, onBack: (() -> Unit)?) {
    val state by vm.report.collectAsStateWithLifecycle()
    val books by vm.books.collectAsStateWithLifecycle()
    val report = state
    Page("Reports", onBack = onBack, trailing = if (report != null && report.currencies.size > 1) ({
        Box(Modifier.height(44.dp).tap {
            val next = report.currencies[(report.currencies.indexOf(report.currency) + 1) % report.currencies.size]
            vm.reportQuery.update { it.copy(currency = next) }
        }.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) { RawText(report.currency, style = Type.headline, color = colors.accent) }
    }) else null) {
        if (report == null) return@Page
        if (!report.hasData) {
            item(key = "none") { EmptyNote("Not enough data yet", "Record some income and expenses to see reports.") }
            return@Page
        }
        item(key = "span") { Segmented(Span.entries.map { it.label }, report.query.span.ordinal, Modifier.padding(bottom = 14.dp)) { vm.setSpan(Span.entries[it]) } }
        item(key = "chart") { SpendingChart(report) { i -> vm.reportQuery.update { it.copy(index = i) } } }
        if (report.shares.isNotEmpty()) {
            item(key = "categories") {
                val slices = report.shares.map { (books?.categoriesById?.get(it.categoryId)?.tint ?: parseColor(null)) to it.percent.toFloat() }
                Column {
                    SectionTitle("Categories")
                    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp).height(26.dp).clip(RoundedCornerShape(9.dp)), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        slices.forEachIndexed { i, (tint, percent) ->
                            val weight by animateFloatAsState(percent.coerceAtLeast(0.6f), tween(520, easing = Smooth), label = "slice$i")
                            Box(Modifier.weight(weight).fillMaxHeight().background(tint))
                        }
                    }
                    Group {
                        report.shares.forEachIndexed { i, s ->
                            ListRow(
                                books?.categoriesById?.get(s.categoryId)?.name ?: "Other", value = signedMoney(s.total, true, s.currency), valueColor = colors.negative,
                                divider = i > 0, dividerInset = 40.dp, minHeight = 52.dp, titleStyle = Type.body,
                                leading = { Box(Modifier.size(12.dp).clip(CircleShape).background(slices[i].first)) }
                            )
                        }
                    }
                }
            }
        }
        item(key = "totals") {
            Column {
                SectionTitle("Totals")
                Group {
                    ListRow("Income", value = signedMoney(report.income, false, report.currency), valueColor = colors.positive, dividerInset = 16.dp, minHeight = 52.dp, titleStyle = Type.body)
                    ListRow("Spent from others' money", value = signedMoney(report.entrustedSpent, true, report.currency), valueColor = colors.negative, divider = true, dividerInset = 16.dp, minHeight = 52.dp, titleStyle = Type.body)
                    ListRow("Held for others now", value = shortMoney(report.held, report.currency), divider = true, dividerInset = 16.dp, minHeight = 52.dp, titleStyle = Type.body)
                }
            }
        }
    }
}

@Composable
private fun SpendingChart(report: ReportState, onSelect: (Int) -> Unit) {
    val locale = appLocale(LocalArabic.current)
    val span = report.query.span
    val index = report.index
    val values = remember(report.totals) { report.totals.map { it.toFloat().coerceAtLeast(0f) } }
    val top = values.max().coerceAtLeast(1f)
    val average = values.average().toFloat()
    val palette = colors
    Group {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 14.dp)) {
            RawText("${tr("Spent in")} ${longName(span, report.ranges[index], locale)}", style = Type.small, color = palette.dim)
            RollingText(signedMoney(report.totals[index], true, report.currency, full = true).trimStart('\u200E'), Type.large, palette.negative)
            val before = if (index > 0) values[index - 1] else 0f
            val change = if (before > 0f) ((values[index] / before - 1f) * 100).roundToInt() else null
            Text(
                when {
                    change == null -> "Nothing to compare with"
                    change == 0 -> "Same as the period before"
                    else -> "${abs(change)}% ${if (change < 0) "less" else "more"} than before"
                }, style = Type.small, color = palette.dim
            )
            Row(
                Modifier.fillMaxWidth().padding(top = 16.dp).height(150.dp).drawBehind {
                    val y = size.height * (1f - average / top)
                    if (average > 0f) drawLine(palette.dim, Offset(0f, y), Offset(size.width, y), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())))
                },
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                values.forEachIndexed { i, v ->
                    val fraction = animateFloatAsState((v / top).coerceAtLeast(0.02f), tween(520, easing = Smooth), label = "bar$i")
                    val tint by animateColorAsState(if (i == index) palette.accent else palette.raised.takeIf { palette.dark } ?: palette.fillStrong, tween(220), label = "tint$i")
                    val name = longName(span, report.ranges[i], locale) + " " + fullMoney(report.totals[i], report.currency)
                    Box(
                        Modifier.weight(1f).fillMaxHeight().semantics { contentDescription = name; selected = i == index }
                            .clickable(remember { MutableInteractionSource() }, null, role = Role.Tab) { onSelect(i) }
                    ) {
                        Box(Modifier.fillMaxSize().graphicsLayer { scaleY = fraction.value; transformOrigin = TransformOrigin(0.5f, 1f) }.clip(RoundedCornerShape(7.dp)).background(tint))
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                report.ranges.forEachIndexed { i, r ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        RawText(shortName(span, r, locale), style = Type.tab.copy(fontSize = Type.small.fontSize * 0.86f), color = if (i == index) palette.ink else palette.dim, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}
