package com.popparty.game

import android.graphics.Canvas
import android.graphics.Color
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin

/** Carte des niveaux : un monde par page, glisser ou flèches pour changer de monde. */
class MapScene(game: Game) : Scene(game) {
    private var world = game.lastWorld.coerceIn(0, 3)
    private var prevWorld = -1
    private var cross = 0f
    private val bgs = Array(4) { Background(it) }
    private val mascot = Mascot()
    private val nodeX = FloatArray(5)
    private val nodeY = FloatArray(5)
    private var slide = 0f
    private var downX = 0f
    private var downY = 0f
    private var downId = -1
    private var dragging = false
    private var dragDX = 0f
    private var shakeNode = -1
    private var shakeTime = 0f
    private val nodeR = 92f

    override fun layout() {
        val top = game.safeTop + 450f
        val bottom = H - game.safeBottom - 360f
        val xs = floatArrayOf(0.3f, 0.7f, 0.32f, 0.68f, 0.5f)
        for (i in 0 until 5) {
            nodeX[i] = W * xs[i]
            nodeY[i] = bottom - (bottom - top) * i / 4f
        }
        buttons.clear()
        buttons.add(Button(100f, game.safeTop + 70f, 130f, 130f, "", Color.rgb(255, 120, 60), Gfx.ICON_MAP) {
            game.goTo { TitleScene(game) }
        })
        val by = H - game.safeBottom - 110f
        buttons.add(Button(130f, by, 150f, 150f, "", Color.rgb(90, 170, 255), Gfx.ICON_LEFT) {
            changeWorld(-1)
        })
        buttons.add(Button(W - 130f, by, 150f, 150f, "", Color.rgb(90, 170, 255), Gfx.ICON_RIGHT) {
            changeWorld(1)
        })
        updateArrows()
        placeMascot()
    }

    override fun enter() {
        game.sound.setTheme(world)
    }

    private fun updateArrows() {
        if (buttons.size >= 3) {
            buttons[1].visible = world > 0
            buttons[2].visible = world < 3
        }
    }

    private fun currentLevel(): Int = game.save.unlocked

    private fun placeMascot() {
        val cur = currentLevel()
        val i = cur - world * 5
        if (i in 0..4) {
            mascot.x = nodeX[i] + if (nodeX[i] > W / 2f + 1f) -175f else 175f
            mascot.y = nodeY[i] - 10f
        }
        mascot.size = 52f
    }

    private fun changeWorld(d: Int) {
        val nw = (world + d).coerceIn(0, 3)
        if (nw == world) {
            slide = -d * 60f
            return
        }
        prevWorld = world
        cross = 1f
        world = nw
        game.lastWorld = world
        slide = d * W * 0.6f
        updateArrows()
        placeMascot()
        game.sound.setTheme(world)
        game.sound.play(game.sound.fx.pop, 0.6f, 0.8f)
    }

    override fun update(dt: Float) {
        super.update(dt)
        bgs[world].update(dt)
        if (prevWorld >= 0) bgs[prevWorld].update(dt)
        if (cross > 0f) {
            cross -= dt * 3f
            if (cross <= 0f) {
                cross = 0f
                prevWorld = -1
            }
        }
        slide *= (1f - dt * 10f).coerceAtLeast(0f)
        if (abs(slide) < 0.5f) slide = 0f
        if (shakeTime > 0f) shakeTime -= dt
        mascot.update(dt)
    }

    override fun onTouch(action: Int, x: Float, y: Float, id: Int) {
        if (handleButtons(action, x, y)) return
        when (action) {
            Game.DOWN -> {
                if (!dragging) {
                    dragging = true
                    downX = x
                    downY = y
                    downId = id
                    dragDX = 0f
                }
            }
            Game.MOVE -> if (dragging && id == downId) dragDX = x - downX
            Game.UP -> if (dragging && id == downId) {
                dragging = false
                val dx = x - downX
                val dy = y - downY
                dragDX = 0f
                if (abs(dx) > 120f && abs(dx) > abs(dy)) {
                    changeWorld(if (dx < 0) 1 else -1)
                } else if (abs(dx) < 40f && abs(dy) < 40f) {
                    tapNode(x, y)
                }
            }
            else -> {
                dragging = false
                dragDX = 0f
            }
        }
    }

