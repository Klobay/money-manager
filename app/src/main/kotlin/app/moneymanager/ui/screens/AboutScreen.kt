package app.moneymanager.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.moneymanager.R
import app.moneymanager.ui.i18n.LocalArabic
import app.moneymanager.ui.i18n.Text
import app.moneymanager.ui.kit.*
import app.moneymanager.ui.theme.Type
import app.moneymanager.ui.theme.colors
import app.moneymanager.work.Release
import app.moneymanager.work.Updates
import androidx.compose.material3.Text as RawText

private enum class Check { RUNNING, LATEST, NEWER, FAILED }

@Composable
private fun ReleaseCard(release: Release, modifier: Modifier = Modifier) {
    val arabic = LocalArabic.current
    Group(modifier.padding(bottom = 12.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            RawText(release.version, style = Type.headline, modifier = Modifier.weight(1f))
            Text(dayLabel(release.date), style = Type.small, color = colors.dim, translate = false)
        }
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            (if (arabic) release.arabic else release.english).forEach { line ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    RawText("•", color = colors.accent)
                    RawText(line, color = colors.dim)
                }
            }
        }
    }
}

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val overlays = LocalOverlays.current
    var releases by remember { mutableStateOf<List<Release>>(emptyList()) }
    var newest by remember { mutableStateOf<Release?>(null) }
    var state by remember { mutableStateOf(Check.RUNNING) }
    var round by remember { mutableIntStateOf(0) }
    val installed = remember { Updates.installed(context) }

    fun visit(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { overlays.toast("No browser found") }
    }

    LaunchedEffect(Unit) { releases = Updates.bundled(context).filter { it.code <= installed } }
    LaunchedEffect(round) {
        state = Check.RUNNING
        val found = Updates.latest()
        newest = found?.takeIf { it.code > installed }
        state = if (found == null) Check.FAILED else if (newest != null) Check.NEWER else Check.LATEST
    }

    Page("About", onBack = onBack) {
        item(key = "app") {
            val brand = colors.brand
            Column(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(92.dp).clip(RoundedCornerShape(22.dp)).brandCard(brand.card, brand.cardGlow, brand.cardShade), contentAlignment = Alignment.Center) {
                    LogoMark(54.dp, ink = Color.White, slice = brand.slice)
                }
                Text("Money Manager", style = Type.title, modifier = Modifier.padding(top = 14.dp))
                Text("Version ${releases.firstOrNull()?.version.orEmpty()}", style = Type.small, color = colors.dim)
            }
        }
        item(key = "check") {
            Group(Modifier.padding(bottom = 12.dp)) {
                when (state) {
                    Check.RUNNING -> ListRow("Checking for updates…", minHeight = 58.dp, titleStyle = Type.body)
                    Check.LATEST -> ListRow("You have the latest version", minHeight = 58.dp, titleStyle = Type.body, trailing = { Glyph(R.drawable.ic_checkmark_circle, colors.positive, size = 24.dp) })
                    Check.FAILED -> ListRow("Couldn't check for updates", subtitle = "Tap to try again", minHeight = 62.dp, titleStyle = Type.body, trailing = { Glyph(R.drawable.ic_refresh, colors.accent, size = 22.dp) }) { round++ }
                    Check.NEWER -> ListRow("Version ${newest?.version} is out", subtitle = "Tap to download", minHeight = 62.dp, trailing = { Glyph(R.drawable.ic_download, colors.accent, size = 24.dp) }) { visit(Updates.DOWNLOADS) }
                }
            }
        }
        newest?.let { n -> item(key = "new") { ReleaseCard(n) } }
        if (releases.isNotEmpty()) item(key = "title") { SectionTitle("What's new", top = 14.dp) }
        items(releases, key = { it.code }) { ReleaseCard(it) }
        item(key = "links") {
            Column(Modifier.padding(top = 8.dp)) {
                Group { ListRow("Source code", minHeight = 56.dp, titleStyle = Type.body, chevron = true) { visit(Updates.SOURCE) } }
                Text(
                    "This page asks GitHub for the newest version. Nothing about you or your money is sent.", style = Type.small, color = colors.dim, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp)
                )
                RawText("Ionicons (MIT) · Inter (OFL) · Haze (Apache 2.0)", style = Type.small, color = colors.faint, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}
