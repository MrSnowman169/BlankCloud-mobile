package com.mrsnowman.blankcloud.ui

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.mrsnowman.blankcloud.data.Store
import com.mrsnowman.blankcloud.data.Track
import com.mrsnowman.blankcloud.link.PcLink
import com.mrsnowman.blankcloud.player.Folder
import com.mrsnowman.blankcloud.player.Local
import com.mrsnowman.blankcloud.player.Player
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What the track menu was opened from (decides which actions make sense). */
data class MenuReq(val t: Track, val list: Int = -1, val folder: Folder? = null, val all: List<Track> = emptyList(), val index: Int = 0, val name: String = "")

object Ui {
    var pcKaraoke by mutableStateOf(false)
    var tab by mutableIntStateOf(0)
    var player by mutableStateOf(false)      // full-screen player
    var karaoke by mutableStateOf(false)
    var queue by mutableStateOf(false)
    var eq by mutableStateOf(false)
    var openList by mutableStateOf<Int?>(null)
    var openFolder by mutableStateOf<Folder?>(null)
    var menu by mutableStateOf<MenuReq?>(null)
    var toast by mutableStateOf("")
    var toastN by mutableIntStateOf(0)
    var scanAsk by mutableIntStateOf(0)      // bump to open the QR scanner

    fun say(s: String) { toast = s; toastN++ }
}

/** Pairs with a computer by the QR text and reports the result. */
suspend fun pairWith(code: String): Boolean = try {
    val hadKeys = Store.s.youtubeApiKey.isNotEmpty() || Store.s.soundcloudClientId.isNotEmpty()
    val d = PcLink.pair(code)
    val gotKeys = !hadKeys && (Store.s.youtubeApiKey.isNotEmpty() || Store.s.soundcloudClientId.isNotEmpty())
    Ui.say(S("pc.linked", d.name) + if (gotKeys) " · " + S("pc.keys") else "")
    true
} catch (e: PcLink.LinkError) {
    Ui.say(S("pc.err." + e.code)); false
} catch (e: Exception) {
    Ui.say(S("pc.err.net")); false
}

@Composable
fun AppRoot() {
    val set by Store.settings.collectAsState()
    LaunchedEffect(set.lang) { Lang.set(set.lang.ifEmpty { Lang.system() }) }
    val scope = rememberCoroutineScope()
    val scan = rememberLauncherForActivityResult(ScanContract()) { r -> r.contents?.let { code -> scope.launch { if (pairWith(code)) { Store.update { it.copy(setupDone = true) }; Ui.tab = 2 } } } }
    LaunchedEffect(Ui.scanAsk) {
        if (Ui.scanAsk > 0) scan.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE).setBeepEnabled(false).setOrientationLocked(false).setPrompt(""))
    }
    // a track handed over by the computer opens the player
    val took by PcLink.took.collectAsState()
    LaunchedEffect(took) { if (took != 0L) { Ui.say(S("pc.took", Player.state.value.track?.title.orEmpty())); Ui.player = true } }

    BcTheme(paletteOf(set.theme, set.accent), Style.of(set.style)) {
        Backdrop {
            if (!set.setupDone) Onboarding() else Main()
            Toast()
        }
    }
}

