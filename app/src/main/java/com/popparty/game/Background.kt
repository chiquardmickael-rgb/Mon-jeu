package com.popparty.game

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.cos
import kotlin.math.sin

/** Fond animé en dégradé + décor propre à chaque monde. */
class Background(val world: Int) {
    private val n = 60
    private val rnd = java.util.Random(world * 7919L + 13L)
    private val px = FloatArray(n) { rnd.nextFloat() }
    private val py = FloatArray(n) { rnd.nextFloat() }
    private val ps = FloatArray(n) { rnd.nextFloat() }
    private val pp = FloatArray(n) { rnd.nextFloat() * 6.283f }
    private var t = 0f

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val m = Matrix()
    private val glows = HashMap<Int, RadialGradient>()
    private var lastTop = 0
    private var lastBottom = 0
    private var lastH = 0f
    private var grad: LinearGradient? = null

    private val tops = arrayOf(
        intArrayOf(Color.rgb(255, 111, 216), Color.rgb(184, 107, 255)),
        intArrayOf(Color.rgb(63, 230, 255), Color.rgb(47, 184, 255)),
        intArrayOf(Color.rgb(198, 255, 94), Color.rgb(125, 240, 120)),
        intArrayOf(Color.rgb(42, 15, 107), Color.rgb(68, 16, 122))
    )
    private val bottoms = arrayOf(
        intArrayOf(Color.rgb(255, 211, 110), Color.rgb(255, 154, 139)),
        intArrayOf(Color.rgb(0, 71, 179), Color.rgb(26, 45, 158)),
        intArrayOf(Color.rgb(14, 124, 74), Color.rgb(17, 96, 63)),
        intArrayOf(Color.rgb(7, 3, 33), Color.rgb(11, 8, 56))
    )

    fun update(dt: Float) {
        t += dt
    }

    private fun glowAt(c: Canvas, x: Float, y: Float, r: Float, color: Int, alpha: Int) {
        val g = glows.getOrPut(color) {
            RadialGradient(0f, 0f, 1f, intArrayOf(color, Gfx.alpha(color, 0)), null, Shader.TileMode.CLAMP)
        }
        m.setScale(r, r)
        m.postTranslate(x, y)
        g.setLocalMatrix(m)
        glowPaint.shader = g
        glowPaint.alpha = alpha.coerceIn(0, 255)
        c.drawCircle(x, y, r, glowPaint)
    }

    /** slow : 0..1, teinte bleutée quand le ralenti est actif. */
    fun draw(c: Canvas, w: Float, h: Float, slow: Float = 0f) {
        val k = (sin(t * 0.35f) + 1f) * 0.5f
        var top = Gfx.lerpColor(tops[world][0], tops[world][1], k)
        var bottom = Gfx.lerpColor(bottoms[world][0], bottoms[world][1], k)
        if (slow > 0f) {
            top = Gfx.lerpColor(top, Color.rgb(120, 200, 255), slow * 0.45f)
            bottom = Gfx.lerpColor(bottom, Color.rgb(40, 60, 160), slow * 0.45f)
        }
        if (grad == null || top != lastTop || bottom != lastBottom || h != lastH) {
            grad = LinearGradient(0f, 0f, 0f, h, top, bottom, Shader.TileMode.CLAMP)
            lastTop = top
            lastBottom = bottom
            lastH = h
        }
        paint.shader = grad
        paint.alpha = 255
        c.drawRect(0f, 0f, w, h, paint)
        paint.shader = null
        when (world) {
            0 -> drawCandy(c, w, h)
            1 -> drawOcean(c, w, h)
            2 -> drawJungle(c, w, h)
            else -> drawSpace(c, w, h)
        }
    }

    // ---------------- Monde 1 : Bonbons ----------------

