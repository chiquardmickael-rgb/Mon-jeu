package com.popparty.game

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.SweepGradient
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

object BubbleType {
    const val NORMAL = 0
    const val BOMB = 1
    const val STAR = 2
    const val RAINBOW = 3
    const val HEART = 4
    const val CANDY = 5   // monde Bonbons : 2 tapes
    const val FISH = 6    // monde Océan : zigzag
    const val SEED = 7    // monde Jungle : se divise
    const val UFO = 8     // monde Espace : téléportation
}

/** Une bulle qui monte à l'écran. */
class Bubble(
    val type: Int,
    var x: Float,
    var y: Float,
    val r: Float,
    val colorIndex: Int,
    val color: Int,
    var speed: Float
) {
    var baseX = x
    var age = 0f
    val phase = Random.nextFloat() * 6.283f
    var appear = 0f
    var hp = if (type == BubbleType.CANDY) 2 else 1
    var hitFlash = 0f
    var amp = if (type == BubbleType.FISH) 130f else 16f
    var freq = if (type == BubbleType.FISH) 3.0f else 1.7f
    var teleTimer = 1.3f + Random.nextFloat() * 0.8f
    var teleported = false
    var oldX = 0f
    var oldY = 0f
    var driftVx = 0f

    val isColored: Boolean
        get() = type == BubbleType.NORMAL || type >= BubbleType.CANDY

    val isBonus: Boolean
        get() = type == BubbleType.STAR || type == BubbleType.RAINBOW || type == BubbleType.HEART

    fun update(dt: Float, w: Float) {
        age += dt
        appear = (appear + dt * 5f).coerceAtMost(1f)
        y -= speed * dt
        if (driftVx != 0f) {
            baseX += driftVx * dt
            driftVx *= (1f - dt * 3f).coerceAtLeast(0f)
            if (kotlin.math.abs(driftVx) < 2f) driftVx = 0f
        }
        val minX = r + amp + 8f
        val maxX = w - r - amp - 8f
        if (minX < maxX) baseX = baseX.coerceIn(minX, maxX)
        x = baseX + sin(age * freq + phase) * amp
        if (hitFlash > 0f) hitFlash -= dt * 4f
        teleported = false
        if (type == BubbleType.UFO) {
            teleTimer -= dt
            if (teleTimer <= 0f) {
                oldX = x
                oldY = y
                baseX = r + amp + 8f + Random.nextFloat() * (w - 2f * (r + amp + 8f))
                y += (Random.nextFloat() - 0.4f) * 260f
                x = baseX + sin(age * freq + phase) * amp
                teleTimer = 1.4f + Random.nextFloat() * 0.9f
                teleported = true
                appear = 0.3f
            }
        }
    }
}

/** Dessin des bulles, entièrement en code. */
object BubbleArt {
    private val shaders = HashMap<Int, RadialGradient>()
    private val m = Matrix()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rainbow = SweepGradient(
        0f, 0f,
        intArrayOf(
            Color.rgb(255, 60, 60), Color.rgb(255, 180, 40), Color.rgb(255, 245, 60),
            Color.rgb(70, 230, 90), Color.rgb(40, 180, 255), Color.rgb(170, 80, 255),
            Color.rgb(255, 60, 60)
        ), null
    )
    private val bombShader = RadialGradient(
        -0.35f, -0.4f, 1.45f,
        intArrayOf(Color.rgb(140, 130, 170), Color.rgb(52, 46, 74), Color.rgb(16, 12, 28)),
        floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP
    )

    private fun shaderFor(color: Int): RadialGradient = shaders.getOrPut(color) {
        RadialGradient(
            -0.35f, -0.4f, 1.45f,
            intArrayOf(Gfx.lighten(color, 0.65f), color, Gfx.darken(color, 0.32f)),
            floatArrayOf(0f, 0.48f, 1f), Shader.TileMode.CLAMP
        )
    }

    /** Sphère brillante centrée en (0,0). */
    fun sphere(c: Canvas, r: Float, color: Int, alpha: Int = 255) {
        val sh = shaderFor(color)
        m.setScale(r, r)
        sh.setLocalMatrix(m)
        p.shader = sh
        p.alpha = alpha
        c.drawCircle(0f, 0f, r, p)
        p.shader = null
    }

