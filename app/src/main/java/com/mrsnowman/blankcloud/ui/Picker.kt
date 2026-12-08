package com.mrsnowman.blankcloud.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

private fun hsv(h: Float, s: Float, v: Float) = Color(android.graphics.Color.HSVToColor(floatArrayOf(h, s, v)))
private fun hexOf(c: Color): String = "#%06X".format(android.graphics.Color.rgb((c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt()) and 0xFFFFFF)

/** Follows the finger from the first touch: a tap and a drag both set the value. */
private fun Modifier.track(onAt: (Offset, w: Float, h: Float) -> Unit) = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown()
        down.consume()
        onAt(down.position, size.width.toFloat(), size.height.toFloat())
        while (true) {
            val e = awaitPointerEvent()
            val c = e.changes.firstOrNull() ?: break
            if (!c.pressed) break
            if (c.positionChange() != Offset.Zero) { c.consume(); onAt(c.position, size.width.toFloat(), size.height.toFloat()) }
        }
    }
}

/** A color palette inside the app: the field of shades, the rainbow of hues, R / G / B, ready-made colors. */
@Composable
fun ColorDialog(initial: String, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val p = pal
    val start = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(runCatching { android.graphics.Color.parseColor(initial) }.getOrDefault(0xFF9F8CFF.toInt()), it) } }
    var h by remember { mutableFloatStateOf(start[0]) }
    var s by remember { mutableFloatStateOf(start[1]) }
    var v by remember { mutableFloatStateOf(start[2]) }
    val color = hsv(h, s, v)
    fun setRgb(c: Color) { val a = FloatArray(3); android.graphics.Color.colorToHSV(android.graphics.Color.rgb((c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt()), a); if (a[1] > 0.01f) h = a[0]; s = a[1]; v = a[2] }
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.clip(sty.shape).background(lerp(p.bg, p.deep, 0.8f)).padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                T(S("pick.title"), Modifier.weight(1f), color = p.a, size = 17.sp, bold = true, upper = true)
                Box(Modifier.size(30.dp).clip(CircleShape).background(color).border(1.dp, p.text.copy(alpha = 0.3f), CircleShape))
                Spacer(Modifier.width(10.dp))
                T(hexOf(color), color = p.text, size = 14.sp, bold = true)
            }
            Spacer(Modifier.height(14.dp))
            // shades of the hue: paler to the left, darker to the bottom
            Canvas(Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(12.dp)).track { o, w, hh -> s = (o.x / w).coerceIn(0f, 1f); v = (1f - o.y / hh).coerceIn(0f, 1f) }) {
                drawRect(Brush.horizontalGradient(listOf(Color.White, hsv(h, 1f, 1f))))
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                val c = Offset(s * size.width, (1f - v) * size.height)
                drawCircle(Color.Black.copy(alpha = 0.5f), 12.dp.toPx(), c, style = Stroke(4.dp.toPx()))
                drawCircle(Color.White, 12.dp.toPx(), c, style = Stroke(2.5.dp.toPx()))
            }
            Spacer(Modifier.height(14.dp))
            Canvas(Modifier.fillMaxWidth().height(26.dp).track { o, w, _ -> h = (o.x / w).coerceIn(0f, 1f) * 360f }) {
                val r = CornerRadius(size.height / 2)
                drawRoundRect(Brush.horizontalGradient(List(13) { hsv(it * 30f, 1f, 1f) }), cornerRadius = r)
                val x = (h / 360f) * size.width
                drawCircle(Color.White, size.height / 2 + 2.dp.toPx(), Offset(x.coerceIn(size.height / 2, size.width - size.height / 2), size.height / 2))
                drawCircle(hsv(h, 1f, 1f), size.height / 2 - 2.dp.toPx(), Offset(x.coerceIn(size.height / 2, size.width - size.height / 2), size.height / 2))
            }
            Spacer(Modifier.height(12.dp))
            // R, G, B one by one, for an exact color
            listOf("R" to Color(0xFFFF5A5A), "G" to Color(0xFF5ADB7A), "B" to Color(0xFF5A9BFF)).forEachIndexed { k, (name, ink) ->
                val cur = when (k) { 0 -> color.red; 1 -> color.green; else -> color.blue }
                Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    T(name, Modifier.width(18.dp), color = ink, size = 13.sp, bold = true)
                    Canvas(Modifier.weight(1f).height(22.dp).track { o, w, _ ->
                        val x = (o.x / w).coerceIn(0f, 1f)
                        setRgb(Color(if (k == 0) x else color.red, if (k == 1) x else color.green, if (k == 2) x else color.blue))
                    }) {
                        val y = size.height / 2
                        drawLine(p.dim.copy(alpha = 0.35f), Offset(0f, y), Offset(size.width, y), 4.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
                        drawLine(ink, Offset(0f, y), Offset(cur * size.width, y), 4.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
                        drawCircle(Color.White, 7.dp.toPx(), Offset(cur * size.width, y))
                    }
                    T((cur * 255).toInt().toString(), Modifier.width(38.dp), color = p.dim, size = 12.sp, align = androidx.compose.ui.text.style.TextAlign.End)
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf(0xFF9F8CFF, 0xFF7CC4FF, 0xFF5EEAD4, 0xFF86EFAC, 0xFFFDE047, 0xFFFB923C, 0xFFF87171, 0xFFF472B6).forEach { c ->
                    Box(Modifier.size(28.dp).clip(CircleShape).background(Color(c)).clickable { setRgb(Color(c)) })
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigButton(S("cancel"), Modifier.weight(1f), onClick = onDismiss)
                BigButton(S("ok"), Modifier.weight(1f), primary = true) { onPick(hexOf(color)) }
            }
        }
    }
}