@Composable
private fun Toast() {
    val p = pal
    var show by remember { mutableStateOf(false) }
    LaunchedEffect(Ui.toastN) { if (Ui.toastN > 0) { show = true; delay(3200); show = false } }
    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(bottom = 150.dp, start = 16.dp, end = 16.dp), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(show, enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut()) {
            Box(Modifier.clip(sty.shape).background(lerp(p.deep, p.c, 0.35f)).padding(horizontal = 16.dp, vertical = 10.dp)) {
                T(Ui.toast, color = p.text, size = 14.sp, lines = 3, align = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun Onboarding() {
    val p = pal
    val set by Store.settings.collectAsState()
    var step by remember { mutableIntStateOf(if (set.lang.isEmpty()) 0 else 1) }
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        T("BLANKCLOUD", color = p.a, size = 34.sp, bold = true, spacing = 6.sp)
        Spacer(Modifier.height(6.dp))
        T(S("ob.hello"), color = p.dim, size = 14.sp)
        Spacer(Modifier.height(40.dp))
        if (step == 0) {
            T(S("ob.lang"), color = p.text, size = 18.sp, bold = true)
            Spacer(Modifier.height(16.dp))
            Lang.codes.forEachIndexed { i, c ->
                BigButton(Lang.names[i], primary = Lang.index == i) { Store.update { it.copy(lang = c) }; Lang.set(c); step = 1 }
                Spacer(Modifier.height(10.dp))
            }
        } else {
            Icon(Icons.Rounded.Computer, null, Modifier.size(56.dp), tint = p.b)
            Spacer(Modifier.height(14.dp))
            T(S("ob.pcTitle"), color = p.text, size = 20.sp, bold = true)
            Spacer(Modifier.height(10.dp))
            T(S("ob.pcText"), color = p.dim, size = 14.sp, lines = 12, align = TextAlign.Center)
            Spacer(Modifier.height(26.dp))
            BigButton(S("ob.scan"), primary = true, icon = Icons.Rounded.QrCodeScanner) { Ui.scanAsk++ }
            Spacer(Modifier.height(10.dp))
            CodeEntry()
            Spacer(Modifier.height(10.dp))
            BigButton(S("ob.skip")) { Store.update { it.copy(setupDone = true) } }
            Spacer(Modifier.height(14.dp))
            ConnectHelp()
        }
    }
}

/** How to connect and what to do when the computer's firewall is in the way; the commands can be selected and copied. */
@Composable
fun ConnectHelp(modifier: Modifier = Modifier) {
    val p = pal
    androidx.compose.foundation.text.selection.SelectionContainer {
        Column(modifier) {
            T(S("pc.how"), color = p.dim, size = 12.sp, lines = 12)
            Spacer(Modifier.height(8.dp))
            T(S("pc.fw"), color = p.dim, size = 12.sp, lines = 14)
        }
    }
}

/** "Enter the code by hand": for when the camera is not an option. */
@Composable
fun CodeEntry() {
    val scope = rememberCoroutineScope()
    var ask by remember { mutableStateOf(false) }
    BigButton(S("pc.code")) { ask = true }
    if (ask) InputDialog(S("pc.code"), S("pc.codeHint"), "", onDismiss = { ask = false }) { code ->
        ask = false
        scope.launch { if (pairWith(code)) { Store.update { it.copy(setupDone = true) }; Ui.tab = 2 } }
    }
}

@Composable
fun BigButton(text: String, modifier: Modifier = Modifier, primary: Boolean = false, icon: ImageVector? = null, onClick: () -> Unit) {
    val p = pal
    val s = sty
    Row(
        modifier.fillMaxWidth().heightIn(min = 50.dp).clip(s.btnShape.let { if (s == Style.Zen || s == Style.Cosmos) androidx.compose.foundation.shape.RoundedCornerShape(26.dp) else it })
            .background(if (primary) p.a else p.panel).clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(22.dp), tint = if (primary) p.bg else p.a); Spacer(Modifier.width(10.dp)) }
        T(text, color = if (primary) p.bg else p.text, size = 16.sp, bold = primary, upper = true, lines = 2, align = TextAlign.Center)
    }
}

@Composable
fun InputDialog(title: String, hint: String, initial: String, onDismiss: () -> Unit, onDone: (String) -> Unit) {
    val p = pal
    var text by remember { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.clip(sty.shape).background(lerp(p.bg, p.deep, 0.8f)).padding(20.dp)) {
            T(title, color = p.a, size = 17.sp, bold = true, upper = true)
            Spacer(Modifier.height(14.dp))
            Field(text, { text = it }, hint, Modifier.focusRequester(focus)) { if (text.isNotBlank()) onDone(text.trim()) }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigButton(S("cancel"), Modifier.weight(1f), onClick = onDismiss)
                BigButton(S("ok"), Modifier.weight(1f), primary = true) { if (text.isNotBlank()) onDone(text.trim()) }
            }
        }
        LaunchedEffect(Unit) { focus.requestFocus() }
    }
}

@Composable
fun Field(value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier, leading: ImageVector? = null, onDone: () -> Unit = {}) {
    val p = pal
    Row(Modifier.fillMaxWidth().clip(sty.btnShape.let { if (sty == Style.Zen || sty == Style.Cosmos) androidx.compose.foundation.shape.RoundedCornerShape(24.dp) else it }).background(p.panel).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (leading != null) { Icon(leading, null, Modifier.size(20.dp), tint = p.dim); Spacer(Modifier.width(10.dp)) }
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) T(hint, color = p.dim, size = 16.sp)
            BasicTextField(value, onChange, modifier.fillMaxWidth(), singleLine = true, cursorBrush = SolidColor(p.a),
                textStyle = TextStyle(color = p.text, fontSize = 16.sp, fontFamily = sty.font),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { onDone() }))
        }
    }
}