    private fun gloss(c: Canvas, r: Float, alpha: Int = 255) {
        val f = Gfx.fill
        f.shader = null
        f.color = Color.WHITE
        f.alpha = 175 * alpha / 255
        c.save()
        c.rotate(-35f, -r * 0.38f, -r * 0.45f)
        Gfx.rect.set(-r * 0.7f, -r * 0.62f, -r * 0.06f, -r * 0.28f)
        c.drawOval(Gfx.rect, f)
        c.restore()
        f.alpha = 220 * alpha / 255
        c.drawCircle(r * 0.42f, r * 0.42f, r * 0.08f, f)
    }

    private fun rim(c: Canvas, r: Float, color: Int, width: Float = 0.07f, alpha: Int = 255) {
        val s = Gfx.stroke
        s.color = Gfx.darken(color, 0.5f)
        s.alpha = 200 * alpha / 255
        s.strokeWidth = r * width
        c.drawCircle(0f, 0f, r - r * width * 0.5f, s)
    }

    fun draw(c: Canvas, b: Bubble, time: Float) {
        val a = Ease.backOut(b.appear)
        if (a <= 0.01f) return
        val wob = sin(b.age * 5f + b.phase) * 0.045f
        var alpha = 255
        if (b.type == BubbleType.UFO && b.teleTimer < 0.4f) {
            alpha = if (((b.teleTimer * 20f).toInt() % 2) == 0) 90 else 255
        }
        c.save()
        c.translate(b.x, b.y)
        c.scale(a * (1f + wob), a * (1f - wob))
        val r = b.r
        when (b.type) {
            BubbleType.BOMB -> drawBomb(c, r, time, b)
            BubbleType.STAR -> {
                sphere(c, r, Color.rgb(255, 200, 30))
                Gfx.star(c, 0f, r * 0.04f, r * 0.58f, Color.rgb(255, 250, 190), Color.rgb(230, 120, 0), rot = time * 1.5f)
                gloss(c, r)
                rim(c, r, Color.rgb(255, 170, 0))
                sparkle(c, r, time)
            }
            BubbleType.RAINBOW -> {
                sphere(c, r, Color.rgb(250, 250, 255))
                m.setRotate(time * 120f)
                rainbow.setLocalMatrix(m)
                p.shader = rainbow
                p.alpha = 200
                c.drawCircle(0f, 0f, r * 0.92f, p)
                p.shader = null
                Gfx.fill.color = Gfx.alpha(Color.WHITE, 150)
                c.drawCircle(0f, 0f, r * 0.35f, Gfx.fill)
                gloss(c, r)
                rim(c, r, Color.rgb(180, 120, 255))
                sparkle(c, r, time)
            }
            BubbleType.HEART -> {
                sphere(c, r, Color.rgb(255, 120, 180))
                val beat = 1f + 0.08f * sin(time * 9f)
                Gfx.heart(c, 0f, r * 0.05f, r * 0.5f * beat, Color.rgb(255, 30, 80), Color.WHITE)
                gloss(c, r)
                rim(c, r, Color.rgb(255, 80, 140))
            }
            BubbleType.CANDY -> drawCandy(c, r, b)
            BubbleType.FISH -> {
                sphere(c, r, b.color)
                val dir = if (cos(b.age * b.freq + b.phase) >= 0f) 1f else -1f
                c.save()
                c.scale(dir, 1f)
                val fc = Gfx.darken(b.color, 0.45f)
                Gfx.fill.color = fc
                Gfx.rect.set(-r * 0.42f, -r * 0.26f, r * 0.38f, r * 0.26f)
                c.drawOval(Gfx.rect, Gfx.fill)
                Gfx.path.reset()
                Gfx.path.moveTo(-r * 0.32f, 0f)
                Gfx.path.lineTo(-r * 0.7f, -r * 0.28f)
                Gfx.path.lineTo(-r * 0.7f, r * 0.28f)
                Gfx.path.close()
                c.drawPath(Gfx.path, Gfx.fill)
                Gfx.fill.color = Color.WHITE
                c.drawCircle(r * 0.18f, -r * 0.06f, r * 0.09f, Gfx.fill)
                Gfx.fill.color = Gfx.OUTLINE
                c.drawCircle(r * 0.21f, -r * 0.06f, r * 0.045f, Gfx.fill)
                c.restore()
                gloss(c, r)
                rim(c, r, b.color)
            }
            BubbleType.SEED -> {
                sphere(c, r, b.color)
                val dc = Gfx.darken(b.color, 0.4f)
                Gfx.fill.color = dc
                c.drawCircle(-r * 0.25f, r * 0.2f, r * 0.14f, Gfx.fill)
                c.drawCircle(r * 0.25f, r * 0.2f, r * 0.14f, Gfx.fill)
                c.drawCircle(0f, -r * 0.18f, r * 0.14f, Gfx.fill)
                gloss(c, r)
                rim(c, r, b.color)
                // pousse
                Gfx.stroke.color = Color.rgb(40, 140, 40)
                Gfx.stroke.strokeWidth = r * 0.1f
                c.drawLine(0f, -r * 0.92f, 0f, -r * 1.22f, Gfx.stroke)
                Gfx.fill.color = Color.rgb(90, 220, 70)
                c.save()
                c.rotate(-30f + sin(time * 4f) * 8f, 0f, -r * 1.18f)
                Gfx.rect.set(-r * 0.42f, -r * 1.3f, 0f, -r * 1.1f)
                c.drawOval(Gfx.rect, Gfx.fill)
                c.restore()
                c.save()
                c.rotate(30f - sin(time * 4f) * 8f, 0f, -r * 1.18f)
                Gfx.rect.set(0f, -r * 1.3f, r * 0.42f, -r * 1.1f)
                c.drawOval(Gfx.rect, Gfx.fill)
                c.restore()
            }
            BubbleType.UFO -> {
                sphere(c, r, b.color, alpha)
                Gfx.fill.color = Gfx.alpha(Color.WHITE, 180 * alpha / 255)
                Gfx.rect.set(-r * 0.35f, -r * 0.55f, r * 0.35f, -r * 0.05f)
                c.drawOval(Gfx.rect, Gfx.fill)
                gloss(c, r, alpha)
                c.save()
                c.rotate(-15f)
                Gfx.stroke.color = Gfx.alpha(Color.WHITE, 230 * alpha / 255)
                Gfx.stroke.strokeWidth = r * 0.12f
                Gfx.rect.set(-r * 1.38f, -r * 0.3f, r * 1.38f, r * 0.3f)
                c.drawOval(Gfx.rect, Gfx.stroke)
                Gfx.stroke.color = Gfx.alpha(Gfx.darken(b.color, 0.3f), 230 * alpha / 255)
                Gfx.stroke.strokeWidth = r * 0.05f
                c.drawOval(Gfx.rect, Gfx.stroke)
                c.restore()
                for (i in 0 until 3) {
                    val on = ((time * 6f).toInt() + i) % 3 == 0
                    Gfx.fill.color = if (on) Color.rgb(255, 255, 120) else Color.rgb(120, 255, 255)
                    Gfx.fill.alpha = alpha
                    c.drawCircle((i - 1) * r * 0.55f, r * 0.42f, r * 0.08f, Gfx.fill)
                }
            }
            else -> {
                sphere(c, r, b.color)
                gloss(c, r)
                rim(c, r, b.color)
            }
        }
        c.restore()
    }

