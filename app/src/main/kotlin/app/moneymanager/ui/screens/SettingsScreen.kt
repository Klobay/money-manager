package app.moneymanager.ui.screens

import androidx.compose.material.icons.outlined.Check
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import app.moneymanager.ui.theme.palette
import app.moneymanager.LauncherIcon
import app.moneymanager.data.AppAccent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.ui.Alignment
import app.moneymanager.data.NavConfig
import app.moneymanager.ui.NavItems
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import app.moneymanager.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneymanager.MoneyManagerApp
import app.moneymanager.data.AppLanguage
import app.moneymanager.data.ThemeMode
import app.moneymanager.domain.Money
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen() {
    val app = LocalContext.current.applicationContext as MoneyManagerApp
    val scope = rememberCoroutineScope()
    val theme by app.settings.theme.collectAsStateWithLifecycle(ThemeMode.DARK)
    val currency by app.settings.defaultCurrency.collectAsStateWithLifecycle("DZD")
    val navOrder by app.settings.navOrder.collectAsStateWithLifecycle(NavConfig.ids)
    val navEnabled by app.settings.navEnabled.collectAsStateWithLifecycle(NavConfig.defaultEnabled)
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SurfaceCard {
            Text("Bottom bar", style = MaterialTheme.typography.titleMedium)
            Text(
                "Choose up to 3 shortcuts for the bottom bar and set their order. Home and More are always shown.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            navOrder.forEachIndexed { i, route ->
                val item = NavItems.byRoute(route) ?: return@forEachIndexed
                val on = route in navEnabled
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(item.icon, contentDescription = null, tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(12.dp))
                    Text(item.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    IconButton(
                        enabled = i > 0,
                        onClick = {
                            val next = navOrder.toMutableList().also { java.util.Collections.swap(it, i, i - 1) }
                            scope.launch { app.settings.setNav(next, navEnabled) }
                        }
                    ) { Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = "Move up") }
                    IconButton(
                        enabled = i < navOrder.lastIndex,
                        onClick = {
                            val next = navOrder.toMutableList().also { java.util.Collections.swap(it, i, i + 1) }
                            scope.launch { app.settings.setNav(next, navEnabled) }
                        }
                    ) { Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "Move down") }
                    Switch(
                        checked = on,
                        onCheckedChange = { want ->
                            val next = if (want) navEnabled + route else navEnabled - route
                            if (next.size in 1..NavConfig.MAX) scope.launch { app.settings.setNav(navOrder, next) }
                        }
                    )
                }
            }
            Text(
                "Showing ${navEnabled.size} of ${NavConfig.MAX}",
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        SurfaceCard {
            val accent by app.settings.accent.collectAsStateWithLifecycle(AppAccent.TEAL)
            val context = LocalContext.current
            Text("Color theme", style = MaterialTheme.typography.titleMedium)
            Text("Changes the colors of the app and its launcher icon.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                AppAccent.entries.forEach { a ->
                    val c = a.palette().light
                    Box(
                        Modifier.size(44.dp).clip(CircleShape).background(c)
                            .clickable {
                                scope.launch {
                                    app.settings.setAccent(a)
                                    LauncherIcon.apply(context, a)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (accent == a) Icon(Icons.Outlined.Check, contentDescription = a.label, tint = Color.White)
                    }
                }
            }
        }
        SurfaceCard {
            Text("Theme", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { m ->
                    FilterChip(selected = theme == m, onClick = { scope.launch { app.settings.setTheme(m) } }, label = { Text(m.name.lowercase().replaceFirstChar { it.uppercase() }) })
                }
            }
        }
        SurfaceCard {
            Text("Language", style = MaterialTheme.typography.titleMedium)
            val language by app.settings.language.collectAsStateWithLifecycle(AppLanguage.SYSTEM)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(AppLanguage.SYSTEM to "System", AppLanguage.ENGLISH to "English", AppLanguage.ARABIC to "العربية").forEach { (l, label) ->
                    FilterChip(selected = language == l, onClick = { scope.launch { app.settings.setLanguage(l) } }, label = { Text(label) })
                }
            }
        }
        SurfaceCard {
            val homeCurrencies by app.settings.homeCurrencies.collectAsStateWithLifecycle(Money.SUPPORTED)
            Text("Currencies on Home card", style = MaterialTheme.typography.titleMedium)
            Text("Choose which currencies appear on the Home balance card. The default currency is always shown.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Money.SUPPORTED.forEach { c ->
                    FilterChip(
                        selected = c in homeCurrencies, enabled = c != currency,
                        onClick = {
                            val next = if (c in homeCurrencies) homeCurrencies - c else homeCurrencies + c
                            if (next.isNotEmpty()) scope.launch { app.settings.setHomeCurrencies(next) }
                        },
                        label = { Text(c) }
                    )
                }
            }
        }
        SurfaceCard {
            Text("Default currency", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Money.SUPPORTED.forEach { c -> FilterChip(selected = currency == c, onClick = { scope.launch { app.settings.setDefaultCurrency(c) } }, label = { Text(c) }) }
            }
            Text("Changing the default currency only affects new entries. Existing records keep their own currency.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
