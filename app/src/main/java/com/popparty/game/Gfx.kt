package com.popparty.game

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Pinceaux partagés et fonctions de dessin (utilisés uniquement par le thread de jeu). */
object Gfx {
    const val ICON_NONE = 0
    const val ICON_PAUSE = 1
    const val ICON_PLAY = 2
    const val ICON_MUSIC = 3
    const val ICON_SOUND = 4
    const val ICON_LEFT = 5
    const val ICON_RIGHT = 6
    const val ICON_MAP = 7
    const val ICON_RESTART = 8
    const val ICON_NEXT = 9

    val OUTLINE: Int = Color.rgb(58, 22, 84)

    private val font: Typeface = Typeface.create("sans-serif-black", Typeface.BOLD)

    val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = font
        textAlign = Paint.Align.CENTER
    }
    private val textOutline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = font
        textAlign = Paint.Align.CENTER
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
    }
    val path = Path()
    val rect = RectF()

    // ---------------- Couleurs ----------------

    fun lerpColor(a: Int, b: Int, t: Float): Int {
        val k = t.coerceIn(0f, 1f)
        val ia = 1f - k
        return Color.argb(
            (Color.alpha(a) * ia + Color.alpha(b) * k).toInt(),
            (Color.red(a) * ia + Color.red(b) * k).toInt(),
            (Color.green(a) * ia + Color.green(b) * k).toInt(),
            (Color.blue(a) * ia + Color.blue(b) * k).toInt()
        )
    }

    fun lighten(c: Int, t: Float): Int = lerpColor(c, 0x00FFFFFF or (c and 0xFF000000.toInt()), t)
    fun darken(c: Int, t: Float): Int = lerpColor(c, c and 0xFF000000.toInt(), t)
    fun alpha(c: Int, a: Int): Int = (c and 0x00FFFFFF) or (a.coerceIn(0, 255) shl 24)

    fun rainbow(t: Float): Int = Color.HSVToColor(floatArrayOf(((t % 1f + 1f) % 1f) * 360f, 0.85f, 1f))

    fun fmt(n: Int): String {
        val s = kotlin.math.abs(n).toString()
        val sb = StringBuilder()
        for (i in s.indices) {
            if (i > 0 && (s.length - i) % 3 == 0) sb.append(' ')
            sb.append(s[i])
        }
        return if (n < 0) "-$sb" else sb.toString()
    }

    // ---------------- Texte ----------------

    /** Texte cartoon avec contour et petite ombre. y = centre vertical. */
    fun text(
        c: Canvas, s: String, x: Float, y: Float, size: Float, color: Int,
        outline: Int = OUTLINE, align: Paint.Align = Paint.Align.CENTER,
        alpha: Int = 255, outlineScale: Float = 0.2f
    ) {
        textPaint.textSize = size
        textPaint.textAlign = align
        textPaint.shader = null
        val by = y + size * 0.36f
        if (outlineScale > 0f) {
            textOutline.textSize = size
            textOutline.textAlign = align
            textOutline.strokeWidth = size * outlineScale
            textOutline.color = outline
            textOutline.alpha = Color.alpha(outline) * alpha / 255
            c.drawText(s, x, by + size * 0.07f, textOutline)
            c.drawText(s, x, by, textOutline)
        }
        textPaint.color = color
        textPaint.alpha = Color.alpha(color) * alpha / 255
        c.drawText(s, x, by, textPaint)
    }

    fun textWidth(s: String, size: Float): Float {
        textPaint.textSize = size
        return textPaint.measureText(s)
    }

    // ---------------- Formes ----------------

    fun starPath(cx: Float, cy: Float, r: Float, inner: Float = 0.48f, rot: Float = 0f): Path {
        path.reset()
        for (i in 0 until 10) {
            val a = -PI / 2 + i * PI / 5 + rot
            val rr = if (i % 2 == 0) r else r * inner
            val x = cx + (cos(a) * rr).toFloat()
            val y = cy + (sin(a) * rr).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return path
    }

    fun star(c: Canvas, cx: Float, cy: Float, r: Float, color: Int, outline: Int? = OUTLINE, rot: Float = 0f, alpha: Int = 255) {
        starPath(cx, cy, r, 0.48f, rot)
        if (outline != null) {
            stroke.color = outline
            stroke.alpha = Color.alpha(outline) * alpha / 255
            stroke.strokeWidth = r * 0.22f
            c.drawPath(path, stroke)
        }
        fill.shader = null
        fill.color = color
        fill.alpha = Color.alpha(color) * alpha / 255
        c.drawPath(path, fill)
        if (outline != null && r > 20f) {
            // reflet
            fill.color = Color.WHITE
            fill.alpha = 110 * alpha / 255
            c.drawCircle(cx - r * 0.16f, cy - r * 0.22f, r * 0.16f, fill)
        }
    }

    fun heartPath(cx: Float, cy: Float, s: Float): Path {
        path.reset()
        path.moveTo(cx, cy + s * 0.85f)
        path.cubicTo(cx - s * 1.35f, cy + s * 0.05f, cx - s * 0.85f, cy - s * 1.0f, cx, cy - s * 0.38f)
        path.cubicTo(cx + s * 0.85f, cy - s * 1.0f, cx + s * 1.35f, cy + s * 0.05f, cx, cy + s * 0.85f)
        path.close()
        return path
    }

    fun heart(c: Canvas, cx: Float, cy: Float, s: Float, color: Int, outline: Int? = OUTLINE, alpha: Int = 255) {
        heartPath(cx, cy, s)
        if (outline != null) {
            stroke.color = outline
            stroke.alpha = Color.alpha(outline) * alpha / 255
            stroke.strokeWidth = s * 0.22f
            c.drawPath(path, stroke)
        }
        fill.shader = null
        fill.color = color
        fill.alpha = Color.alpha(color) * alpha / 255
        c.drawPath(path, fill)
        fill.color = Color.WHITE
        fill.alpha = 120 * alpha / 255
        c.drawCircle(cx - s * 0.42f, cy - s * 0.3f, s * 0.17f, fill)
    }

    fun roundRect(c: Canvas, l: Float, t: Float, r: Float, b: Float, radius: Float, color: Int) {
        rect.set(l, t, r, b)
        fill.shader = null
        fill.color = color
        c.drawRoundRect(rect, radius, radius, fill)
    }

    fun roundRectStroke(c: Canvas, l: Float, t: Float, r: Float, b: Float, radius: Float, color: Int, width: Float) {
        rect.set(l, t, r, b)
        stroke.color = color
        stroke.strokeWidth = width
        c.drawRoundRect(rect, radius, radius, stroke)
    }

    /** Panneau arrondi « bonbon » avec ombre et bordure. */
    fun panel(c: Canvas, l: Float, t: Float, r: Float, b: Float, color: Int, border: Int) {
        roundRect(c, l, t + 16f, r, b + 16f, 60f, alpha(Color.BLACK, 70))
        roundRect(c, l, t, r, b, 60f, border)
        roundRect(c, l + 14f, t + 14f, r - 14f, b - 14f, 48f, color)
        roundRect(c, l + 34f, t + 26f, r - 34f, t + 70f, 22f, alpha(Color.WHITE, 90))
    }

    fun lock(c: Canvas, cx: Float, cy: Float, s: Float, color: Int = Color.rgb(255, 214, 90)) {
        stroke.color = OUTLINE
        stroke.strokeWidth = s * 0.34f
        rect.set(cx - s * 0.42f, cy - s * 0.95f, cx + s * 0.42f, cy - s * 0.1f)
        c.drawArc(rect, 180f, 180f, false, stroke)
        c.drawLine(cx - s * 0.42f, cy - s * 0.52f, cx - s * 0.42f, cy - s * 0.1f, stroke)
        c.drawLine(cx + s * 0.42f, cy - s * 0.52f, cx + s * 0.42f, cy - s * 0.1f, stroke)
        stroke.color = Color.rgb(200, 200, 215)
        stroke.strokeWidth = s * 0.16f
        c.drawArc(rect, 180f, 180f, false, stroke)
        c.drawLine(cx - s * 0.42f, cy - s * 0.52f, cx - s * 0.42f, cy - s * 0.1f, stroke)
        c.drawLine(cx + s * 0.42f, cy - s * 0.52f, cx + s * 0.42f, cy - s * 0.1f, stroke)
        roundRect(c, cx - s * 0.7f, cy - s * 0.25f, cx + s * 0.7f, cy + s * 0.75f, s * 0.2f, OUTLINE)
        roundRect(c, cx - s * 0.6f, cy - s * 0.15f, cx + s * 0.6f, cy + s * 0.65f, s * 0.14f, color)
        fill.color = OUTLINE
        c.drawCircle(cx, cy + s * 0.15f, s * 0.13f, fill)
        c.drawRect(cx - s * 0.05f, cy + s * 0.15f, cx + s * 0.05f, cy + s * 0.45f, fill)
    }

    // ---------------- Icônes ----------------

    fun icon(c: Canvas, type: Int, cx: Float, cy: Float, s: Float, color: Int, off: Boolean = false) {
        fill.shader = null
        fill.color = color
        stroke.color = color
        stroke.strokeWidth = s * 0.22f
        when (type) {
            ICON_PAUSE -> {
                roundRect(c, cx - s * 0.5f, cy - s * 0.6f, cx - s * 0.14f, cy + s * 0.6f, s * 0.12f, color)
                roundRect(c, cx + s * 0.14f, cy - s * 0.6f, cx + s * 0.5f, cy + s * 0.6f, s * 0.12f, color)
            }
            ICON_PLAY, ICON_NEXT -> {
                path.reset()
                val ox = if (type == ICON_NEXT) -s * 0.15f else s * 0.08f
                path.moveTo(cx - s * 0.42f + ox, cy - s * 0.6f)
                path.lineTo(cx + s * 0.55f + ox, cy)
                path.lineTo(cx - s * 0.42f + ox, cy + s * 0.6f)
                path.close()
                stroke.strokeWidth = s * 0.16f
                c.drawPath(path, fill)
                c.drawPath(path, stroke)
                if (type == ICON_NEXT) {
                    roundRect(c, cx + s * 0.45f, cy - s * 0.6f, cx + s * 0.68f, cy + s * 0.6f, s * 0.08f, color)
                }
            }
            ICON_MUSIC -> {
                c.drawCircle(cx - s * 0.38f, cy + s * 0.42f, s * 0.24f, fill)
                c.drawCircle(cx + s * 0.38f, cy + s * 0.3f, s * 0.24f, fill)
                stroke.strokeWidth = s * 0.13f
                c.drawLine(cx - s * 0.18f, cy + s * 0.42f, cx - s * 0.18f, cy - s * 0.5f, stroke)
                c.drawLine(cx + s * 0.58f, cy + s * 0.3f, cx + s * 0.58f, cy - s * 0.62f, stroke)
                stroke.strokeWidth = s * 0.22f
                c.drawLine(cx - s * 0.18f, cy - s * 0.5f, cx + s * 0.58f, cy - s * 0.62f, stroke)
            }
            ICON_SOUND -> {
                path.reset()
                path.moveTo(cx - s * 0.65f, cy - s * 0.22f)
                path.lineTo(cx - s * 0.35f, cy - s * 0.22f)
                path.lineTo(cx + s * 0.05f, cy - s * 0.6f)
                path.lineTo(cx + s * 0.05f, cy + s * 0.6f)
                path.lineTo(cx - s * 0.35f, cy + s * 0.22f)
                path.lineTo(cx - s * 0.65f, cy + s * 0.22f)
                path.close()
                c.drawPath(path, fill)
                stroke.strokeWidth = s * 0.12f
                rect.set(cx - s * 0.15f, cy - s * 0.35f, cx + s * 0.45f, cy + s * 0.35f)
                c.drawArc(rect, -50f, 100f, false, stroke)
                rect.set(cx - s * 0.2f, cy - s * 0.6f, cx + s * 0.7f, cy + s * 0.6f)
                c.drawArc(rect, -50f, 100f, false, stroke)
            }
            ICON_LEFT, ICON_RIGHT -> {
                val d = if (type == ICON_LEFT) 1f else -1f
                stroke.strokeWidth = s * 0.3f
                c.drawLine(cx + d * s * 0.25f, cy - s * 0.5f, cx - d * s * 0.3f, cy, stroke)
                c.drawLine(cx - d * s * 0.3f, cy, cx + d * s * 0.25f, cy + s * 0.5f, stroke)
            }
            ICON_MAP -> {
                path.reset()
                path.moveTo(cx, cy - s * 0.65f)
                path.lineTo(cx + s * 0.7f, cy - s * 0.02f)
                path.lineTo(cx + s * 0.5f, cy - s * 0.02f)
                path.lineTo(cx + s * 0.5f, cy + s * 0.6f)
                path.lineTo(cx - s * 0.5f, cy + s * 0.6f)
                path.lineTo(cx - s * 0.5f, cy - s * 0.02f)
                path.lineTo(cx - s * 0.7f, cy - s * 0.02f)
                path.close()
                stroke.strokeWidth = s * 0.1f
                c.drawPath(path, fill)
                c.drawPath(path, stroke)
            }
            ICON_RESTART -> {
                stroke.strokeWidth = s * 0.22f
                rect.set(cx - s * 0.5f, cy - s * 0.5f, cx + s * 0.5f, cy + s * 0.5f)
                c.drawArc(rect, -60f, 290f, false, stroke)
                path.reset()
                val ax = cx + s * 0.25f
                val ay = cy - s * 0.43f
                path.moveTo(ax + s * 0.35f, ay - s * 0.05f)
                path.lineTo(ax - s * 0.05f, ay - s * 0.38f)
                path.lineTo(ax - s * 0.1f, ay + s * 0.25f)
                path.close()
                c.drawPath(path, fill)
            }
        }
        if (off) {
            stroke.color = OUTLINE
            stroke.strokeWidth = s * 0.34f
            c.drawLine(cx - s * 0.7f, cy - s * 0.7f, cx + s * 0.7f, cy + s * 0.7f, stroke)
            stroke.color = Color.rgb(255, 70, 90)
            stroke.strokeWidth = s * 0.18f
            c.drawLine(cx - s * 0.7f, cy - s * 0.7f, cx + s * 0.7f, cy + s * 0.7f, stroke)
        }
    }
}

/** Courbes d'animation. */
object Ease {
    fun backOut(t: Float): Float {
        val x = t.coerceIn(0f, 1f) - 1f
        val s = 2.2f
        return x * x * ((s + 1f) * x + s) + 1f
    }

    fun smooth(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }

    fun elasticOut(t: Float): Float {
        if (t <= 0f) return 0f
        if (t >= 1f) return 1f
        return (Math.pow(2.0, -10.0 * t) * sin((t * 10f - 0.75f) * (2f * PI.toFloat() / 3f)) + 1.0).toFloat()
    }
}