    private fun drawCandy(c: Canvas, r: Float, b: Bubble) {
        sphere(c, r, b.color)
        c.save()
        Gfx.path.reset()
        Gfx.path.addCircle(0f, 0f, r * 0.9f, android.graphics.Path.Direction.CW)
        c.clipPath(Gfx.path)
        c.rotate(35f + b.age * 30f)
        Gfx.fill.color = Gfx.alpha(Color.WHITE, 140)
        var k = -r * 1.2f
        while (k < r * 1.2f) {
            c.drawRect(k, -r, k + r * 0.22f, r, Gfx.fill)
            k += r * 0.5f
        }
        c.restore()
        gloss(c, r)
        Gfx.stroke.color = Color.rgb(200, 110, 20)
        Gfx.stroke.strokeWidth = r * 0.14f
        c.drawCircle(0f, 0f, r * 0.93f, Gfx.stroke)
        Gfx.stroke.color = Color.rgb(255, 200, 90)
        Gfx.stroke.strokeWidth = r * 0.06f
        c.drawCircle(0f, 0f, r * 0.93f, Gfx.stroke)
        if (b.hp <= 1) {
            Gfx.stroke.color = Gfx.OUTLINE
            Gfx.stroke.strokeWidth = r * 0.06f
            Gfx.path.reset()
            Gfx.path.moveTo(-r * 0.1f, -r * 0.9f)
            Gfx.path.lineTo(r * 0.08f, -r * 0.45f)
            Gfx.path.lineTo(-r * 0.15f, -r * 0.1f)
            Gfx.path.lineTo(r * 0.12f, r * 0.3f)
            Gfx.path.moveTo(r * 0.08f, -r * 0.45f)
            Gfx.path.lineTo(r * 0.45f, -r * 0.35f)
            Gfx.path.moveTo(-r * 0.15f, -r * 0.1f)
            Gfx.path.lineTo(-r * 0.5f, 0f)
            c.drawPath(Gfx.path, Gfx.stroke)
        }
        if (b.hitFlash > 0f) {
            Gfx.fill.color = Gfx.alpha(Color.WHITE, (b.hitFlash * 200).toInt())
            c.drawCircle(0f, 0f, r, Gfx.fill)
        }
    }

