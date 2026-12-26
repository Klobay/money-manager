package app.moneymanager.ui

import app.moneymanager.ui.screens.QuickLabelsScreen
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet as AccountBalanceWalletFilled
import androidx.compose.material.icons.filled.Home as HomeFilled
import androidx.compose.material.icons.filled.MoreHoriz as MoreHorizFilled
import androidx.compose.material.icons.filled.Receipt as ReceiptFilled
import androidx.compose.material.icons.filled.Savings as SavingsFilled
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import app.moneymanager.ui.i18n.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.unit.dp
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneymanager.MoneyManagerApp
import app.moneymanager.data.NavConfig
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.moneymanager.domain.TxType
import app.moneymanager.ui.screens.AllocationDetailScreen
import app.moneymanager.ui.screens.AllocationListScreen
import app.moneymanager.ui.screens.BudgetsScreen
import app.moneymanager.ui.screens.CategoriesScreen
import app.moneymanager.ui.screens.DebtsScreen
import app.moneymanager.ui.screens.GoalsScreen
import app.moneymanager.ui.screens.PeopleScreen
import app.moneymanager.ui.screens.ReportsScreen
import app.moneymanager.ui.screens.BackupScreen
import app.moneymanager.ui.screens.ExportScreen
import app.moneymanager.ui.screens.MoreScreen
import app.moneymanager.ui.screens.QuickEntryScreen
import app.moneymanager.ui.screens.SettingsScreen
import app.moneymanager.ui.screens.CreateAllocationScreen
import app.moneymanager.ui.screens.HomeScreen
import app.moneymanager.ui.screens.TransactionsScreen
import app.moneymanager.ui.screens.OnboardingScreen

private fun titleFor(route: String?, type: String?): String = when (route) {
    "home" -> "Overview"
    "transactions" -> "Transactions"
    "budgets" -> "Budgets"
    "goals" -> "Savings goals"
    "more" -> "More"
    "people" -> "People"
    "debts" -> "Debts"
    "reports" -> "Reports"
    "categories" -> "Categories"
    "labels" -> "Quick labels"
    "completed" -> "Completed allocations"
    "archived" -> "Archived allocations"
    "export" -> "Export to Excel"
    "backup" -> "Backup and restore"
    "settings" -> "Settings"
    "entry/{type}" -> if (type == "INCOME") "Add income" else "Add expense"
    "allocation/new" -> "Money received"
    "allocation/{id}" -> "Details"
    else -> "Money Manager"
}

@Composable
fun AppRoot() {
    val app = LocalContext.current.applicationContext as MoneyManagerApp
    val ready by app.startupReady.collectAsStateWithLifecycle()
    val onboardingComplete by app.settings.onboardingComplete.collectAsStateWithLifecycle(false)
    when {
        !ready -> StartupScreen()
        !onboardingComplete -> OnboardingScreen()
        else -> MainAppRoot()
    }
}