    private fun drawCandy(c: Canvas, w: Float, h: Float) {
        // sucettes en arrière-plan
        for (i in 0 until 6) {
            val x = px[i] * w
            val y = (py[i] * (h + 400f) - t * (20f + ps[i] * 25f)).mod(h + 400f) - 200f
            val r = 60f + ps[i] * 70f
            c.save()
            c.translate(x, y)
            c.rotate(t * 20f * (if (i % 2 == 0) 1f else -1f) + pp[i] * 57f)
            paint.color = Gfx.alpha(Color.WHITE, 70)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = r * 0.12f
            c.drawLine(0f, r, 0f, r * 2.4f, paint)
            paint.style = Paint.Style.FILL
            paint.color = Gfx.alpha(Worlds.palettes[0][i % 5], 90)
            c.drawCircle(0f, 0f, r, paint)
            paint.style = Paint.Style.STROKE
            paint.color = Gfx.alpha(Color.WHITE, 110)
            paint.strokeWidth = r * 0.14f
            Gfx.rect.set(-r * 0.66f, -r * 0.66f, r * 0.66f, r * 0.66f)
            c.drawArc(Gfx.rect, 0f, 270f, false, paint)
            Gfx.rect.set(-r * 0.33f, -r * 0.33f, r * 0.33f, r * 0.33f)
            c.drawArc(Gfx.rect, 90f, 270f, false, paint)
            paint.style = Paint.Style.FILL
            c.restore()
        }
        // vermicelles
        for (i in 10 until 40) {
            val x = px[i] * w + sin(t + pp[i]) * 20f
            val y = (py[i] * h + t * (30f + ps[i] * 40f)).mod(h)
            c.save()
            c.translate(x, y)
            c.rotate(pp[i] * 57f + t * 40f)
            paint.color = Gfx.alpha(Effects.CONFETTI_COLORS[i % Effects.CONFETTI_COLORS.size], 150)
            Gfx.rect.set(-14f, -5f, 14f, 5f)
            c.drawRoundRect(Gfx.rect, 5f, 5f, paint)
            c.restore()
        }
        // nuages
        for (i in 0 until 7) {
            val span = w + 500f
            val x = (px[i + 40] * span + t * (18f + ps[i + 40] * 30f)).mod(span) - 250f
            val y = py[i + 40] * h * 0.9f
            cloud(c, x, y, 70f + ps[i + 40] * 80f, 200)
        }
    }

    private fun cloud(c: Canvas, x: Float, y: Float, s: Float, a: Int) {
        paint.color = Gfx.alpha(Color.WHITE, a)
        c.drawCircle(x - s * 0.9f, y + s * 0.15f, s * 0.6f, paint)
        c.drawCircle(x, y - s * 0.2f, s * 0.85f, paint)
        c.drawCircle(x + s * 0.85f, y + s * 0.1f, s * 0.65f, paint)
        Gfx.rect.set(x - s * 1.4f, y, x + s * 1.4f, y + s * 0.7f)
        c.drawRoundRect(Gfx.rect, s * 0.35f, s * 0.35f, paint)
    }

    // ---------------- Monde 2 : Océan ----------------