@Composable
fun PickDialog(title: String, items: List<String>, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val p = pal
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.clip(sty.shape).background(lerp(p.bg, p.deep, 0.8f)).padding(vertical = 14.dp)) {
            T(title, Modifier.padding(horizontal = 20.dp, vertical = 6.dp), color = p.a, size = 17.sp, bold = true, upper = true)
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                itemsIndexed(items) { i, s ->
                    T(s, Modifier.fillMaxWidth().clickable { onPick(i) }.padding(horizontal = 20.dp, vertical = 13.dp), size = 16.sp)
                }
            }
        }
    }
}

@Composable
private fun Main() {
    val p = pal
    val pc by PcLink.state.collectAsState()
    BackHandler(Ui.player || Ui.karaoke || Ui.queue || Ui.eq || Ui.openList != null || Ui.openFolder != null) {
        when {
            Ui.eq -> Ui.eq = false
            Ui.queue -> Ui.queue = false
            Ui.karaoke -> Ui.karaoke = false
            Ui.player -> Ui.player = false
            Ui.openList != null -> Ui.openList = null
            else -> Ui.openFolder = null
        }
    }
    val tabs: @Composable (Modifier) -> Unit = { m ->
        Box(m) {
            when (Ui.tab) {
                0 -> HomeTab()
                1 -> SearchTab()
                2 -> { // the remote wears the computer's theme and style
                    val st = pc
                    if (st != null && st.theme.a.isNotEmpty()) BcTheme(paletteOf(st.theme), Style.of(st.style)) { Backdrop { PcTab() } } else PcTab()
                }
                else -> SettingsTab()
            }
        }
    }
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        if (maxWidth > maxHeight) Row(Modifier.fillMaxSize()) { // lying on its side: the tabs move to a rail, the height goes to the content
            NavBar(true)
            Column(Modifier.weight(1f).fillMaxHeight()) {
                tabs(Modifier.weight(1f).fillMaxWidth())
                if (Ui.tab != 2) MiniPlayer()
            }
        } else Column(Modifier.fillMaxSize()) {
            tabs(Modifier.weight(1f).fillMaxWidth())
            if (Ui.tab != 2) MiniPlayer()
            NavBar(false)
        }
    }
    AnimatedVisibility(Ui.player, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) { Backdrop { PlayerScreen() } }
    Ui.menu?.let { TrackMenu(it) }
}

@Composable
private fun NavBar(rail: Boolean) {
    val p = pal
    val online by PcLink.online.collectAsState()
    val items = listOf(Icons.Rounded.LibraryMusic to "tab.home", Icons.Rounded.Search to "tab.search", Icons.Rounded.Computer to "tab.pc", Icons.Rounded.Settings to "tab.settings")
    @Composable
    fun Item(i: Int, m: Modifier) {
        val (ic, key) = items[i]
        val on = Ui.tab == i
        Column(m.clickable { Ui.tab = i; if (i != 0) { Ui.openList = null; Ui.openFolder = null } }.padding(vertical = 6.dp, horizontal = if (rail) 10.dp else 0.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box {
                Icon(ic, null, Modifier.size(24.dp), tint = if (on) p.a else p.dim)
                if (i == 2 && online) Box(Modifier.size(8.dp).align(Alignment.TopEnd).clip(androidx.compose.foundation.shape.CircleShape).background(p.play))
            }
            T(S(key), color = if (on) p.a else p.dim, size = 11.sp, bold = on, upper = true)
        }
    }
    if (rail) Column(Modifier.fillMaxHeight().width(92.dp).background(lerp(p.bg, p.deep, 0.35f))) { items.indices.forEach { Item(it, Modifier.weight(1f).fillMaxWidth()) } }
    else Row(Modifier.fillMaxWidth().background(lerp(p.bg, p.deep, 0.35f)).padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly) { items.indices.forEach { Item(it, Modifier.weight(1f)) } }
}

@Composable
fun MiniPlayer() {
    val p = pal
    val st by Player.state.collectAsState()
    val t = st.track ?: return
    val tick = frameTime()
    val frac = remember(tick) { if (Player.duration > 0) (Player.position / Player.duration).toFloat().coerceIn(0f, 1f) else 0f }
    Column(Modifier.fillMaxWidth().background(lerp(p.bg, p.deep, 0.75f)).clickable { Ui.player = true }) {
        LinearProgressIndicator(progress = { frac }, Modifier.fillMaxWidth().height(2.dp), color = p.a, trackColor = Color.Transparent, drawStopIndicator = {})
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Thumb(t.cover, 42.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                T(t.title, size = 14.sp, bold = true)
                T(t.artist.ifBlank { st.name }, color = p.dim, size = 12.sp)
            }
            IconBtn(if (st.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, onClick = { Player.toggle() })
            IconBtn(Icons.Rounded.SkipNext, onClick = { Player.next() })
        }
    }
}
