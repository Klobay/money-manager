package app.moneymanager.ui.screens

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import app.moneymanager.data.Prefs
import app.moneymanager.lock.AppLock
import app.moneymanager.lock.Fingerprint
import app.moneymanager.lock.PinCheck
import app.moneymanager.ui.AppViewModel
import app.moneymanager.ui.i18n.Text
import app.moneymanager.ui.i18n.tr
import app.moneymanager.ui.kit.*
import app.moneymanager.ui.theme.Type
import app.moneymanager.ui.theme.colors
import kotlinx.coroutines.delay

@Composable
private fun PinGate(lock: AppLock, fingerprint: Boolean, onOpen: () -> Unit, modifier: Modifier = Modifier, logo: Boolean = true) {
    val activity = LocalActivity.current
    val owner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    var pin by remember { mutableStateOf("") }
    var wrong by remember { mutableIntStateOf(0) }
    var until by remember { mutableLongStateOf(0L) }
    var left by remember { mutableLongStateOf(0L) }
    val title = tr("Unlock Money Manager")
    val cancel = tr("Use PIN")
    val canTouch = fingerprint && activity != null && remember { Fingerprint.available(activity) }

    fun touch(a: Activity) {
        Fingerprint.ask(a, title, cancel) { if (it) onOpen() }
    }

    LaunchedEffect(Unit) {
        until = lock.blockedUntil()
        if (canTouch && activity != null) {
            owner.lifecycle.withResumed { }
            touch(activity)
        }
    }
    LaunchedEffect(until) {
        while (until > System.currentTimeMillis()) {
            left = (until - System.currentTimeMillis() + 999) / 1000
            delay(250)
        }
        left = 0L
    }
    LaunchedEffect(pin) {
        if (pin.length < PIN_LENGTH) return@LaunchedEffect
        when (val result = lock.check(pin)) {
            PinCheck.Right -> onOpen()
            PinCheck.Wrong -> {
                wrong++
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            is PinCheck.Blocked -> {
                wrong++
                until = result.until
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        }
        delay(180)
        pin = ""
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        if (logo) LogoMark(76.dp)
        Text(if (logo) "Enter your PIN" else "Current PIN", style = Type.title, modifier = Modifier.padding(top = if (logo) 28.dp else 8.dp))
        Box(Modifier.height(30.dp), contentAlignment = Alignment.BottomCenter) {
            Text(if (left > 0) "Try again in $left s" else if (wrong > 0) "Wrong PIN" else "", style = Type.small, color = colors.negative)
        }
        PinDots(pin.length, wrong, Modifier.padding(top = 18.dp, bottom = 30.dp))
        PinPad(pin, left == 0L, onFingerprint = if (canTouch && activity != null) ({ touch(activity) }) else null) { pin = it }
    }
}

@Composable
fun LockScreen(lock: AppLock, prefs: Prefs) {
    val activity = LocalActivity.current
    BackHandler { activity?.moveTaskToBack(true) }
    Box(Modifier.fillMaxSize().background(colors.background).pointerInput(Unit) {}, contentAlignment = Alignment.Center) {
        Wash(colors.brand.cardGlow.copy(alpha = if (colors.dark) 0.42f else 0.14f), colors.brand.cardShade.copy(alpha = if (colors.dark) 0.4f else 0.1f), Modifier.align(Alignment.TopCenter))
        PinGate(lock, prefs.fingerprint, lock::open, Modifier.systemBarsPadding().padding(horizontal = 28.dp))
    }
}

@Composable
private fun NewPinSheet(lock: AppLock, vm: AppViewModel, onDone: () -> Unit) {
    val overlays = LocalOverlays.current
    var first by remember { mutableStateOf<String?>(null) }
    var pin by remember { mutableStateOf("") }
    var wrong by remember { mutableIntStateOf(0) }
    LaunchedEffect(pin) {
        if (pin.length < PIN_LENGTH) return@LaunchedEffect
        delay(160)
        when (first) {
            null -> {
                first = pin
                wrong = 0
            }
            pin -> {
                val chosen = pin
                vm.app.background { lock.set(chosen) }
                overlays.dismiss()
                onDone()
                return@LaunchedEffect
            }
            else -> {
                first = null
                wrong++
            }
        }
        pin = ""
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        SheetHeader("PIN lock") { overlays.dismiss() }
        Text(if (first == null) "Choose a 4 digit PIN" else "Type it again", style = Type.title, modifier = Modifier.padding(top = 8.dp))
        Text(
            if (wrong > 0 && first == null) "The PINs didn't match. Start again." else "If you forget it, only a fingerprint can open the app. Without one you must reinstall and restore a backup.",
            style = Type.small, color = if (wrong > 0 && first == null) colors.negative else colors.dim, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 32.dp, vertical = 8.dp)
        )
        PinDots(pin.length, wrong, Modifier.padding(top = 14.dp, bottom = 22.dp))
        PinPad(pin, true, Modifier.padding(start = 20.dp, end = 20.dp, bottom = 16.dp)) { pin = it }
    }
}

@Composable
fun LockSettingsScreen(vm: AppViewModel, prefs: Prefs, onBack: () -> Unit) {
    val overlays = LocalOverlays.current
    val activity = LocalActivity.current
    val lock = vm.app.lock
    val reader = activity != null && remember { Fingerprint.available(activity) }
    val confirm = tr("Confirm it's you")
    val cancel = tr("Cancel")

    fun prove(then: () -> Unit) = overlays.show {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            SheetHeader("PIN lock") { overlays.dismiss() }
            PinGate(lock, prefs.fingerprint, onOpen = then, modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 16.dp), logo = false)
        }
    }

    Page("App lock", onBack = onBack) {
        item(key = "lock") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Group {
                    SwitchRow("PIN lock", prefs.lock) { on ->
                        if (on) overlays.show { NewPinSheet(lock, vm) { overlays.toast("App lock is on") } }
                        else prove {
                            vm.edit { clearPin() }
                            overlays.dismiss()
                            overlays.toast("App lock is off")
                        }
                    }
                    if (prefs.lock && reader) SwitchRow("Fingerprint", prefs.fingerprint, divider = true) { on ->
                        if (!on) vm.edit { setFingerprint(false) }
                        else activity?.let { a -> Fingerprint.ask(a, confirm, cancel) { ok -> if (ok) vm.edit { setFingerprint(true) } } }
                    }
                    if (prefs.lock) ListRow("Change PIN", divider = true, dividerInset = 16.dp, minHeight = 56.dp, chevron = true) {
                        prove { overlays.show { NewPinSheet(lock, vm) { overlays.toast("PIN changed") } } }
                    }
                }
                if (prefs.lock) {
                    val times = listOf(0, 60, 300)
                    Text("Lock after leaving", style = Type.bodyStrong, modifier = Modifier.padding(start = 4.dp, top = 12.dp))
                    Segmented(listOf("Right away", "1 min", "5 min"), times.indexOf(prefs.lockAfter).coerceAtLeast(0)) { i -> vm.edit { setLockAfter(times[i]) } }
                    Spacer(Modifier.height(4.dp))
                    Group { SwitchRow("Amounts outside the app", prefs.outsideAmounts, subtitle = "In widgets and notifications") { on -> vm.edit { setOutsideAmounts(on) } } }
                }
            }
        }
    }
}
