package com.mrsnowman.blankcloud.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.mrsnowman.blankcloud.MainActivity
import com.mrsnowman.blankcloud.R
import com.mrsnowman.blankcloud.data.JSON
import com.mrsnowman.blankcloud.data.Settings
import com.mrsnowman.blankcloud.data.Store
import com.mrsnowman.blankcloud.data.Track
import com.mrsnowman.blankcloud.player.Player
import com.mrsnowman.blankcloud.ui.Palette
import com.mrsnowman.blankcloud.ui.Style
import com.mrsnowman.blankcloud.ui.autoTheme
import com.mrsnowman.blankcloud.ui.coverAccent
import com.mrsnowman.blankcloud.ui.paletteOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import java.io.File

/** What played last: the widget shows it and its play button goes on from there after the app was closed. */
@Serializable
private data class Session(val queue: List<Track> = emptyList(), val index: Int = 0, val name: String = "", val pos: Double = 0.0)

/**
 * The home-screen widgets. Both kinds share one layout: a picture drawn for the exact size the widget
 * has now (WidgetArt), touch boxes over its buttons and, when it snows in the app, sliding snow.
 */
object Widgets {
    private lateinit var app: Context
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val lock = Mutex()
    private var last = Session()
    private var coverUrl = ""
    private var cover: Bitmap? = null

    private val _revision = MutableStateFlow(0)
    /** Grows when what the widgets show has changed; the settings page redraws its previews by it. */
    val revision: StateFlow<Int> = _revision

    private data class Look(val track: Track?, val playing: Boolean, val repeat: Int, val liked: Boolean, val style: String, val theme: String, val accent: String, val snow: Boolean)

    private val track: Track? get() = Player.state.value.track ?: last.queue.getOrNull(last.index)

    private fun style(s: Settings) = if (s.widgetStyle == "auto") s.style else s.widgetStyle
    private fun theme(s: Settings) = if (s.widgetTheme == "auto") s.theme else s.widgetTheme

    private fun look(): Look {
        val s = Store.s; val st = Player.state.value; val t = track
        return Look(t, st.playing, st.repeat, t != null && Store.isLiked(t), style(s), theme(s), s.accent, s.snow)
    }

    fun init(ctx: Context) {
        if (::app.isInitialized) return
        app = ctx.applicationContext
        last = runCatching { JSON.decodeFromString(Session.serializer(), File(app.filesDir, "session.json").readText()) }.getOrDefault(Session())
        scope.launch {
            combine(Player.state, Store.settings, Store.library) { _, _, _ -> look() }.distinctUntilChanged().collectLatest {
                remember()
                delay(40) // a track change comes as several events
                refresh()
            }
        }
    }

    private suspend fun refresh() {
        val url = track?.cover.orEmpty()
        if (url != coverUrl && withTimeoutOrNull(700) { loadCover(url) } == null) {
            push(); loadCover(url) // a slow network: the new title first, its picture when it comes
        }
        push()
    }

    /** Saves the queue around the current track. */
    private fun remember() {
        val st = Player.state.value
        if (st.track == null) return
        val from = (st.index - 20).coerceAtLeast(0)
        last = Session(st.queue.drop(from).take(120), st.index - from, st.name, Player.position)
        val text = JSON.encodeToString(Session.serializer(), last)
        scope.launch(Dispatchers.IO) { lock.withLock { runCatching {
            val tmp = File(app.filesDir, "session.json.tmp"); tmp.writeText(text); tmp.renameTo(File(app.filesDir, "session.json"))
        } } }
    }

    private suspend fun loadCover(url: String): Boolean {
        val b = if (url.isEmpty()) null else runCatching {
            SingletonImageLoader.get(app).execute(ImageRequest.Builder(app).data(url).size(640).allowHardware(false).build()).image?.toBitmap()?.let { b ->
                // YouTube's 4:3 pictures are the video with black bars above and below
                if ("ytimg.com" in url && kotlin.math.abs(b.width * 3 - b.height * 4) < 12) (b.width * 9 / 16).let { hh -> Bitmap.createBitmap(b, 0, (b.height - hh) / 2, b.width, hh) } else b
            }
        }.getOrNull()
        if (url != track?.cover.orEmpty()) return true
        cover = b
        // a picture that failed to load is asked for again on the next change
        coverUrl = if (b == null && url.isNotEmpty()) "?" else url
        return true
    }

