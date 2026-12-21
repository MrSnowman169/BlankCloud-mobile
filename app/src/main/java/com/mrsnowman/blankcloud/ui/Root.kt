package com.mrsnowman.blankcloud.ui

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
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
    var openRec by mutableStateOf<Int?>(null)     // a recommendation list: 0 "For you", 1 "You may like"
    var menu by mutableStateOf<MenuReq?>(null)
    var toast by mutableStateOf("")
    var toastN by mutableIntStateOf(0)
    var scanAsk by mutableIntStateOf(0)      // bump to open the QR scanner
    val browse = androidx.compose.runtime.mutableStateListOf<Track>() // opened artist / album / playlist pages, the last on top
    var setPage by mutableStateOf("")        // settings: "" the list · sound · look · widgets · link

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

    // "adapted": the colors of the cover of what plays; any change of colors flows instead of snapping
    val now by Player.state.collectAsState()
    val adapted = set.theme == "adapted"
    val accent = adaptedAccent(now.track?.key.orEmpty(), now.track?.cover.orEmpty(), adapted)
    val base = if (adapted) autoTheme(accent.ifEmpty { set.accent }).copy(name = "adapted") else paletteOf(set.theme, set.accent)
    val style = Style.of(set.style)
    BcTheme(animated(base, if (style.still) 0 else 900), style) { // a 0.9 s smoothstep fade, as on the PC; Static: the new colors at once
        Backdrop(Modifier.snowTouch()) {
            androidx.compose.animation.Crossfade(set.setupDone, label = "setup") { done -> if (!done) Onboarding() else Box(Modifier.fillMaxSize()) { Main() } }
            Toast()
        }
        if (set.setupDone) { UpdateWatch(); NewsDialog() }
        if (set.snow) { SnowField.top = if (Ui.player) 1 else 0; Snow() }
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
    val shape = sty.btnShape.let { if (sty == Style.Zen || sty == Style.Cosmos) androidx.compose.foundation.shape.RoundedCornerShape(24.dp) else it }
    Row(Modifier.fillMaxWidth().snowy(shape).clip(shape).background(p.panel).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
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
    val pc by PcLink.state.collectAsState()
    BackHandler(Ui.player || Ui.karaoke || Ui.queue || Ui.eq || Ui.browse.isNotEmpty() || Ui.openList != null || Ui.openRec != null || Ui.openFolder != null || (Ui.tab == 3 && Ui.setPage.isNotEmpty())) {
        when {
            Ui.eq -> Ui.eq = false
            Ui.queue -> Ui.queue = false
            Ui.karaoke -> Ui.karaoke = false
            Ui.player -> Ui.player = false
            Ui.tab == 3 && Ui.setPage.isNotEmpty() -> Ui.setPage = if (Ui.setPage == "widgets") "look" else ""
            Ui.browse.isNotEmpty() && Ui.tab <= 1 -> Ui.browse.removeLastOrNull()
            Ui.openList != null -> Ui.openList = null
            Ui.openRec != null -> Ui.openRec = null
            else -> Ui.openFolder = null
        }
    }
    val tabs: @Composable (Modifier) -> Unit = { m ->
        // a tab or a page opened over it; screens slide in from the side they come from
        val key = if (Ui.browse.isNotEmpty() && Ui.tab <= 1) 100 + Ui.browse.size else Ui.tab
        val noMove = still
        AnimatedContent(key, m, transitionSpec = {
            val dir = if (targetState > initialState) 1 else -1
            maybe(noMove, (slideInHorizontally(tween(260)) { it / 6 * dir } + fadeIn(tween(260))) togetherWith (slideOutHorizontally(tween(200)) { -it / 6 * dir } + fadeOut(tween(160))))
        }, label = "tabs") { k ->
            Box(Modifier.fillMaxSize()) {
                when {
                    k > 100 -> Ui.browse.getOrNull(k - 101)?.let { BrowseScreen(it) }
                    k == 0 -> HomeTab()
                    k == 1 -> SearchTab()
                    k == 2 -> { // the remote wears the computer's theme and style
                        val st = pc
                        if (st != null && st.theme.a.isNotEmpty()) BcTheme(animated(paletteOf(st.theme), if (Style.of(st.style).still) 0 else 900), Style.of(st.style)) { Backdrop { PcTab() } } else PcTab()
                    }
                    else -> SettingsTab()
                }
            }
        }
    }
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        if (maxWidth > maxHeight) Row(Modifier.fillMaxSize()) { // lying on its side: the tabs move to a rail, the height goes to the content
            NavBar(true)
            Column(Modifier.weight(1f).fillMaxHeight()) {
                tabs(Modifier.weight(1f).fillMaxWidth())
                AnimatedVisibility(Ui.tab != 2, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) { MiniPlayer() }
            }
        } else Column(Modifier.fillMaxSize()) {
            tabs(Modifier.weight(1f).fillMaxWidth())
            AnimatedVisibility(Ui.tab != 2, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) { MiniPlayer() }
            NavBar(false)
        }
    }
    AnimatedVisibility(Ui.player, enter = slideInVertically(spring(dampingRatio = 0.86f, stiffness = 380f)) { it } + fadeIn(), exit = slideOutVertically(tween(240)) { it } + fadeOut(tween(200))) {
        // the player covers the screen whole: nothing shows through, and a touch on an empty place stays here;
        // a swipe down puts it away
        var pull by remember { mutableStateOf(0f) }
        Backdrop(Modifier.pointerInput(Unit) { detectTapGestures { } }.pointerInput(Unit) {
            detectVerticalDragGestures(onDragStart = { pull = 0f }, onDragEnd = { if (pull > 140.dp.toPx()) { Ui.player = false; Ui.karaoke = false }; pull = 0f }) { _, dy -> pull += dy }
        }) { androidx.compose.runtime.CompositionLocalProvider(LocalSnowLayer provides 1) { PlayerScreen() } }
    }
    Ui.menu?.let { TrackMenu(it) }
}
