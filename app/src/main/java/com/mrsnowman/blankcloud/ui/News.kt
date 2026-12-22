package com.mrsnowman.blankcloud.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mrsnowman.blankcloud.data.Store
import com.mrsnowman.blankcloud.net.Update
import kotlinx.coroutines.launch

/** What a release brought, very briefly: ru · uk · en. The newest first. */
private val notes: List<Pair<String, List<List<String>>>> = listOf(
    "2.20" to listOf(
        listOf(
            "Версия 2.20, как на ПК",
            "Плейлист можно скачать на телефон целиком: очередь, прогресс, играет без сети",
            "Скачанное на ПК приходит по Wi-Fi: «Получить новые загрузки» и «Плейлисты с ПК»",
            "Ещё 5 тем с ПК (midnight, forest, ember, abyss, void) и стиль Static",
            "Адаптивная тема: цвет из случайного места обложки, свой для каждого трека",
            "Стиль ASCII, как в консоли: рамки из символов, моноширинный шрифт, обложка пиксель-артом",
            "Рекомендации на главной: «Для тебя» и «Может понравиться», как на ПК (выключаются в настройках)",
            "«Звук → Пауза при отключении наушников»: выключи, и музыка продолжит играть из динамика",
        ),
        listOf(
            "Версія 2.20, як на ПК",
            "Плейлист можна завантажити на телефон повністю: черга, прогрес, грає без мережі",
            "Завантажене на ПК приходить по Wi-Fi: «Отримати нові завантаження» і «Плейлисти з ПК»",
            "Ще 5 тем з ПК (midnight, forest, ember, abyss, void) і стиль Static",
            "Адаптивна тема: колір із випадкового місця обкладинки, свій для кожного треку",
            "Стиль ASCII, як у консолі: рамки із символів, моноширинний шрифт, обкладинка піксель-артом",
            "Рекомендації на головній: «Для тебе» і «Може сподобатися», як на ПК (вимикаються в налаштуваннях)",
            "«Звук → Пауза при відключенні навушників»: вимкни, і музика гратиме далі з динаміка",
        ),
        listOf(
            "Version 2.20, as on the PC",
            "Download a whole playlist to the phone: a queue, progress, plays offline",
            "The PC's downloads come over Wi-Fi: Receive new downloads and Playlists from PC",
            "5 more themes from the PC (midnight, forest, ember, abyss, void) and the Static style",
            "Adapted theme: a color from a random spot of the cover, a new one for every track",
            "The ASCII style, like the terminal: frames of characters, a monospace font, a pixel-art cover",
            "Recommendations on the home screen: For you and You may like, as on the PC (off in the settings)",
            "Sound → Pause when headphones disconnect: turn it off and the music goes on from the speaker",
        ),
    ),
    "1.08" to listOf(
        listOf(
            "Виджеты на рабочий стол: широкий и с большой обложкой, тянутся под любой размер",
            "Виджет меняет стиль и цвета вместе с приложением; свои — в «Интерфейс → Виджеты»",
            "Исправлены мелкие баги",
        ),
        listOf(
            "Віджети на робочий стіл: широкий і з великою обкладинкою, тягнуться під будь-який розмір",
            "Віджет змінює стиль і кольори разом із застосунком; власні — в «Інтерфейс → Віджети»",
            "Виправлено дрібні баги",
        ),
        listOf(
            "Home-screen widgets: a wide one and one with a big cover, resizable to any size",
            "The widget follows the app's style and colors; set its own in Interface → Widgets",
            "Minor bug fixes",
        ),
    ),
    "1.06" to listOf(
        listOf(
            "Обновления: когда выходит новая версия, в настройках появляется кнопка «Обновить приложение»",
            "Музыка выключается, если смахнуть приложение из списка недавних",
            "У плейлистов и альбомов видно, сколько они длятся",
        ),
        listOf(
            "Оновлення: коли виходить нова версія, в налаштуваннях з'являється кнопка «Оновити застосунок»",
            "Музика вимикається, якщо змахнути застосунок зі списку недавніх",
            "У плейлистів і альбомів видно, скільки вони тривають",
        ),
        listOf(
            "Updates: when a new version comes out, the settings show an \"Update the app\" button",
            "The music stops when the app is swiped away from the recent apps",
            "Playlists and albums show how long they are",
        ),
    ),
)

/** Asks GitHub once per start whether a newer version is out. */
@Composable
fun UpdateWatch() {
    LaunchedEffect(Unit) {
        val v = Update.check()
        if (v.isNotEmpty()) Ui.say(S("upd.toast", v))
    }
}

/** The settings: nothing while this build is the latest, otherwise the button that downloads the new one. */
@Composable
fun UpdateCard() {
    val p = pal
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    AnimatedVisibility(Update.latest.isNotEmpty(), enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
        Panel(Modifier.padding(horizontal = 12.dp, vertical = 10.dp).fillMaxWidth(), focused = true) {
            Column {
                T(S("upd.new", Update.latest), size = 16.sp, bold = true, color = p.a)
                T(S("upd.hint"), size = 12.sp, color = p.dim, lines = 2)
                Spacer(Modifier.height(10.dp))
                val pr = Update.progress
                if (pr >= 0f) {
                    Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(p.deep)) {
                        Box(Modifier.fillMaxWidth(pr.coerceIn(0.02f, 1f)).height(6.dp).clip(CircleShape).background(p.a))
                    }
                    Spacer(Modifier.height(6.dp))
                    T(S("upd.loading", (pr * 100).toInt()), size = 12.sp, color = p.dim)
                } else BigButton(S("upd.btn"), Modifier.fillMaxWidth(), primary = true, icon = Icons.Rounded.SystemUpdate) {
                    scope.launch { if (!Update.install(ctx.applicationContext)) Ui.say(S("upd.fail")) }
                }
            }
        }
    }
}

/** Once after an update: what the new version brought. It cannot be switched off. */
@Composable
fun NewsDialog() {
    val set by Store.settings.collectAsState()
    val cur = Update.current
    if (!set.setupDone || set.seenVersion == cur) return
    val note = notes.firstOrNull()?.takeIf { Update.newer(it.first, set.seenVersion) && !Update.newer(it.first, cur) }
    if (note == null) { LaunchedEffect(cur) { Store.update { it.copy(seenVersion = cur) } }; return }
    val p = pal
    val close = { Store.update { it.copy(seenVersion = cur) } }
    Dialog(onDismissRequest = close, properties = DialogProperties(dismissOnClickOutside = false)) {
        Column(Modifier.clip(sty.shape).background(lerp(p.bg, p.deep, 0.8f)).padding(20.dp)) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                AppLogo(34.dp)
                Spacer(Modifier.width(10.dp))
                Column {
                    T(S("news.title"), size = 19.sp, bold = true, color = p.a)
                    T("BlankCloud " + note.first, size = 12.sp, color = p.dim)
                }
            }
            Spacer(Modifier.height(14.dp))
            note.second[Lang.index].forEach { line ->
                Row(Modifier.padding(vertical = 5.dp)) {
                    Box(Modifier.padding(top = 7.dp).size(6.dp).clip(CircleShape).background(p.play))
                    Spacer(Modifier.width(10.dp))
                    T(line, size = 14.sp, lines = 5)
                }
            }
            Spacer(Modifier.height(14.dp))
            BigButton(S("news.ok"), Modifier.fillMaxWidth(), primary = true, onClick = close)
        }
    }
}