    private fun spec(): WidgetArt.Spec {
        val l = look()
        val pic = cover.takeIf { coverUrl == l.track?.cover.orEmpty() }
        // adapted: the very color the app picked from the cover for this track (its spot is random)
        val shared = com.mrsnowman.blankcloud.ui.Adapt.accent.takeIf { com.mrsnowman.blankcloud.ui.Adapt.key == l.track?.key && it.isNotEmpty() }
        val p: Palette = if (l.theme == "adapted") autoTheme(shared ?: pic?.let { coverAccent(Bitmap.createScaledBitmap(it, 48, 48, true)) } ?: l.accent) else paletteOf(l.theme, l.accent)
        return WidgetArt.Spec(Style.of(l.style).look, p, l.track?.title ?: "BlankCloud", l.track?.artist.orEmpty(), pic, l.playing, l.liked, l.repeat, l.snow)
    }

    suspend fun preview(wDp: Int, hDp: Int, density: Float): Bitmap {
        if (coverUrl != track?.cover.orEmpty()) withTimeoutOrNull(700) { loadCover(track?.cover.orEmpty()) }
        val s = spec()
        return withContext(Dispatchers.Default) { WidgetArt.draw(s, (wDp * density).toInt(), (hDp * density).toInt(), density).bmp }
    }

    private val kinds = listOf(WideWidget::class.java, BigWidget::class.java)

    private suspend fun push() {
        _revision.value++
        val m = AppWidgetManager.getInstance(app) ?: return
        val ids = kinds.flatMap { k -> m.getAppWidgetIds(ComponentName(app, k)).toList() }
        if (ids.isEmpty()) return
        val s = spec()
        withContext(Dispatchers.Default) { for (id in ids) runCatching { m.updateAppWidget(id, views(m.getAppWidgetOptions(id), s)) } }
    }

    /** The launcher added or resized a widget. */
    suspend fun redraw() = refresh()