@Composable
private fun StartupScreen() {
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier.size(72.dp).clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.AccountBalanceWallet, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(38.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text("Money Manager", style = MaterialTheme.typography.headlineSmall)
        Text("Getting your finances ready…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainAppRoot() {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val app = LocalContext.current.applicationContext as MoneyManagerApp
    val navOrder by app.settings.navOrder.collectAsStateWithLifecycle(NavConfig.ids)
    val navEnabled by app.settings.navEnabled.collectAsStateWithLifecycle(NavConfig.defaultEnabled)
    val tabs = remember(navOrder, navEnabled) {
        listOf(NavItems.home) + navOrder.filter { it in navEnabled }.take(NavConfig.MAX).mapNotNull { NavItems.byRoute(it) } + NavItems.more
    }
    val tabRoutes = remember(tabs) { tabs.map { it.route }.toSet() }
    val showBars = route in tabRoutes
    val home: HomeViewModel = viewModel(factory = HomeFactory)
    val manage: ManageViewModel = viewModel(factory = ManageFactory)

    val config = LocalConfiguration.current
    val wide = config.screenWidthDp >= 720
    fun goTab(tab: NavItem) {
        nav.navigate(tab.route) {
            popUpTo("home") { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            val title = titleFor(route, entry?.arguments?.getString("type"))
            TopAppBar(
                title = {
                    Text(title, style = MaterialTheme.typography.titleLarge)
                },
                navigationIcon = {
                    if (route != null && !showBars) IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            if (showBars && !wide) Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow, tonalElevation = 0.dp) {
                    tabs.forEach { tab ->
                        val selected = route == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { goTab(tab) },
                            icon = { Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.17f),
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            androidx.compose.animation.AnimatedVisibility(
                visible = showBars,
                enter = androidx.compose.animation.scaleIn(tween(220)) + fadeIn(tween(200)),
                exit = androidx.compose.animation.scaleOut(tween(140)) + fadeOut(tween(120))
            ) {
                var menu by remember { mutableStateOf(false) }
                FloatingActionButton(
                    onClick = { menu = true },
                    shape = RoundedCornerShape(20.dp),
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 5.dp, pressedElevation = 2.dp)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add")
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text("Money received for purchases") },
                            leadingIcon = { Icon(Icons.Outlined.AccountBalanceWallet, contentDescription = null) },
                            onClick = { menu = false; nav.navigate("allocation/new") }
                        )
                        DropdownMenuItem(
                            text = { Text("Income") },
                            leadingIcon = { Icon(Icons.Outlined.ArrowDownward, contentDescription = null) },
                            onClick = { menu = false; nav.navigate("entry/INCOME") }
                        )
                        DropdownMenuItem(
                            text = { Text("Expense") },
                            leadingIcon = { Icon(Icons.Outlined.ArrowUpward, contentDescription = null) },
                            onClick = { menu = false; nav.navigate("entry/EXPENSE") }
                        )
                    }
                }
            }
        }
    ) { padding ->
        Row(Modifier.padding(padding).fillMaxSize()) {
            if (showBars && wide) NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                Spacer(Modifier.height(8.dp))
                tabs.forEach { tab ->
                    val selected = route == tab.route
                    NavigationRailItem(
                        selected = selected,
                        onClick = { goTab(tab) },
                        icon = { Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label, maxLines = 1) },
                        colors = NavigationRailItemDefaults.colors(
                            indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.17f),
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                NavHost(
                    nav, startDestination = "home", modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
                    enterTransition = {
                        if (targetState.destination.route in tabRoutes) fadeIn(tween(120))
                        else slideInHorizontally(tween(220)) { it / 8 } + fadeIn(tween(200))
                    },
                    exitTransition = { fadeOut(tween(90)) },
                    popEnterTransition = { fadeIn(tween(140)) },
                    popExitTransition = { slideOutHorizontally(tween(200)) { it / 8 } + fadeOut(tween(150)) }
                ) {
                composable("home") {
                    HomeScreen(
                        home,
                        onOpen = { nav.navigate("allocation/$it") }
                    )
                }
                composable("transactions") { TransactionsScreen(home) }
                composable("budgets") { BudgetsScreen(manage) }
                composable("people") { PeopleScreen(manage) }
                composable("debts") { DebtsScreen(manage) }
                composable("reports") { ReportsScreen(manage) }
                composable("categories") { CategoriesScreen(manage) }
                composable("labels") { QuickLabelsScreen() }
                composable("goals") { GoalsScreen(manage) }
                composable("completed") { AllocationListScreen(home, app.moneymanager.domain.AllocationStatus.COMPLETED, onOpen = { nav.navigate("allocation/$it") }) }
                composable("archived") { AllocationListScreen(home, app.moneymanager.domain.AllocationStatus.ARCHIVED, onOpen = { nav.navigate("allocation/$it") }) }
                composable("more") { MoreScreen(navEnabled.toSet()) { nav.navigate(it) } }
                composable("export") { ExportScreen() }
                composable("backup") { BackupScreen() }
                composable("settings") { SettingsScreen() }
                composable("entry/{type}", arguments = listOf(navArgument("type") { type = NavType.StringType })) {
                    QuickEntryScreen(TxType.valueOf(checkNotNull(it.arguments?.getString("type"))), onDone = { nav.popBackStack() })
                }
                composable("allocation/new") { CreateAllocationScreen(home, onDone = { nav.popBackStack() }) }
                composable("allocation/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) {
                    val vm: AllocationDetailViewModel = viewModel(factory = DetailFactory)
                    AllocationDetailScreen(vm, onBack = { nav.popBackStack() })
                }
                }
            }
        }
    }
}