    private fun drawOcean(c: Canvas, w: Float, h: Float) {
        // rayons de lumière
        for (i in 0 until 5) {
            val x = px[i] * w + sin(t * 0.4f + pp[i]) * 60f
            paint.color = Gfx.alpha(Color.WHITE, 28)
            Gfx.path.reset()
            Gfx.path.moveTo(x - 40f, 0f)
            Gfx.path.lineTo(x + 60f, 0f)
            Gfx.path.lineTo(x + 260f + ps[i] * 120f, h * 0.85f)
            Gfx.path.lineTo(x - 60f + ps[i] * 60f, h * 0.85f)
            Gfx.path.close()
            c.drawPath(Gfx.path, paint)
        }
        // poissons
        for (i in 0 until 6) {
            val dir = if (i % 2 == 0) 1f else -1f
            val span = w + 400f
            val pos = (px[i + 5] * span + t * (40f + ps[i + 5] * 60f)).mod(span) - 200f
            val x = if (dir > 0) pos else w - pos
            val y = h * (0.2f + py[i + 5] * 0.6f) + sin(t * 1.5f + pp[i]) * 20f
            val s = 30f + ps[i + 5] * 40f
            c.save()
            c.translate(x, y)
            c.scale(dir, 1f)
            paint.color = Gfx.alpha(Color.rgb(10, 50, 140), 110)
            Gfx.rect.set(-s, -s * 0.5f, s, s * 0.5f)
            c.drawOval(Gfx.rect, paint)
            Gfx.path.reset()
            Gfx.path.moveTo(-s * 0.8f, 0f)
            Gfx.path.lineTo(-s * 1.6f, -s * 0.5f + sin(t * 8f + i) * s * 0.1f)
            Gfx.path.lineTo(-s * 1.6f, s * 0.5f + sin(t * 8f + i) * s * 0.1f)
            Gfx.path.close()
            c.drawPath(Gfx.path, paint)
            c.restore()
        }
        // petites bulles montantes
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 4f
        for (i in 15 until 45) {
            val x = px[i] * w + sin(t * 2f + pp[i]) * 15f
            val y = h + 40f - (py[i] * (h + 80f) + t * (60f + ps[i] * 90f)).mod(h + 80f)
            paint.color = Gfx.alpha(Color.WHITE, 110)
            c.drawCircle(x, y, 6f + ps[i] * 14f, paint)
        }
        // algues
        paint.strokeWidth = 26f
        for (i in 0 until 7) {
            val bx = (i + 0.5f) / 7f * w + (px[i + 45] - 0.5f) * 80f
            val hh = 180f + ps[i + 45] * 260f
            paint.color = if (i % 2 == 0) Color.rgb(20, 160, 110) else Color.rgb(30, 120, 140)
            Gfx.path.reset()
            Gfx.path.moveTo(bx, h + 20f)
            val sw = sin(t * 1.3f + pp[i + 45]) * 40f
            Gfx.path.cubicTo(bx + sw, h - hh * 0.35f, bx - sw, h - hh * 0.7f, bx + sw * 1.4f, h - hh)
            c.drawPath(Gfx.path, paint)
        }
        paint.style = Paint.Style.FILL
    }

    // ---------------- Monde 3 : Jungle ----------------

    private fun drawJungle(c: Canvas, w: Float, h: Float) {
        glowAt(c, w * 0.8f, h * 0.08f, 420f, Color.rgb(255, 250, 160), 200)
        // lianes
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 14f
        for (i in 0 until 5) {
            val x = px[i] * w
            val len = h * (0.25f + ps[i] * 0.35f)
            val sw = sin(t * 0.9f + pp[i]) * 30f
            paint.color = Color.rgb(30, 110, 50)
            Gfx.path.reset()
            Gfx.path.moveTo(x, -10f)
            Gfx.path.quadTo(x + sw * 2f, len * 0.5f, x + sw, len)
            c.drawPath(Gfx.path, paint)
            paint.style = Paint.Style.FILL
            paint.color = Color.rgb(60, 170, 70)
            for (j in 1..4) {
                val k = j / 5f
                val lx = x + sw * 2f * k * (1f - k) * 2f + sw * k * k
                val ly = len * k
                c.save()
                c.translate(lx, ly)
                c.rotate(if (j % 2 == 0) 40f else -40f)
                Gfx.rect.set(0f, -12f, 50f, 12f)
                c.drawOval(Gfx.rect, paint)
                c.restore()
            }
            paint.style = Paint.Style.STROKE
        }
        paint.style = Paint.Style.FILL
        // grandes feuilles sur les bords
        for (i in 0 until 6) {
            val left = i % 2 == 0
            val y = h * (0.15f + i * 0.15f)
            val x = if (left) -30f else w + 30f
            val s = 170f + ps[i + 5] * 90f
            c.save()
            c.translate(x, y)
            c.rotate((if (left) -20f else 200f) + sin(t * 1.1f + pp[i + 5]) * 8f)
            leaf(c, s, if (i % 3 == 0) Color.rgb(20, 110, 55) else Color.rgb(35, 140, 65))
            c.restore()
        }
        // lucioles
        for (i in 20 until 42) {
            val x = px[i] * w + sin(t * 0.7f + pp[i]) * 60f
            val y = py[i] * h + cos(t * 0.5f + pp[i]) * 50f
            val a = (0.5f + 0.5f * sin(t * 3f + pp[i] * 3f))
            glowAt(c, x, y, 26f, Color.rgb(255, 255, 120), (200 * a).toInt())
            paint.color = Gfx.alpha(Color.rgb(255, 255, 200), (255 * a).toInt())
            c.drawCircle(x, y, 5f, paint)
        }
    }