    private fun views(o: Bundle, s: WidgetArt.Spec): RemoteViews {
        if (Build.VERSION.SDK_INT >= 31) {
            @Suppress("DEPRECATION")
            val sizes = o.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES).orEmpty().distinct().filter { it.width > 0 && it.height > 0 }.take(4)
            if (sizes.isNotEmpty()) return RemoteViews(sizes.associateWith { one(it.width, it.height, s, sizes.size) })
        }
        fun dp(k: String, d: Int) = o.getInt(k, 0).let { if (it > 0) it else d }.toFloat()
        val minW = dp(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250); val maxH = dp(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 80)
        val maxW = dp(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 250); val minH = dp(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 80)
        return RemoteViews(one(maxW, minH, s, 2), one(minW, maxH, s, 2)) // landscape, portrait
    }

    private fun one(wDp: Float, hDp: Float, s: WidgetArt.Spec, parts: Int): RemoteViews {
        val real = app.resources.displayMetrics.density
        // the system limits the pictures of a widget to 1.5 screens in all: big widgets are drawn a little coarser
        val room = 1_300_000f / parts.coerceAtLeast(1)
        val px = wDp * hDp * real * real
        val d = if (px > room) real * kotlin.math.sqrt(room / px) else real
        val art = WidgetArt.draw(s, (wDp * d).toInt().coerceAtLeast(40), (hDp * d).toInt().coerceAtLeast(30), d)
        val rv = RemoteViews(app.packageName, R.layout.widget)
        rv.setImageViewBitmap(R.id.w_art, art.bmp)
        rv.setOnClickPendingIntent(R.id.w_art, PendingIntent.getActivity(app, 1, Intent(app, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        val k = real / d
        val z = art.keys
        rv.setViewPadding(R.id.w_row, (z.left * k).toInt(), (z.top * k).toInt(), ((art.bmp.width - z.right) * k).toInt(), ((art.bmp.height - z.bottom) * k).toInt())
        val side = if (art.five) View.VISIBLE else View.GONE
        rv.setViewVisibility(R.id.w_like, side); rv.setViewVisibility(R.id.w_repeat, side)
        listOf(R.id.w_like to "like", R.id.w_prev to "prev", R.id.w_play to "play", R.id.w_next to "next", R.id.w_repeat to "repeat").forEachIndexed { i, (id, what) ->
            rv.setOnClickPendingIntent(id, PendingIntent.getBroadcast(app, 10 + i, Intent(app, WidgetKeys::class.java).setAction(what).addFlags(Intent.FLAG_RECEIVER_FOREGROUND), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        }
        rv.setContentDescription(R.id.w_art, listOf(s.title, s.artist).filter { it.isNotEmpty() }.joinToString(" — "))
        rv.setViewVisibility(R.id.w_snow, if (s.snow) View.VISIBLE else View.GONE)
        if (s.snow) {
            val far = WidgetArt.snow(wDp, hDp, false); val near = WidgetArt.snow(wDp, hDp, true)
            rv.setImageViewBitmap(R.id.w_far_a, far); rv.setImageViewBitmap(R.id.w_far_b, far)
            rv.setImageViewBitmap(R.id.w_near_a, near); rv.setImageViewBitmap(R.id.w_near_b, near)
            if (Build.VERSION.SDK_INT >= 31) {
                // the snow keeps to the widget's corners; where only the lower ones are round,
                // the upper ones are pushed out above the widget
                val r = art.round / d
                rv.setViewOutlinePreferredRadius(R.id.w_clip, r, TypedValue.COMPLEX_UNIT_DIP)
                rv.setBoolean(R.id.w_clip, "setClipToOutline", true)
                val up = if (art.roundTop) 0f else r
                rv.setViewLayoutMargin(R.id.w_clip, RemoteViews.MARGIN_TOP, -up, TypedValue.COMPLEX_UNIT_DIP)
                rv.setViewLayoutMargin(R.id.w_fall, RemoteViews.MARGIN_TOP, up, TypedValue.COMPLEX_UNIT_DIP)
            }
        }
        return rv
    }

    /** A button of a widget. */
    fun key(what: String) {
        val live = Player.state.value.track != null
        val resume = { play: Boolean ->
            val i = last.index.coerceIn(0, (last.queue.size - 1).coerceAtLeast(0))
            if (last.queue.isEmpty()) open()
            else { Player.play(last.queue, i, last.name, last.pos); if (!play) Player.pause() }
        }
        when (what) {
            "play" -> if (live) Player.toggle() else resume(true)
            "next" -> { if (!live) resume(true); Player.next() }
            "prev" -> { if (!live) resume(true); Player.prev() }
            "like" -> track?.let { Store.toggleLike(it) } ?: open()
            "repeat" -> Player.cycleRepeat()
        }
    }

    private fun open() { runCatching { app.startActivity(Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }

    fun canPin(ctx: Context) = AppWidgetManager.getInstance(ctx)?.isRequestPinAppWidgetSupported == true
    fun pin(ctx: Context, kind: Class<*>) { runCatching { AppWidgetManager.getInstance(ctx).requestPinAppWidget(ComponentName(ctx, kind), null, null) } }

    internal fun later(r: BroadcastReceiver.PendingResult?, block: suspend () -> Unit) {
        scope.launch { try { withTimeoutOrNull(8000) { block() } } finally { r?.finish() } }
    }
}

open class WideWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, m: AppWidgetManager, ids: IntArray) { Widgets.init(context); Widgets.later(goAsync()) { Widgets.redraw() } }
    override fun onAppWidgetOptionsChanged(context: Context, m: AppWidgetManager, id: Int, o: Bundle) { Widgets.init(context); Widgets.later(goAsync()) { Widgets.redraw() } }
}

class BigWidget : WideWidget()

class WidgetKeys : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Widgets.init(context)
        // the process stays awake until the player's service has come to the foreground
        Widgets.later(goAsync()) { Widgets.key(intent.action.orEmpty()); delay(2500) }
    }
}
