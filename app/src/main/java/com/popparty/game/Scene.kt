package com.popparty.game

import android.graphics.Canvas
import android.graphics.Color
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

/** Bouton arrondi animé (rectangulaire avec texte, ou rond avec icône). */
class Button(
    var cx: Float, var cy: Float, var w: Float, var h: Float,
    var label: String, var color: Int, var icon: Int = Gfx.ICON_NONE,
    val onClick: () -> Unit
) {
    var pressed = false
    var visible = true
    var pulse = false
    var offState: (() -> Boolean)? = null
    var appear = 0f
    var delay = 0f
    var textSize = h * 0.4f

    fun contains(x: Float, y: Float): Boolean =
        visible && appear > 0.5f && abs(x - cx) <= w / 2f + 14f && abs(y - cy) <= h / 2f + 14f

    fun update(dt: Float) {
        if (delay > 0f) delay -= dt else appear = min(1f, appear + dt * 4f)
    }

    fun draw(c: Canvas, time: Float) {
        if (!visible || appear <= 0f) return
        var s = Ease.backOut(appear)
        if (pressed) s *= 0.9f else if (pulse) s *= 1f + 0.05f * sin(time * 5f)
        c.save()
        c.translate(cx, cy)
        c.scale(s, s)
        val round = w == h
        val dark = Gfx.darken(color, 0.35f)
        if (round) {
            val r = w / 2f
            Gfx.fill.shader = null
            Gfx.fill.color = Gfx.alpha(Color.BLACK, 70)
            c.drawCircle(0f, 12f, r, Gfx.fill)
            Gfx.fill.color = Gfx.OUTLINE
            c.drawCircle(0f, 0f, r, Gfx.fill)
            Gfx.fill.color = dark
            c.drawCircle(0f, 0f, r - 8f, Gfx.fill)
            Gfx.fill.color = color
            c.drawCircle(0f, -5f, r - 12f, Gfx.fill)
            Gfx.fill.color = Gfx.alpha(Color.WHITE, 90)
            Gfx.rect.set(-r * 0.55f, -r * 0.78f, r * 0.55f, -r * 0.22f)
            c.drawOval(Gfx.rect, Gfx.fill)
        } else {
            val hw = w / 2f
            val hh = h / 2f
            val rad = hh
            Gfx.roundRect(c, -hw, -hh + 14f, hw, hh + 14f, rad, Gfx.alpha(Color.BLACK, 70))
            Gfx.roundRect(c, -hw, -hh, hw, hh, rad, Gfx.OUTLINE)
            Gfx.roundRect(c, -hw + 8f, -hh + 8f, hw - 8f, hh - 8f, rad - 8f, dark)
            Gfx.roundRect(c, -hw + 12f, -hh + 10f, hw - 12f, hh - 18f, rad - 12f, color)
            Gfx.roundRect(c, -hw + 40f, -hh + 20f, hw - 40f, -hh + h * 0.36f, h * 0.15f, Gfx.alpha(Color.WHITE, 95))
        }
        val off = offState?.invoke() ?: false
        if (icon != Gfx.ICON_NONE && label.isEmpty()) {
            Gfx.icon(c, icon, 0f, -4f, h * 0.3f, Color.WHITE, off)
        } else if (icon != Gfx.ICON_NONE) {
            val tw = Gfx.textWidth(label, textSize)
            val total = tw + h * 0.55f
            val ix = -total / 2f + h * 0.2f
            Gfx.icon(c, icon, ix, -4f, h * 0.22f, Color.WHITE, off)
            Gfx.text(c, label, ix + h * 0.35f + tw / 2f, -4f, textSize, Color.WHITE)
        } else {
            Gfx.text(c, label, 0f, -4f, textSize, Color.WHITE)
        }
        c.restore()
    }
}

/** Base des écrans du jeu. Coordonnées virtuelles (largeur 1080). */
abstract class Scene(val game: Game) {
    val buttons = ArrayList<Button>()
    val W: Float get() = game.W
    val H: Float get() = game.H

    open fun layout() {}
    open fun enter() {}
    open fun update(dt: Float) {
        for (b in buttons) b.update(dt)
    }

    abstract fun draw(c: Canvas)
    open fun onBack() {}
    open fun onAppPaused() {}

    open fun onTouch(action: Int, x: Float, y: Float, id: Int) {
        handleButtons(action, x, y)
    }

    /** Gère l'appui sur les boutons. Retourne true si un bouton a capté l'événement. */
    protected fun handleButtons(action: Int, x: Float, y: Float): Boolean {
        when (action) {
            Game.DOWN -> {
                for (i in buttons.indices.reversed()) {
                    val b = buttons[i]
                    if (b.contains(x, y)) {
                        b.pressed = true
                        return true
                    }
                }
                return false
            }
            Game.MOVE -> {
                var any = false
                for (b in buttons) if (b.pressed) {
                    any = true
                    if (!b.contains(x, y)) b.pressed = false
                }
                return any
            }
            Game.UP -> {
                var hit: Button? = null
                var any = false
                for (b in buttons) if (b.pressed) {
                    any = true
                    b.pressed = false
                    if (b.contains(x, y)) hit = b
                }
                if (hit != null) {
                    game.click()
                    hit.onClick()
                }
                return any
            }
            else -> {
                for (b in buttons) b.pressed = false
                return false
            }
        }
    }

    protected fun drawButtons(c: Canvas) {
        for (b in buttons) b.draw(c, game.time)
    }
}