    private fun tapNode(x: Float, y: Float) {
        for (i in 0 until 5) {
            if (hypot(x - nodeX[i], y - nodeY[i]) < nodeR * 1.25f) {
                val idx = world * 5 + i
                if (idx <= game.save.unlocked) {
                    game.click()
                    game.goTo { PlayScene(game, Levels.all[idx]) }
                } else {
                    shakeNode = i
                    shakeTime = 0.4f
                    game.sound.play(game.sound.fx.miss, 0.8f)
                }
                return
            }
        }
        if (hypot(x - mascot.x, y - mascot.y) < mascot.size * 1.3f) {
            mascot.setMood(Mascot.HAPPY, 1f)
            game.sound.play(game.sound.fx.bonus, 0.5f, 1.3f)
        }
    }

    override fun onBack() {
        game.goTo { TitleScene(game) }
    }

    override fun draw(c: Canvas) {
        if (prevWorld >= 0 && cross > 0f) {
            bgs[prevWorld].draw(c, W, H)
            c.saveLayerAlpha(0f, 0f, W, H, ((1f - cross) * 255).toInt())
            bgs[world].draw(c, W, H)
            c.restore()
        } else {
            bgs[world].draw(c, W, H)
        }

        val off = slide + dragDX * 0.5f
        c.save()
        c.translate(off, 0f)
        drawPath(c)
        drawNodes(c)
        val cur = currentLevel()
        if (cur / 5 == world) mascot.draw(c)
        c.restore()

        drawHeader(c)
        val locked = world * 5 > game.save.unlocked
        if (locked) drawLockedOverlay(c)
        drawDots(c)
        drawButtons(c)
    }

    private fun drawHeader(c: Canvas) {
        val top = game.safeTop
        val accent = Worlds.accents[world]
        Gfx.panel(c, 200f, top + 10f, W - 40f, top + 230f, Worlds.panelColors[world], accent)
        Gfx.text(c, "MONDE ${world + 1}", W / 2f + 80f, top + 70f, 46f, accent, Color.WHITE, outlineScale = 0.15f)
        Gfx.text(c, Worlds.names[world].uppercase(), W / 2f + 80f, top + 148f, 88f, Color.WHITE, Gfx.OUTLINE)
        var ws = 0
        for (i in 0 until 5) ws += game.save.stars(world * 5 + i)
        Gfx.star(c, W / 2f - 50f, top + 290f, 34f, Color.rgb(255, 215, 0))
        Gfx.text(c, "$ws / 15", W / 2f + 80f, top + 290f, 54f, Color.WHITE)
    }

    private fun drawPath(c: Canvas) {
        val unlocked = game.save.unlocked
        for (i in 0 until 4) {
            val x0 = nodeX[i]
            val y0 = nodeY[i]
            val x1 = nodeX[i + 1]
            val y1 = nodeY[i + 1]
            val cxp = (x0 + x1) / 2f + (if (i % 2 == 0) 120f else -120f)
            val cyp = (y0 + y1) / 2f
            val done = world * 5 + i + 1 <= unlocked
            for (k in 1 until 12) {
                val t = k / 12f
                val it = 1f - t
                val px = it * it * x0 + 2 * it * t * cxp + t * t * x1
                val py = it * it * y0 + 2 * it * t * cyp + t * t * y1
                Gfx.fill.color = Gfx.alpha(Gfx.OUTLINE, 90)
                c.drawCircle(px, py + 5f, 14f, Gfx.fill)
                Gfx.fill.color = if (done) Color.rgb(255, 225, 80) else Gfx.alpha(Color.WHITE, 200)
                c.drawCircle(px, py, 12f, Gfx.fill)
            }
        }
    }