    private fun drawBomb(c: Canvas, r: Float, time: Float, b: Bubble) {
        // halo de danger
        val pulse = 0.5f + 0.5f * sin(time * 8f + b.phase)
        Gfx.fill.shader = null
        Gfx.fill.color = Gfx.alpha(Color.rgb(255, 40, 60), (60 + 70 * pulse).toInt())
        c.drawCircle(0f, 0f, r * (1.08f + 0.08f * pulse), Gfx.fill)
        // corps
        m.setScale(r, r)
        bombShader.setLocalMatrix(m)
        p.shader = bombShader
        p.alpha = 255
        c.drawCircle(0f, 0f, r, p)
        p.shader = null
        // capuchon
        c.save()
        c.rotate(25f)
        Gfx.roundRect(c, -r * 0.22f, -r * 1.12f, r * 0.22f, -r * 0.82f, r * 0.06f, Color.rgb(110, 105, 130))
        c.restore()
        // mèche
        Gfx.stroke.color = Color.rgb(150, 100, 50)
        Gfx.stroke.strokeWidth = r * 0.09f
        Gfx.path.reset()
        Gfx.path.moveTo(r * 0.42f, -r * 0.95f)
        Gfx.path.quadTo(r * 0.55f, -r * 1.35f, r * 0.85f, -r * 1.25f)
        c.drawPath(Gfx.path, Gfx.stroke)
        // étincelle
        val sx = r * 0.85f
        val sy = -r * 1.25f
        val fl = 0.7f + 0.3f * sin(time * 40f + b.phase)
        Gfx.fill.color = Color.rgb(255, 140, 0)
        c.drawCircle(sx, sy, r * 0.2f * fl, Gfx.fill)
        Gfx.fill.color = Color.rgb(255, 240, 120)
        c.drawCircle(sx, sy, r * 0.11f * fl, Gfx.fill)
        Gfx.star(c, sx, sy, r * 0.3f * fl, Gfx.alpha(Color.rgb(255, 230, 100), 200), null, rot = time * 10f)
        // yeux méchants
        Gfx.fill.color = Color.WHITE
        Gfx.rect.set(-r * 0.48f, -r * 0.2f, -r * 0.1f, r * 0.2f)
        c.drawOval(Gfx.rect, Gfx.fill)
        Gfx.rect.set(r * 0.1f, -r * 0.2f, r * 0.48f, r * 0.2f)
        c.drawOval(Gfx.rect, Gfx.fill)
        Gfx.fill.color = Color.rgb(230, 30, 50)
        c.drawCircle(-r * 0.27f, r * 0.04f, r * 0.1f, Gfx.fill)
        c.drawCircle(r * 0.27f, r * 0.04f, r * 0.1f, Gfx.fill)
        Gfx.stroke.color = Color.rgb(20, 14, 30)
        Gfx.stroke.strokeWidth = r * 0.12f
        c.drawLine(-r * 0.55f, -r * 0.32f, -r * 0.12f, -r * 0.14f, Gfx.stroke)
        c.drawLine(r * 0.55f, -r * 0.32f, r * 0.12f, -r * 0.14f, Gfx.stroke)
        Gfx.stroke.strokeWidth = r * 0.07f
        Gfx.stroke.color = Color.WHITE
        c.drawLine(-r * 0.2f, r * 0.45f, r * 0.2f, r * 0.45f, Gfx.stroke)
        // reflet
        Gfx.fill.color = Gfx.alpha(Color.WHITE, 110)
        Gfx.rect.set(-r * 0.62f, -r * 0.72f, -r * 0.2f, -r * 0.48f)
        c.drawOval(Gfx.rect, Gfx.fill)
    }

    private fun sparkle(c: Canvas, r: Float, time: Float) {
        for (i in 0 until 3) {
            val a = time * 2f + i * 2.094f
            val k = 0.5f + 0.5f * sin(time * 6f + i)
            Gfx.star(
                c, cos(a) * r * 1.15f, sin(a) * r * 1.15f, r * 0.16f * (0.5f + k),
                Gfx.alpha(Color.WHITE, (150 + 100 * k).toInt()), null, rot = time * 3f
            )
        }
    }
}