    private fun leaf(c: Canvas, s: Float, color: Int) {
        paint.color = Gfx.alpha(color, 230)
        Gfx.path.reset()
        Gfx.path.moveTo(0f, 0f)
        Gfx.path.quadTo(s * 0.5f, -s * 0.45f, s * 1.2f, 0f)
        Gfx.path.quadTo(s * 0.5f, s * 0.45f, 0f, 0f)
        c.drawPath(Gfx.path, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 5f
        paint.color = Gfx.alpha(Color.rgb(160, 230, 120), 160)
        c.drawLine(s * 0.05f, 0f, s * 1.1f, 0f, paint)
        paint.style = Paint.Style.FILL
    }

    // ---------------- Monde 4 : Espace ----------------

    private fun drawSpace(c: Canvas, w: Float, h: Float) {
        // nébuleuses
        glowAt(c, w * 0.25f + sin(t * 0.1f) * 80f, h * 0.3f, 520f, Color.rgb(255, 60, 200), 90)
        glowAt(c, w * 0.8f, h * 0.65f + cos(t * 0.12f) * 80f, 600f, Color.rgb(60, 200, 255), 80)
        glowAt(c, w * 0.4f, h * 0.9f, 420f, Color.rgb(150, 80, 255), 90)
        // étoiles sur 3 plans
        for (i in 0 until 54) {
            val layer = i % 3
            val speed = 12f + layer * 22f
            val x = px[i] * w
            val y = (py[i] * h + t * speed).mod(h)
            val tw = 0.55f + 0.45f * sin(t * (2f + ps[i] * 3f) + pp[i])
            val r = 2.5f + layer * 1.8f
            paint.color = Gfx.alpha(Color.WHITE, (255 * tw).toInt())
            c.drawCircle(x, y, r, paint)
            if (layer == 2 && i % 4 == 0) {
                Gfx.star(c, x, y, r * 3.2f * tw, Gfx.alpha(Color.WHITE, (200 * tw).toInt()), null)
            }
        }
        // planète
        val plx = w * 0.82f
        val ply = h * 0.2f + sin(t * 0.3f) * 15f
        paint.color = Color.rgb(255, 120, 80)
        c.drawCircle(plx, ply, 110f, paint)
        paint.color = Color.rgb(255, 170, 90)
        c.drawCircle(plx - 20f, ply - 25f, 80f, paint)
        paint.color = Gfx.alpha(Color.WHITE, 60)
        c.drawCircle(plx - 45f, ply - 45f, 30f, paint)
        c.save()
        c.rotate(-18f, plx, ply)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 16f
        paint.color = Gfx.alpha(Color.rgb(255, 230, 160), 200)
        Gfx.rect.set(plx - 200f, ply - 38f, plx + 200f, ply + 38f)
        c.drawOval(Gfx.rect, paint)
        paint.style = Paint.Style.FILL
        c.restore()
        // étoile filante
        val cycle = (t % 5f) / 5f
        if (cycle < 0.25f) {
            val k = cycle / 0.25f
            val sx = w * (0.9f - k * 0.9f)
            val sy = h * (0.05f + k * 0.35f)
            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeWidth = 6f
            paint.color = Gfx.alpha(Color.WHITE, (230 * (1f - k)).toInt())
            c.drawLine(sx, sy, sx + 180f, sy - 70f, paint)
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            c.drawCircle(sx, sy, 7f, paint)
        }
    }
}
