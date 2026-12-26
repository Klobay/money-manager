package app.moneymanager.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneymanager.MoneyManagerApp
import app.moneymanager.data.AppLanguage
import app.moneymanager.data.NavConfig
import app.moneymanager.domain.Money
import app.moneymanager.ui.NavItems
import app.moneymanager.ui.i18n.Text
import kotlinx.coroutines.launch

private const val LAST_STEP = 8

@Composable
fun OnboardingScreen() {
    val app = LocalContext.current.applicationContext as MoneyManagerApp
    val scope = rememberCoroutineScope()
    val savedLanguage by app.settings.language.collectAsStateWithLifecycle(AppLanguage.SYSTEM)
    val savedCurrency by app.settings.defaultCurrency.collectAsStateWithLifecycle("DZD")
    val savedCurrencies by app.settings.homeCurrencies.collectAsStateWithLifecycle(Money.SUPPORTED)
    val savedShortcuts by app.settings.navEnabled.collectAsStateWithLifecycle(NavConfig.defaultEnabled)
    val savedOrder by app.settings.navOrder.collectAsStateWithLifecycle(NavConfig.ids)

    var step by remember { mutableIntStateOf(0) }
    var language by remember(savedLanguage) { mutableStateOf(savedLanguage) }
    var defaultCurrency by remember(savedCurrency) { mutableStateOf(savedCurrency) }
    var currencies by remember(savedCurrencies, savedCurrency) {
        mutableStateOf((savedCurrencies + savedCurrency).distinct())
    }
    var shortcuts by remember(savedShortcuts) { mutableStateOf(savedShortcuts.take(NavConfig.MAX)) }

    fun finish() {
        scope.launch {
            app.settings.setLanguage(language)
            app.settings.setDefaultCurrency(defaultCurrency)
            app.settings.setHomeCurrencies((currencies + defaultCurrency).distinct())
            val ordered = savedOrder.filter { it in shortcuts } + shortcuts.filter { it !in savedOrder }
            app.settings.setNav(savedOrder, ordered.take(NavConfig.MAX))
            app.settings.setOnboardingComplete(true)
        }
    }

    val pageTitle = when (step) {
        0 -> "A clearer way to manage money"
        1 -> "Choose your language"
        2 -> "Set your main currency"
        3 -> "Choose currencies for Home"
        4 -> "Make the bottom bar yours"
        5 -> "Quick labels, one tap"
        6 -> "Categories keep things clear"
        7 -> "Your records, in Excel"
        else -> "Your data stays in your hands"
    }
    val pageBody = when (step) {
        0 -> "Know what is yours, what is set aside, and what is left to spend. Let's make Money Manager feel like yours."
        1 -> "Pick the language you would like to use throughout the app. You can change it later in Settings."
        2 -> "This is the currency new entries will use by default. Every record keeps its own currency."
        3 -> "Choose which balances you'd like to see together on your Home screen. Currencies are always kept separate."
        4 -> "Pin your favorite places for quick access. Home and More are always there; choose up to three shortcuts."
        5 -> "Save frequent descriptions like coffee, groceries, or taxi. Choose one while recording an expense instead of typing it again."
        6 -> "Categories help you understand where your money goes. Use them to organize expenses and make reports more useful."
        7 -> "Export your activity and summaries to an Excel workbook whenever you need a spreadsheet or a shareable record."
        else -> "Create a backup to keep a copy of your records, or restore one on this device. Backup files are not encrypted, so store them somewhere private."
    }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(horizontal = 22.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(38.dp).clip(RoundedCornerShape(13.dp)).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.AccountBalanceWallet, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("MONEY MANAGER", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                Text("YOUR FINANCES, IN FOCUS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (step > 0) {
                TextButton(onClick = { finish() }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                    Text("Skip", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        if (step > 0) {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("GETTING STARTED", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Text("$step / $LAST_STEP", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
                    Box(
                        Modifier.fillMaxWidth(step.toFloat() / LAST_STEP).height(5.dp).clip(CircleShape)
                            .background(Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary)))
                    )
                }
            }
        } else {
            Spacer(Modifier.height(3.dp))
        }

        AnimatedContent(
            targetState = step,
            modifier = Modifier.weight(1f),
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
            label = "onboarding-step"
        ) { current ->
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(pageTitle, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
                Text(pageBody, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                when (current) {
                    0 -> WelcomeArtwork()
                    1 -> {
                        SurfaceCard {
                            LanguageChoice("Use device language", "System", language == AppLanguage.SYSTEM, Icons.Outlined.Language) {
                                language = AppLanguage.SYSTEM
                                scope.launch { app.settings.setLanguage(language) }
                            }
                            LanguageChoice("English", "English", language == AppLanguage.ENGLISH, Icons.Outlined.Language) {
                                language = AppLanguage.ENGLISH
                                scope.launch { app.settings.setLanguage(language) }
                            }
                            LanguageChoice("العربية", "Arabic", language == AppLanguage.ARABIC, Icons.Outlined.Language) {
                                language = AppLanguage.ARABIC
                                scope.launch { app.settings.setLanguage(language) }
                            }
                        }
                    }
                    2 -> {
                        SurfaceCard {
                            Text("DEFAULT CURRENCY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Money.SUPPORTED.forEach { currency ->
                                ChoiceRow(
                                    title = currencyName(currency), subtitle = currency,
                                    selected = defaultCurrency == currency,
                                    onClick = {
                                        defaultCurrency = currency
                                        currencies = (currencies + currency).distinct()
                                    }
                                )
                            }
                        }
                        Text("You can still record a transaction in another currency at any time.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    3 -> {
                        SurfaceCard {
                            Money.SUPPORTED.forEach { currency ->
                                val selected = currency == defaultCurrency || currency in currencies
                                ChoiceRow(
                                    title = currencyName(currency), subtitle = if (currency == defaultCurrency) "Default · always shown" else currency,
                                    selected = selected, enabled = currency != defaultCurrency,
                                    onClick = { currencies = if (currency in currencies) currencies - currency else currencies + currency }
                                )
                            }
                        }
                        Text("These are display preferences only. No currency conversion is applied.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    4 -> {
                        SurfaceCard {
                            NavItems.optional.forEach { item ->
                                val selected = item.route in shortcuts
                                ChoiceRow(
                                    title = item.label,
                                    subtitle = when (item.route) {
                                        "transactions" -> "Recent income and spending"
                                        "budgets" -> "Keep spending on track"
                                        "goals" -> "See your savings progress"
                                        "debts" -> "Track what is owed"
                                        "people" -> "People and entrusted money"
                                        else -> "Spending insights and trends"
                                    },
                                    selected = selected,
                                    enabled = selected || shortcuts.size < NavConfig.MAX,
                                    icon = item.icon,
                                    onClick = {
                                        shortcuts = if (selected) {
                                            if (shortcuts.size > 1) shortcuts - item.route else shortcuts
                                        } else shortcuts + item.route
                                    }
                                )
                            }
                        }
                        Text("${shortcuts.size} of ${NavConfig.MAX} selected · You can change this later in Settings.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    5 -> FeaturePreview(
                        icon = Icons.Outlined.Label,
                        eyebrow = "LESS TYPING, FASTER ENTRIES",
                        title = "Your frequent descriptions, ready to go",
                        body = "Add labels such as Coffee, Groceries, or Bus fare once. They appear as quick picks when you add an expense.",
                        chips = listOf("Coffee", "Groceries", "Bus fare"),
                        footnote = "Find Quick labels in More whenever you want to add or edit them."
                    )
                    6 -> FeaturePreview(
                        icon = Icons.Outlined.Category,
                        eyebrow = "SPENDING WITH CONTEXT",
                        title = "See the patterns behind your spending",
                        body = "Assign expenses to categories like Food, Transport, or Home. Category totals feed your reports and help you spot trends.",
                        chips = listOf("Food", "Transport", "Home"),
                        footnote = "Manage or archive categories from More → Categories."
                    )
                    7 -> FeaturePreview(
                        icon = Icons.Outlined.FileDownload,
                        eyebrow = "TAKE YOUR NUMBERS WITH YOU",
                        title = "A useful workbook, when you need one",
                        body = "Create an Excel workbook with your transactions and financial summaries for your own records or further analysis.",
                        chips = listOf("Transactions", "Summaries", ".xlsx"),
                        footnote = "Open More → Export to Excel to create a file on your device."
                    )
                    else -> FeaturePreview(
                        icon = Icons.Outlined.Backup,
                        eyebrow = "BACKUP & RESTORE",
                        title = "A copy of your records, under your control",
                        body = "Export a backup file to keep safely, then restore it if you move devices or need to recover your data.",
                        chips = listOf("Your records", "Local file", "Restore any time"),
                        footnote = "Backup files are plain and unencrypted. Anyone with the file can read it, so store it privately.",
                        warning = true
                    )
                }
            }
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (step > 0) {
                OutlinedButton(
                    onClick = { step-- },
                    shape = RoundedCornerShape(17.dp),
                    contentPadding = PaddingValues(horizontal = 15.dp, vertical = 15.dp)
                ) {
                    Icon(Icons.Outlined.ArrowBack, contentDescription = "Back", modifier = Modifier.size(19.dp))
                }
                Spacer(Modifier.width(10.dp))
            }
            Button(
                onClick = { if (step < LAST_STEP) step++ else finish() },
                modifier = Modifier.weight(1f).height(56.dp),
                shape = RoundedCornerShape(17.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text(if (step == 0) "Get started" else if (step == LAST_STEP) "Start using Money Manager" else "Continue", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.width(9.dp))
                Icon(Icons.Outlined.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun WelcomeArtwork() {
    val accent = MaterialTheme.colorScheme.primary
    Box(
        Modifier.fillMaxWidth().height(250.dp).clip(RoundedCornerShape(30.dp))
            .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.surface))),
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.size(190.dp).clip(CircleShape).background(accent.copy(alpha = 0.08f)))
        Box(
            Modifier.size(126.dp).clip(RoundedCornerShape(36.dp))
                .background(Brush.linearGradient(listOf(accent, MaterialTheme.colorScheme.secondary))),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.AccountBalanceWallet, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(62.dp))
        }
        Box(Modifier.align(Alignment.TopEnd).padding(33.dp).size(9.dp).clip(CircleShape).background(accent.copy(alpha = 0.8f)))
        Box(Modifier.align(Alignment.BottomStart).padding(start = 38.dp, bottom = 42.dp).size(6.dp).clip(CircleShape).background(accent.copy(alpha = 0.6f)))
        Box(
            Modifier.align(Alignment.BottomEnd).padding(end = 24.dp, bottom = 22.dp)
                .clip(RoundedCornerShape(15.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest).padding(horizontal = 13.dp, vertical = 9.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Savings, contentDescription = null, tint = accent, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(7.dp))
                Text("Every balance, clear", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun LanguageChoice(title: String, subtitle: String, selected: Boolean, icon: ImageVector, onClick: () -> Unit) {
    ChoiceRow(title, subtitle, selected, icon = icon, onClick = onClick)
}

@Composable
private fun ChoiceRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f) else Color.Transparent)
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(13.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box(
            Modifier.size(23.dp).clip(CircleShape)
                .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center
        ) {
            if (selected) Icon(Icons.Outlined.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(15.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FeaturePreview(
    icon: ImageVector,
    eyebrow: String,
    title: String,
    body: String,
    chips: List<String>,
    footnote: String,
    warning: Boolean = false
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 0.dp
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)), contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(25.dp))
                }
                Text(eyebrow, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                chips.forEach { label ->
                    Box(Modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceContainerHighest).padding(horizontal = 11.dp, vertical = 8.dp)) {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Icon(
                    if (warning) Icons.Outlined.Shield else Icons.Outlined.CloudDone,
                    contentDescription = null,
                    tint = if (warning) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 1.dp).size(18.dp)
                )
                Text(footnote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun currencyName(code: String): String = when (code) {
    "DZD" -> "Algerian dinar"
    "EUR" -> "Euro"
    "USD" -> "US dollar"
    else -> code
}
