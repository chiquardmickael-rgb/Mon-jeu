package com.popparty.game

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/** « Popi », la petite créature ronde qui réagit pendant la partie. */
class Mascot {
    companion object {
        const val NORMAL = 0
        const val HAPPY = 1
        const val SURPRISED = 2
        const val SAD = 3

        private val BODY = Color.rgb(255, 201, 60)
        private val BODY_DARK = Color.rgb(255, 138, 60)
        private val BELLY = Color.rgb(255, 241, 190)
        private val CHEEK = Color.rgb(255, 92, 158)
        private val INK = Color.rgb(36, 16, 48)
        private val bodyShader = RadialGradient(
            -0.35f, -0.45f, 1.5f,
            intArrayOf(Color.rgb(255, 245, 180), BODY, BODY_DARK),
            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
        )
    }

    var x = 0f
    var y = 0f
    var size = 100f
    var mood = NORMAL
        private set
    private var moodTime = 0f
    private var blinkTimer = 2f
    private var blink = 0f
    private var bounce = 0f
    private var bounceV = 0f
    private var t = 0f
    var lookX = 0f
    var lookY = 0f
    private val m = Matrix()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    fun setMood(newMood: Int, duration: Float = 1.4f) {
        mood = newMood
        moodTime = duration
        kick(if (newMood == HAPPY) 1f else 0.7f)
    }

    fun kick(strength: Float) {
        bounceV -= 6f * strength
    }

    fun update(dt: Float) {
        t += dt
        if (moodTime > 0f) {
            moodTime -= dt
            if (moodTime <= 0f) mood = NORMAL
        }
        blinkTimer -= dt
        if (blinkTimer <= 0f) {
            blink = 0.16f
            blinkTimer = 1.8f + Random.nextFloat() * 2.5f
        }
        if (blink > 0f) blink -= dt
        bounceV += (-bounce * 140f - bounceV * 9f) * dt
        bounce += bounceV * dt
    }

    fun draw(c: Canvas) {
        val s = size
        val f = Gfx.fill
        f.shader = null
        var hop = 0f
        if (mood == HAPPY) hop = -abs(sin(t * 9f)) * s * 0.16f
        val d = bounce.coerceIn(-0.6f, 0.6f)
        val idle = sin(t * 3f) * 0.03f
        val sx = 1f + d * 0.22f - idle
        val sy = 1f - d * 0.28f + idle

        // ombre
        f.color = Gfx.alpha(Color.BLACK, 60)
        Gfx.rect.set(x - s * 0.8f, y + s * 0.88f, x + s * 0.8f, y + s * 1.08f)
        c.drawOval(Gfx.rect, f)

        c.save()
        c.translate(x, y + hop + d * s * 0.3f)
        c.translate(0f, s)
        c.scale(sx, sy)
        c.translate(0f, -s)

        // pieds
        f.color = INK
        Gfx.rect.set(-s * 0.72f, s * 0.68f, -s * 0.12f, s * 1.04f)
        c.drawOval(Gfx.rect, f)
        Gfx.rect.set(s * 0.12f, s * 0.68f, s * 0.72f, s * 1.04f)
        c.drawOval(Gfx.rect, f)
        f.color = BODY_DARK
        Gfx.rect.set(-s * 0.66f, s * 0.72f, -s * 0.18f, s * 0.98f)
        c.drawOval(Gfx.rect, f)
        Gfx.rect.set(s * 0.18f, s * 0.72f, s * 0.66f, s * 0.98f)
        c.drawOval(Gfx.rect, f)

        // bras
        val armUp = mood == HAPPY || mood == SURPRISED
        val wave = sin(t * 14f) * s * 0.08f
        val ay = if (armUp) -s * 0.35f + wave else s * 0.25f + sin(t * 3f) * s * 0.03f
        for (side in intArrayOf(-1, 1)) {
            f.color = INK
            c.drawCircle(side * s * 0.98f, ay, s * 0.22f, f)
            f.color = BODY
            c.drawCircle(side * s * 0.98f, ay, s * 0.16f, f)
        }

        // antenne
        val sway = sin(t * 4f) * s * 0.12f
        Gfx.stroke.color = INK
        Gfx.stroke.strokeWidth = s * 0.08f
        Gfx.path.reset()
        Gfx.path.moveTo(0f, -s * 0.92f)
        Gfx.path.quadTo(s * 0.05f, -s * 1.25f, s * 0.22f + sway, -s * 1.4f)
        c.drawPath(Gfx.path, Gfx.stroke)
        f.color = INK
        c.drawCircle(s * 0.22f + sway, -s * 1.4f, s * 0.19f, f)
        f.color = CHEEK
        c.drawCircle(s * 0.22f + sway, -s * 1.4f, s * 0.14f, f)
        f.color = Gfx.alpha(Color.WHITE, 180)
        c.drawCircle(s * 0.17f + sway, -s * 1.45f, s * 0.05f, f)

        // corps
        f.color = INK
        c.drawCircle(0f, 0f, s * 1.05f, f)
        m.setScale(s, s)
        bodyShader.setLocalMatrix(m)
        p.shader = bodyShader
        c.drawCircle(0f, 0f, s, p)
        p.shader = null
        f.color = Gfx.alpha(BELLY, 200)
        Gfx.rect.set(-s * 0.55f, s * 0.15f, s * 0.55f, s * 0.85f)
        c.drawOval(Gfx.rect, f)
        f.color = Gfx.alpha(Color.WHITE, 140)
        c.save()
        c.rotate(-30f, -s * 0.45f, -s * 0.55f)
        Gfx.rect.set(-s * 0.7f, -s * 0.7f, -s * 0.2f, -s * 0.45f)
        c.drawOval(Gfx.rect, f)
        c.restore()

        drawEyes(c, s)

        // joues
        f.color = Gfx.alpha(CHEEK, 150)
        Gfx.rect.set(-s * 0.78f, s * 0.14f, -s * 0.46f, s * 0.32f)
        c.drawOval(Gfx.rect, f)
        Gfx.rect.set(s * 0.46f, s * 0.14f, s * 0.78f, s * 0.32f)
        c.drawOval(Gfx.rect, f)

        drawMouth(c, s)

        if (mood == SAD) {
            val k = (t * 0.8f) % 1f
            f.color = Gfx.alpha(Color.rgb(90, 190, 255), (255 * (1f - k)).toInt())
            val tx = s * 0.42f
            val ty = s * 0.05f + k * s * 0.55f
            Gfx.path.reset()
            Gfx.path.moveTo(tx, ty - s * 0.14f)
            Gfx.path.quadTo(tx + s * 0.1f, ty, tx, ty + s * 0.07f)
            Gfx.path.quadTo(tx - s * 0.1f, ty, tx, ty - s * 0.14f)
            c.drawPath(Gfx.path, f)
        }
        c.restore()
    }

