package com.mrsnowman.blankcloud.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mrsnowman.blankcloud.BuildConfig
import com.mrsnowman.blankcloud.data.Store

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    T(title, Modifier.padding(start = 16.dp, top = 18.dp, bottom = 6.dp), color = pal.b, size = 12.sp, bold = true, spacing = 1.5.sp)
    Panel(Modifier.padding(horizontal = 12.dp).fillMaxWidth()) { Column { content() } }
}

@Composable
private fun Chips(items: List<Pair<String, String>>, current: String, onPick: (String) -> Unit) {
    val p = pal
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (id, name) ->
            val on = id == current
            T(name, Modifier.clip(sty.btnShape).background(if (on) p.a else p.deep).clickable { onPick(id) }.padding(horizontal = 13.dp, vertical = 8.dp), color = if (on) p.bg else p.text, size = 14.sp, bold = on)
        }
    }
}

@Composable
fun SettingsTab() {
    val p = pal
    val set by Store.settings.collectAsState()
    var edit by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Header(S("tab.settings"))
        Group(S("set.look")) {
            T(S("set.style"), color = p.dim, size = 13.sp)
            Chips(Style.entries.map { it.id to it.title }, set.style) { id -> Store.update { it.copy(style = id) } }
            Spacer(Modifier.height(8.dp))
            T(S("set.theme"), color = p.dim, size = 13.sp)
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                (themes + autoTheme(set.accent)).forEach { th ->
                    val on = th.name == set.theme || (th.name == "custom" && themes.none { it.name == set.theme })
                    Column(Modifier.clickable { Store.update { it.copy(theme = th.name) } }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(46.dp).clip(CircleShape).background(Brush.linearGradient(listOf(th.a, th.b, th.c))).border(if (on) 3.dp else 0.dp, if (on) p.text else androidx.compose.ui.graphics.Color.Transparent, CircleShape))
                        T(th.name, color = if (on) p.text else p.dim, size = 11.sp, bold = on)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().clickable { edit = "accent" }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                T(S("set.accent"), Modifier.weight(1f), size = 15.sp)
                Box(Modifier.size(22.dp).clip(CircleShape).background(hex(set.accent))); Spacer(Modifier.width(8.dp)); T(set.accent, color = p.dim, size = 13.sp)
            }
            T(S("set.pcNote"), color = p.dim, size = 12.sp, lines = 3)
        }
        Group(S("set.lang").uppercase()) {
            Chips(Lang.codes.zip(Lang.names), set.lang.ifEmpty { Lang.codes[Lang.index] }) { c -> Store.update { it.copy(lang = c) } }
        }
        Group(S("set.sound")) {
            Row(Modifier.fillMaxWidth().clickable { Ui.eq = true; Ui.player = true }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                T(S("p.eq"), Modifier.weight(1f), size = 15.sp); T(if (set.eq.enabled) S("eq." + set.eq.preset.ifEmpty { "custom" }) else "—", color = p.dim, size = 13.sp)
            }
            T(S("l.formats"), color = p.dim, size = 12.sp, lines = 3)
        }
        Group(S("set.keys")) {
            listOf("yt" to set.youtubeApiKey, "sc" to set.soundcloudClientId).forEach { (id, v) ->
                Row(Modifier.fillMaxWidth().clickable { edit = id }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    T(S("set.$id"), Modifier.weight(1f), size = 15.sp); T(S(if (v.isNotEmpty()) "set.set" else "set.unset"), color = if (v.isNotEmpty()) p.play else p.dim, size = 13.sp)
                }
            }
            T(S("set.keysNote"), color = p.dim, size = 12.sp, lines = 4)
        }
        Group(S("set.about")) {
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) { T(S("set.version"), Modifier.weight(1f), size = 15.sp); T(BuildConfig.VERSION_NAME, color = p.dim, size = 13.sp) }
            T("Made by MrSnowman", color = p.b, size = 13.sp, bold = true)
            T("github.com/MrSnowman169/BlankCloud-mobile", color = p.dim, size = 12.sp)
        }
        Spacer(Modifier.height(24.dp))
    }
    when (edit) {
        "accent" -> InputDialog(S("set.accent"), "#RRGGBB", set.accent, { edit = "" }) { v -> edit = ""; if (Regex("#?[0-9a-fA-F]{6}").matches(v)) Store.update { it.copy(accent = "#" + v.removePrefix("#").uppercase(), theme = "custom") } }
        "yt" -> InputDialog(S("set.yt"), "AIza…", set.youtubeApiKey, { edit = "" }) { v -> edit = ""; Store.update { it.copy(youtubeApiKey = v) } }
        "sc" -> InputDialog(S("set.sc"), "client_id", set.soundcloudClientId, { edit = "" }) { v -> edit = ""; Store.update { it.copy(soundcloudClientId = v) } }
    }
}
