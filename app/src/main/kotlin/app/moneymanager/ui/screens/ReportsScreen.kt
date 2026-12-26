package app.moneymanager.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.TextButton
import app.moneymanager.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneymanager.domain.Insights
import app.moneymanager.domain.Ledger
import app.moneymanager.domain.DateRange
import app.moneymanager.domain.Money
import app.moneymanager.ui.ManageViewModel
import app.moneymanager.ui.theme.AmountLarge
import app.moneymanager.ui.theme.positiveColor
import java.math.BigDecimal
import java.time.LocalDate
import java.time.DayOfWeek
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

@Composable
fun ReportsScreen(vm: ManageViewModel) {
    val s by vm.reports.collectAsStateWithLifecycle()
    val p = s.personal
    var showSpendingHistory by remember { mutableStateOf(false) }
    var historyPeriod by remember { mutableStateOf("Weeks") }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = ScreenPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            val locale = app.moneymanager.ui.i18n.appLocale(app.moneymanager.ui.i18n.LocalArabic.current)
            Text("${s.month.month.getDisplayName(java.time.format.TextStyle.FULL, locale)} ${s.month.year}", style = MaterialTheme.typography.headlineSmall)
        }
        if (!s.hasData || p == null) {
            item {
                EmptyState(Icons.Outlined.BarChart, "Not enough data yet", "Record some income and expenses to see reports.")
            }
            return@LazyColumn
        }
        item {
            HeroCard {
                Text("Net cash flow · this month (personal)", style = MaterialTheme.typography.labelLarge, color = OnHeroMuted)
                Text(p.netCashFlow.display(), style = AmountLarge, color = OnHero)
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("Income", style = MaterialTheme.typography.labelMedium, color = OnHeroMuted)
                        Text(p.income.display(), style = app.moneymanager.ui.theme.AmountMedium, color = OnHero)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Expenses", style = MaterialTheme.typography.labelMedium, color = OnHeroMuted)
                        Text(p.personalExpenses.display(), style = app.moneymanager.ui.theme.AmountMedium, color = OnHero)
                    }
                }
                Column(Modifier.padding(top = 6.dp)) {
                    Text("Available balance (all time)", style = MaterialTheme.typography.labelMedium, color = OnHeroMuted)
                    Text(p.availableBalance.display(), style = app.moneymanager.ui.theme.AmountMedium, color = OnHero)
                }
            }
        }
        item {
            SurfaceCard {
                Text("Money held and debts", style = MaterialTheme.typography.titleMedium)
                LabeledAmount("Remaining across active allocations", p.entrustedRemaining.display())
                LabeledAmount("Spent from other people's money this month", p.entrustedSpent.display())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LabeledAmount("Owed to me", p.owedToMe.display(), Modifier.weight(1f), positiveColor())
                    LabeledAmount("I owe", p.iOwe.display(), Modifier.weight(1f), MaterialTheme.colorScheme.error)
                }
            }
        }
        if (s.shares.isNotEmpty()) item {
            SurfaceCard {
                Text("Spending by category", style = MaterialTheme.typography.titleMedium)
                val cur0 = s.shares.first().currency
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    Donut(s.shares.filter { it.currency == cur0 }.map { it.percent.toFloat() })
                }
                s.shares.forEachIndexed { i, sh ->
                    val name = sh.categoryId?.let(s.lookup.categories::get) ?: "Other"
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(10.dp).clip(androidx.compose.foundation.shape.CircleShape).background(DonutColors[i % DonutColors.size]))
                            Spacer(Modifier.width(8.dp))
                            Text(name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text("${Money.format(sh.total, sh.currency)} · ${sh.percent.toPlainString()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        AppProgress(progress = sh.percent.toFloat() / 100f, color = DonutColors[i % DonutColors.size], height = 6.dp)
                    }
                }
                Insights.topCategory(s.shares, s.shares.first().currency)?.let {
                    Text("Highest: ${it.categoryId?.let(s.lookup.categories::get) ?: "Other"}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            SurfaceCard(modifier = Modifier.clickable { showSpendingHistory = true }) {
                Text("Spending history", style = MaterialTheme.typography.titleMedium)
                Text("Tap chart to explore weeks, months and years", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                s.trend.groupBy { it.currency }.forEach { (cur, points) ->
                    val max = points.maxOf { it.income.max(it.expenses) }
                    if (max.signum() == 0) return@forEach
                    Text(cur, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth().height(96.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                        points.forEach { pt ->
                            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Bar(pt.income, max, MaterialTheme.colorScheme.primary)
                                Bar(pt.expenses, max, MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        points.forEach { Text(it.month.monthValue.toString(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    Text("Teal = income, red = expenses", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    if (showSpendingHistory) {
        val today = LocalDate.now()
        val buckets: List<Pair<String, DateRange>> = when (historyPeriod) {
            "Weeks" -> (7 downTo 0).map { back ->
                val end = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY)).minusWeeks(back.toLong())
                val start = end.minusDays(6)
                "${start.dayOfMonth}/${start.monthValue} – ${end.dayOfMonth}/${end.monthValue}" to DateRange(start, end)
            }
            "Months" -> (11 downTo 0).map { back ->
                val month = YearMonth.from(today).minusMonths(back.toLong())
                month.month.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault()) + " " + month.year to DateRange(month.atDay(1), month.atEndOfMonth())
            }
            else -> (4 downTo 0).map { back ->
                val year = today.year - back
                year.toString() to DateRange(LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31))
            }
        }
        AlertDialog(
            onDismissRequest = { showSpendingHistory = false },
            title = { Text("Spending history") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Weeks", "Months", "Years").forEach { period ->
                            FilterChip(selected = historyPeriod == period, onClick = { historyPeriod = period }, label = { Text(period) })
                        }
                    }
                    val currencySet = (s.transactions.map { it.currency } + s.allocations.map { it.currency }).toSortedSet()
                    Column(Modifier.height(340.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        currencySet.forEach { currency ->
                            Text(currency, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            buckets.forEach { (label, range) ->
                                val spent = Ledger.summary(s.allocations, s.transactions, emptyList(), range, today).personalExpenses[currency] ?: BigDecimal.ZERO
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(label, modifier = Modifier.width(92.dp), style = MaterialTheme.typography.labelMedium)
                                    Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                                        val max = buckets.maxOfOrNull { (_, r) -> Ledger.summary(s.allocations, s.transactions, emptyList(), r, today).personalExpenses[currency] ?: BigDecimal.ZERO } ?: BigDecimal.ZERO
                                        val fraction = if (max.signum() == 0) 0f else spent.divide(max, 4, java.math.RoundingMode.HALF_UP).toFloat()
                                        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(8.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.primary))
                                    }
                                    Text(Money.format(spent, currency), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSpendingHistory = false }) { Text("Close") } }
        )
    }
}

@Composable
private fun Bar(value: BigDecimal, max: BigDecimal, color: Color) {
    val fraction = if (max.signum() == 0) 0f else value.divide(max, 4, java.math.RoundingMode.HALF_UP).toFloat()
    Box(Modifier.width(10.dp).height((88f * fraction).coerceAtLeast(2f).dp).clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)).background(color))
}

private val DonutColors = listOf(
    Color(0xFF0F766E), Color(0xFF2563EB), Color(0xFFEA580C), Color(0xFF9333EA),
    Color(0xFFDB2777), Color(0xFFCA8A04), Color(0xFF0891B2), Color(0xFF64748B)
)

@Composable
private fun Donut(values: List<Float>) {
    Canvas(Modifier.size(150.dp)) {
        val stroke = 26.dp.toPx()
        val arcSize = Size(size.width - stroke, size.height - stroke)
        var start = -90f
        values.forEachIndexed { i, v ->
            val sweep = v / 100f * 360f
            drawArc(
                color = DonutColors[i % DonutColors.size], startAngle = start, sweepAngle = (sweep - 1.5f).coerceAtLeast(0.5f),
                useCenter = false, topLeft = Offset(stroke / 2, stroke / 2), size = arcSize, style = Stroke(width = stroke)
            )
            start += sweep
        }
    }
}
