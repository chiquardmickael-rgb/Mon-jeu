package com.popparty.game

import android.graphics.Canvas
import android.graphics.Color
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class Particle {
    var x = 0f
    var y = 0f
    var vx = 0f
    var vy = 0f
    var life = 0f
    var maxLife = 1f
    var size = 10f
    var color = 0
    var type = 0
    var rot = 0f
    var vrot = 0f
    var grav = 0f
    var drag = 0f
}

class FloatText(
    val text: String, var x: Float, var y: Float, val color: Int,
    val size: Float, var life: Float, val vy: Float
) {
    val maxLife = life
}

class Ring(val x: Float, val y: Float, val r0: Float, val r1: Float, var life: Float, val color: Int, val width: Float) {
    val maxLife = life
}

/** Particules, confettis, ondes et textes qui s'envolent. */
class Effects {
    companion object {
        const val CIRCLE = 0
        const val CONFETTI = 1
        const val STAR = 2
        const val SMOKE = 3
        private const val MAX = 900
        val CONFETTI_COLORS = intArrayOf(
            Color.rgb(255, 63, 164), Color.rgb(255, 220, 50), Color.rgb(60, 230, 180),
            Color.rgb(90, 160, 255), Color.rgb(190, 90, 255), Color.rgb(255, 120, 40),
            Color.rgb(120, 255, 90)
        )
    }

    private val parts = ArrayList<Particle>()
    private val pool = ArrayList<Particle>()
    private val texts = ArrayList<FloatText>()
    private val rings = ArrayList<Ring>()

    private fun rnd(a: Float, b: Float) = a + Random.nextFloat() * (b - a)

    private fun obtain(): Particle? {
        if (parts.size >= MAX) return null
        val p = if (pool.isEmpty()) Particle() else pool.removeAt(pool.size - 1)
        parts.add(p)
        return p
    }

    private fun emit(
        x: Float, y: Float, angle: Float, speed: Float, life: Float, size: Float,
        color: Int, type: Int, grav: Float, drag: Float
    ) {
        val p = obtain() ?: return
        p.x = x
        p.y = y
        p.vx = cos(angle) * speed
        p.vy = sin(angle) * speed
        p.life = life
        p.maxLife = life
        p.size = size
        p.color = color
        p.type = type
        p.rot = rnd(0f, 6.28f)
        p.vrot = rnd(-10f, 10f)
        p.grav = grav
        p.drag = drag
    }

    /** Explosion colorée d'une bulle. */
    fun burst(x: Float, y: Float, color: Int, r: Float) {
        val light = Gfx.lighten(color, 0.5f)
        for (i in 0 until 14) {
            val a = i / 14f * 6.283f + rnd(-0.2f, 0.2f)
            emit(x + cos(a) * r * 0.6f, y + sin(a) * r * 0.6f, a, rnd(250f, 620f), rnd(0.45f, 0.8f),
                rnd(9f, 19f), if (i % 3 == 0) light else color, CIRCLE, 700f, 2.5f)
        }
        for (i in 0 until 10) {
            emit(x, y, rnd(-2.8f, -0.35f), rnd(300f, 800f), rnd(1.0f, 1.6f), rnd(14f, 22f),
                CONFETTI_COLORS[Random.nextInt(CONFETTI_COLORS.size)], CONFETTI, 900f, 1.6f)
        }
        for (i in 0 until 4) {
            emit(x, y, rnd(0f, 6.28f), rnd(80f, 260f), rnd(0.4f, 0.7f), rnd(16f, 26f), Color.WHITE, STAR, 0f, 3f)
        }
        ring(x, y, r * 0.8f, r * 1.9f, 0.35f, Color.WHITE, 12f)
    }

    fun ring(x: Float, y: Float, r0: Float, r1: Float, life: Float, color: Int, width: Float) {
        if (rings.size < 40) rings.add(Ring(x, y, r0, r1, life, color, width))
    }

    /** Explosion de bombe : fumée sombre + étincelles. */
    fun explosion(x: Float, y: Float) {
        for (i in 0 until 16) {
            emit(x, y, rnd(0f, 6.28f), rnd(60f, 260f), rnd(0.6f, 1.1f), rnd(30f, 60f),
                Color.rgb(Random.nextInt(50, 90), Random.nextInt(40, 70), Random.nextInt(70, 100)), SMOKE, -120f, 2f)
        }
        for (i in 0 until 26) {
            val col = if (Random.nextBoolean()) Color.rgb(255, 160, 30) else Color.rgb(255, 235, 90)
            emit(x, y, rnd(0f, 6.28f), rnd(400f, 1000f), rnd(0.4f, 0.8f), rnd(8f, 16f), col, CIRCLE, 500f, 2.2f)
        }
        for (i in 0 until 6) {
            emit(x, y, rnd(0f, 6.28f), rnd(200f, 500f), rnd(0.4f, 0.7f), rnd(22f, 34f), Color.rgb(255, 80, 60), STAR, 200f, 2f)
        }
        ring(x, y, 40f, 320f, 0.45f, Color.rgb(255, 150, 40), 22f)
        ring(x, y, 20f, 220f, 0.35f, Color.WHITE, 14f)
    }

