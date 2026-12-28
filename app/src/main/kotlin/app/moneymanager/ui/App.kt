package app.moneymanager.ui

import android.Manifest
import android.graphics.Color as AndroidColor
import android.os.Build
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import app.moneymanager.MainActivity
import app.moneymanager.MoneyManagerApp
import app.moneymanager.data.AppLanguage
import app.moneymanager.data.Prefs
import app.moneymanager.data.ThemeMode
import app.moneymanager.ui.i18n.LocalArabic
import app.moneymanager.ui.kit.AnimatedLogo
import app.moneymanager.ui.kit.LocalMoney
import app.moneymanager.ui.kit.LocalOverlays
import app.moneymanager.ui.kit.MoneyDisplay
import app.moneymanager.ui.kit.OverlayHost
import app.moneymanager.ui.screens.*
import app.moneymanager.ui.theme.MoneyManagerTheme
import app.moneymanager.ui.theme.Smooth
import app.moneymanager.ui.theme.colors

@Composable
fun App(app: MoneyManagerApp, activity: MainActivity, coldStart: Boolean) {
    val vm: AppViewModel = viewModel(factory = AppViewModel.Factory)
    val loaded by vm.prefs.collectAsStateWithLifecycle()
    val ready by app.ready.collectAsStateWithLifecycle()
    val prefs = loaded
    if (prefs == null || !ready) {
        Box(Modifier.fillMaxSize().background(Color.Black))
        return
    }
    val dark = when (prefs.theme) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val arabic = when (prefs.language) {
        AppLanguage.SYSTEM -> java.util.Locale.getDefault().language == "ar"
        AppLanguage.ARABIC -> true
        AppLanguage.ENGLISH -> false
    }
    val introduce = remember { coldStart && prefs.onboardingComplete && !prefs.lock }
    val welcome = !prefs.onboardingComplete
    val lockedNow by app.lock.locked.collectAsStateWithLifecycle()
    val closed = prefs.lock && lockedNow && !welcome
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val ask: () -> Unit = remember { { if (Build.VERSION.SDK_INT >= 33 && !app.notices.allowed) launcher.launch(Manifest.permission.POST_NOTIFICATIONS) } }
    LaunchedEffect(dark, welcome) {
        val style = if (dark || welcome) SystemBarStyle.dark(AndroidColor.TRANSPARENT) else SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        activity.enableEdgeToEdge(style, style)
    }
    CompositionLocalProvider(
        LocalLayoutDirection provides if (arabic) LayoutDirection.Rtl else LayoutDirection.Ltr,
        LocalArabic provides arabic,
        LocalAskNotices provides ask,
        LocalMoney provides MoneyDisplay(prefs.homeCurrency, prefs.hideBalance)
    ) {
        if (welcome) MoneyManagerTheme(true, prefs.accent) {
            WelcomeScreen(vm, prefs) {
                vm.edit { setOnboardingComplete(true) }
            }
        } else MoneyManagerTheme(dark, prefs.accent) {
            Box(if (closed) Modifier.clearAndSetSemantics { } else Modifier) { OverlayHost { Navigation(vm, prefs, activity, closed) } }
            if (introduce) LaunchLogo()
            if (closed) LockScreen(app.lock, prefs)
        }
    }
}

@Composable
private fun LaunchLogo() {
    var showing by rememberSaveable { mutableStateOf(true) }
    val leave = remember { androidx.compose.animation.core.Animatable(0f) }
    var drawn by remember { mutableStateOf(false) }
    LaunchedEffect(drawn) {
        if (drawn) {
            leave.animateTo(1f, tween(240, easing = Smooth))
            showing = false
        }
    }
    if (showing) Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = 1f - leave.value }.background(colors.background).pointerInput(Unit) {}, contentAlignment = Alignment.Center
    ) {
        AnimatedLogo(112.dp, Modifier.graphicsLayer { scaleX = 1f + 0.12f * leave.value; scaleY = scaleX }, quick = true) { drawn = true }
    }
}

@Composable
private fun Navigation(vm: AppViewModel, prefs: Prefs, activity: MainActivity, closed: Boolean) {
    val nav = rememberNavController()
    val open: (String) -> Unit = { route -> nav.navigate(route) { launchSingleTop = true } }
    val back: () -> Unit = { nav.popBackStack() }
    val slide = 460
    val overlays = LocalOverlays.current
    val shortcut by activity.shortcut.collectAsStateWithLifecycle()
    LaunchedEffect(shortcut, closed) {
        val wanted = shortcut
        if (wanted == null || closed) return@LaunchedEffect
        activity.shortcut.value = null
        overlays.dismiss()
        nav.popBackStack("main", false)
        wanted.route?.let(open)
        wanted.add?.let { mode -> overlays.show { EntrySheet(vm, prefs, mode) } }
    }
    NavHost(
        nav, startDestination = "main", modifier = Modifier.fillMaxSize().background(Color.Black),
        enterTransition = { slideIntoContainer(SlideDirection.Start, tween(slide, easing = Smooth)) },
        exitTransition = { slideOutOfContainer(SlideDirection.Start, tween(slide, easing = Smooth)) { (it * 0.28f).toInt() } + fadeOut(tween(slide), 0.45f) },
        popEnterTransition = { slideIntoContainer(SlideDirection.End, tween(slide, easing = Smooth)) { (it * 0.28f).toInt() } + fadeIn(tween(slide), 0.45f) },
        popExitTransition = { slideOutOfContainer(SlideDirection.End, tween(slide, easing = Smooth)) }
    ) {
        composable("main") { MainScreen(vm, prefs, open) }
        composable("more") { MoreScreen(vm, prefs, back, open) }
        composable("allocation/{id}") { entry -> AllocationScreen(vm, entry.arguments?.getString("id").orEmpty(), back) }
        composable("transactions") { ActivityScreen(vm, open, back) }
        composable("budgets") { BudgetsScreen(vm, prefs, back) }
        composable("goals") { GoalsScreen(vm, prefs, back) }
        composable("debts") { DebtsScreen(vm, prefs, back) }
        composable("people") { PeopleScreen(vm, open, back) }
        composable("person/{id}") { entry -> PersonScreen(vm, entry.arguments?.getString("id").orEmpty(), open, back) }
        composable("accounts") { AccountsScreen(vm, prefs, open, back) }
        composable("account/{id}") { entry -> AccountScreen(vm, entry.arguments?.getString("id").orEmpty(), open, back) }
        composable("reports") { ReportsScreen(vm, back) }
        composable("finished") { FinishedScreen(vm, open, back) }
        composable("categories") { CategoriesScreen(vm, back) }
        composable("labels") { LabelsScreen(vm, prefs, back) }
        composable("export") { ExportScreen(vm, back) }
        composable("backup") { BackupScreen(vm, prefs, back) }
        composable("repeating") { RepeatScreen(vm, prefs, back) }
        composable("notices") { NoticesScreen(vm, prefs, back) }
        composable("lock") { LockSettingsScreen(vm, prefs, back) }
        composable("about") { AboutScreen(back) }
        composable("settings") { SettingsScreen(vm, prefs, back) }
    }
}