    private fun drawEyes(c: Canvas, s: Float) {
        val f = Gfx.fill
        val ey = -s * 0.15f
        if (mood == HAPPY) {
            Gfx.stroke.color = INK
            Gfx.stroke.strokeWidth = s * 0.1f
            for (side in intArrayOf(-1, 1)) {
                val ex = side * s * 0.34f
                Gfx.path.reset()
                Gfx.path.moveTo(ex - s * 0.2f, ey + s * 0.06f)
                Gfx.path.quadTo(ex, ey - s * 0.25f, ex + s * 0.2f, ey + s * 0.06f)
                c.drawPath(Gfx.path, Gfx.stroke)
            }
            return
        }
        val big = if (mood == SURPRISED) 1.18f else 1f
        val open = if (blink > 0f && mood != SURPRISED) 0.12f else 1f
        val pupil = if (mood == SURPRISED) 0.1f else 0.155f
        val lx = lookX.coerceIn(-1f, 1f) * s * 0.07f
        val ly = (if (mood == SAD) 0.6f else lookY.coerceIn(-1f, 1f)) * s * 0.08f
        for (side in intArrayOf(-1, 1)) {
            val ex = side * s * 0.34f
            val rx = s * 0.26f * big
            val ry = s * 0.32f * big * open
            f.color = INK
            Gfx.rect.set(ex - rx - s * 0.04f, ey - ry - s * 0.04f, ex + rx + s * 0.04f, ey + ry + s * 0.04f)
            c.drawOval(Gfx.rect, f)
            f.color = Color.WHITE
            Gfx.rect.set(ex - rx, ey - ry, ex + rx, ey + ry)
            c.drawOval(Gfx.rect, f)
            if (open > 0.5f) {
                f.color = INK
                c.drawCircle(ex + lx, ey + ly + s * 0.04f, s * pupil * big, f)
                f.color = Color.WHITE
                c.drawCircle(ex + lx + s * 0.06f, ey + ly - s * 0.04f, s * 0.06f, f)
                c.drawCircle(ex + lx - s * 0.05f, ey + ly + s * 0.1f, s * 0.03f, f)
            }
        }
        if (mood == SAD || mood == SURPRISED) {
            Gfx.stroke.color = INK
            Gfx.stroke.strokeWidth = s * 0.07f
            for (side in intArrayOf(-1, 1)) {
                val ex = side * s * 0.34f
                if (mood == SAD) {
                    c.drawLine(ex - side * s * 0.18f, ey - s * 0.54f, ex + side * s * 0.18f, ey - s * 0.4f, Gfx.stroke)
                } else {
                    Gfx.rect.set(ex - s * 0.2f, ey - s * 0.66f, ex + s * 0.2f, ey - s * 0.4f)
                    c.drawArc(Gfx.rect, 200f, 140f, false, Gfx.stroke)
                }
            }
        }
    }

    private fun drawMouth(c: Canvas, s: Float) {
        val f = Gfx.fill
        Gfx.stroke.color = INK
        Gfx.stroke.strokeWidth = s * 0.08f
        when (mood) {
            HAPPY -> {
                Gfx.path.reset()
                Gfx.path.moveTo(-s * 0.3f, s * 0.2f)
                Gfx.path.quadTo(0f, s * 0.75f, s * 0.3f, s * 0.2f)
                Gfx.path.close()
                f.color = Color.rgb(139, 30, 63)
                c.drawPath(Gfx.path, f)
                c.save()
                c.clipPath(Gfx.path)
                f.color = Color.rgb(255, 110, 140)
                c.drawCircle(0f, s * 0.52f, s * 0.16f, f)
                c.restore()
                c.drawPath(Gfx.path, Gfx.stroke)
            }
            SURPRISED -> {
                f.color = Color.rgb(139, 30, 63)
                Gfx.rect.set(-s * 0.12f, s * 0.2f, s * 0.12f, s * 0.48f)
                c.drawOval(Gfx.rect, f)
                c.drawOval(Gfx.rect, Gfx.stroke)
            }
            SAD -> {
                Gfx.rect.set(-s * 0.2f, s * 0.3f, s * 0.2f, s * 0.6f)
                c.drawArc(Gfx.rect, 205f, 130f, false, Gfx.stroke)
            }
            else -> {
                Gfx.rect.set(-s * 0.18f, s * 0.08f, s * 0.18f, s * 0.38f)
                c.drawArc(Gfx.rect, 25f, 130f, false, Gfx.stroke)
            }
        }
    }
}