    /** Petit nuage (bombe désamorcée, bulle qui se fend...). */
    fun puff(x: Float, y: Float, color: Int, n: Int = 10) {
        for (i in 0 until n) {
            emit(x, y, rnd(0f, 6.28f), rnd(80f, 300f), rnd(0.4f, 0.7f), rnd(12f, 24f), color, CIRCLE, 200f, 3f)
        }
    }

    fun sparkle(x: Float, y: Float, color: Int, n: Int = 12) {
        for (i in 0 until n) {
            emit(x, y, rnd(0f, 6.28f), rnd(150f, 520f), rnd(0.5f, 1.0f), rnd(16f, 30f), color, STAR, 100f, 2.5f)
        }
    }

    /** Pluie de confettis depuis le haut de l'écran. */
    fun confettiRain(w: Float, top: Float, n: Int) {
        for (i in 0 until n) {
            val p = obtain() ?: return
            p.x = rnd(0f, w)
            p.y = top - rnd(0f, 80f)
            p.vx = rnd(-80f, 80f)
            p.vy = rnd(150f, 380f)
            p.life = rnd(2.5f, 3.5f)
            p.maxLife = p.life
            p.size = rnd(16f, 26f)
            p.color = CONFETTI_COLORS[Random.nextInt(CONFETTI_COLORS.size)]
            p.type = CONFETTI
            p.rot = rnd(0f, 6.28f)
            p.vrot = rnd(-8f, 8f)
            p.grav = 60f
            p.drag = 0.3f
        }
    }

    fun text(x: Float, y: Float, s: String, color: Int, size: Float = 64f, life: Float = 0.9f, vy: Float = 170f) {
        if (texts.size < 30) texts.add(FloatText(s, x, y, color, size, life, vy))
    }

    fun clear() {
        pool.addAll(parts)
        parts.clear()
        texts.clear()
        rings.clear()
    }

    fun update(dt: Float) {
        var i = parts.size - 1
        while (i >= 0) {
            val p = parts[i]
            p.life -= dt
            if (p.life <= 0f) {
                val last = parts.size - 1
                parts[i] = parts[last]
                parts.removeAt(last)
                pool.add(p)
            } else {
                val k = (1f - p.drag * dt).coerceAtLeast(0f)
                p.vx *= k
                p.vy = p.vy * k + p.grav * dt
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.rot += p.vrot * dt
            }
            i--
        }
        var j = texts.size - 1
        while (j >= 0) {
            val t = texts[j]
            t.life -= dt
            val k = t.life / t.maxLife
            t.y -= t.vy * dt * (0.4f + k)
            if (t.life <= 0f) texts.removeAt(j)
            j--
        }
        var r = rings.size - 1
        while (r >= 0) {
            rings[r].life -= dt
            if (rings[r].life <= 0f) rings.removeAt(r)
            r--
        }
    }

    fun draw(c: Canvas) {
        val f = Gfx.fill
        f.shader = null
        for (ring in rings) {
            val t = 1f - ring.life / ring.maxLife
            val rr = ring.r0 + (ring.r1 - ring.r0) * Ease.smooth(t)
            Gfx.stroke.color = ring.color
            Gfx.stroke.alpha = ((1f - t) * 220).toInt()
            Gfx.stroke.strokeWidth = ring.width * (1f - t * 0.7f)
            c.drawCircle(ring.x, ring.y, rr, Gfx.stroke)
        }
        for (p in parts) {
            val a = (p.life / p.maxLife).coerceIn(0f, 1f)
            when (p.type) {
                CIRCLE -> {
                    f.color = p.color
                    f.alpha = (255 * minOf(1f, a * 2f)).toInt()
                    c.drawCircle(p.x, p.y, p.size * (0.35f + 0.65f * a), f)
                }
                CONFETTI -> {
                    f.color = p.color
                    f.alpha = (255 * minOf(1f, a * 3f)).toInt()
                    c.save()
                    c.translate(p.x, p.y)
                    c.rotate(p.rot * 57.3f)
                    c.scale(cos(p.rot * 1.7f), 1f)
                    c.drawRect(-p.size * 0.5f, -p.size * 0.28f, p.size * 0.5f, p.size * 0.28f, f)
                    c.restore()
                }
                STAR -> {
                    Gfx.star(c, p.x, p.y, p.size * (0.4f + 0.6f * a), p.color, null, p.rot, (255 * minOf(1f, a * 2f)).toInt())
                }
                SMOKE -> {
                    f.color = p.color
                    f.alpha = (170 * a).toInt()
                    c.drawCircle(p.x, p.y, p.size * (1f + (1f - a) * 1.4f), f)
                }
            }
        }
    }

    fun drawTexts(c: Canvas) {
        for (t in texts) {
            val k = 1f - t.life / t.maxLife
            val s = if (k < 0.18f) Ease.backOut(k / 0.18f) else 1f
            val alpha = if (k > 0.6f) ((1f - (k - 0.6f) / 0.4f) * 255).toInt() else 255
            c.save()
            c.translate(t.x, t.y)
            c.scale(s, s)
            Gfx.text(c, t.text, 0f, 0f, t.size, t.color, alpha = alpha.coerceIn(0, 255))
            c.restore()
        }
    }
}