    private fun drawNodes(c: Canvas) {
        val unlocked = game.save.unlocked
        val accent = Worlds.accents[world]
        val t = game.time
        for (i in 0 until 5) {
            val idx = world * 5 + i
            val open = idx <= unlocked
            val stars = game.save.stars(idx)
            var x = nodeX[i]
            val y = nodeY[i]
            if (shakeNode == i && shakeTime > 0f) x += sin(shakeTime * 60f) * 14f
            val current = idx == unlocked && stars == 0
            val sc = if (current) 1f + 0.07f * sin(t * 5f) else 1f
            val r = nodeR * sc
            Gfx.fill.color = Gfx.alpha(Color.BLACK, 70)
            c.drawCircle(x, y + 14f, r, Gfx.fill)
            Gfx.fill.color = Gfx.OUTLINE
            c.drawCircle(x, y, r + 8f, Gfx.fill)
            Gfx.fill.color = Color.WHITE
            c.drawCircle(x, y, r, Gfx.fill)
            val col = if (open) accent else Color.rgb(140, 140, 160)
            if (open) {
                c.save()
                c.translate(x, y)
                BubbleArt.sphere(c, r - 12f, col)
                c.restore()
            } else {
                Gfx.fill.color = col
                c.drawCircle(x, y, r - 12f, Gfx.fill)
            }
            Gfx.fill.color = Gfx.alpha(Color.WHITE, 110)
            Gfx.rect.set(x - r * 0.55f, y - r * 0.75f, x + r * 0.2f, y - r * 0.35f)
            c.drawOval(Gfx.rect, Gfx.fill)
            if (open) {
                Gfx.text(c, "${i + 1}", x, y, 92f, Color.WHITE)
            } else {
                Gfx.lock(c, x, y + 8f, 46f)
            }
            // étoiles
            for (s in 0 until 3) {
                val sx = x + (s - 1) * 62f
                val sy = y + r + 40f - (if (s == 1) 12f else 0f)
                if (s < stars) {
                    Gfx.star(c, sx, sy, 30f, Color.rgb(255, 215, 0))
                } else {
                    Gfx.star(c, sx, sy, 26f, Gfx.alpha(Color.WHITE, 120), Gfx.alpha(Gfx.OUTLINE, 120))
                }
            }
            val best = game.save.best(idx)
            if (best > 0) {
                Gfx.text(c, Gfx.fmt(best), x, y + r + 98f, 36f, Color.WHITE)
            }
        }
    }

    private fun drawLockedOverlay(c: Canvas) {
        Gfx.fill.color = Gfx.alpha(Color.rgb(20, 10, 40), 120)
        c.drawRect(0f, 0f, W, H, Gfx.fill)
        val cy = H * 0.5f
        Gfx.panel(c, 90f, cy - 230f, W - 90f, cy + 230f, Color.WHITE, Worlds.accents[world])
        Gfx.lock(c, W / 2f, cy - 90f, 90f)
        Gfx.text(c, "Monde verrouillé", W / 2f, cy + 60f, 64f, Worlds.accents[world], Color.WHITE)
        Gfx.text(c, "Termine le monde ${world}", W / 2f, cy + 150f, 50f, Gfx.OUTLINE, Color.WHITE, outlineScale = 0f)
    }

    private fun drawDots(c: Canvas) {
        val y = H - game.safeBottom - 110f
        for (i in 0 until 4) {
            val x = W / 2f + (i - 1.5f) * 60f
            val cur = i == world
            Gfx.fill.color = Gfx.OUTLINE
            c.drawCircle(x, y, if (cur) 22f else 15f, Gfx.fill)
            Gfx.fill.color = if (cur) Worlds.accents[i] else Gfx.alpha(Color.WHITE, 200)
            c.drawCircle(x, y, if (cur) 16f else 10f, Gfx.fill)
        }
    }
}
