package com.popparty.game

import android.graphics.Canvas
import android.graphics.Color
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/** Écran titre animé : logo rebondissant, mascotte, bulles à éclater pour le plaisir. */
class TitleScene(game: Game) : Scene(game) {
    private val bg = Background(0)
    private val fx = Effects()
    private val mascot = Mascot()
    private val deco = ArrayList<Bubble>()
    private var spawn = 0f
    private val letterColors = intArrayOf(
        Color.rgb(255, 63, 164), Color.rgb(255, 210, 63), Color.rgb(63, 224, 176),
        Color.rgb(90, 170, 255), Color.rgb(190, 90, 255), Color.rgb(255, 122, 47),
        Color.rgb(120, 240, 90), Color.rgb(255, 90, 120)
    )

    override fun layout() {
        buttons.clear()
        val playY = H * 0.7f
        buttons.add(Button(W / 2f, playY, 560f, 180f, "JOUER", Color.rgb(255, 80, 170), Gfx.ICON_PLAY) {
            game.goTo { MapScene(game) }
        }.apply { pulse = true; textSize = 84f; delay = 0.3f })
        val ty = playY + 230f
        buttons.add(Button(W / 2f - 110f, ty, 150f, 150f, "", Color.rgb(90, 170, 255), Gfx.ICON_MUSIC) {
            game.toggleMusic()
        }.apply { offState = { !game.sound.musicOn }; delay = 0.45f })
        buttons.add(Button(W / 2f + 110f, ty, 150f, 150f, "", Color.rgb(60, 210, 160), Gfx.ICON_SOUND) {
            game.toggleSfx()
        }.apply { offState = { !game.sound.sfxOn }; delay = 0.55f })
        mascot.x = W / 2f
        mascot.y = H * 0.47f
        mascot.size = 150f
    }

    override fun enter() {
        game.sound.setTheme(SoundEngine.THEME_MENU)
        mascot.setMood(Mascot.HAPPY, 1.5f)
    }

    override fun update(dt: Float) {
        super.update(dt)
        bg.update(dt)
        fx.update(dt)
        mascot.update(dt)
        spawn -= dt
        if (spawn <= 0f && deco.size < 14) {
            spawn = 0.55f + Random.nextFloat() * 0.5f
            val pal = Worlds.palettes[Random.nextInt(4)]
            val ci = Random.nextInt(5)
            val r = 50f + Random.nextFloat() * 40f
            deco.add(Bubble(BubbleType.NORMAL, r + Random.nextFloat() * (W - 2 * r), H + r, r, ci, pal[ci], 130f + Random.nextFloat() * 120f))
        }
        var i = deco.size - 1
        while (i >= 0) {
            val b = deco[i]
            b.update(dt, W)
            if (b.y + b.r < -20f) deco.removeAt(i)
            i--
        }
        if (deco.isNotEmpty()) {
            val b = deco[0]
            mascot.lookX = (b.x - mascot.x) / 400f
            mascot.lookY = (b.y - mascot.y) / 400f
        }
    }

    override fun onTouch(action: Int, x: Float, y: Float, id: Int) {
        if (handleButtons(action, x, y)) return
        if (action != Game.DOWN) return
        for (i in deco.indices.reversed()) {
            val b = deco[i]
            if (hypot(x - b.x, y - b.y) < b.r * 1.2f) {
                deco.removeAt(i)
                fx.burst(b.x, b.y, b.color, b.r)
                fx.text(b.x, b.y, "POP!", Color.WHITE, 60f)
                game.sound.play(game.sound.fx.pop, 0.9f, 0.9f + Random.nextFloat() * 0.3f)
                mascot.setMood(Mascot.HAPPY, 0.8f)
                return
            }
        }
        if (hypot(x - mascot.x, y - mascot.y) < mascot.size) {
            mascot.setMood(Mascot.SURPRISED, 0.8f)
            game.sound.play(game.sound.fx.bonus, 0.5f, 1.2f)
        }
    }

    override fun onBack() {
        game.exit()
    }

    override fun draw(c: Canvas) {
        bg.draw(c, W, H)
        for (b in deco) BubbleArt.draw(c, b, game.time)
        fx.draw(c)
        drawLogo(c)
        mascot.draw(c)
        fx.drawTexts(c)
        drawButtons(c)
        val stars = game.save.totalStars()
        Gfx.star(c, W / 2f - 120f, H - game.safeBottom - 60f, 34f, Color.rgb(255, 215, 0))
        Gfx.text(c, "$stars / ${Levels.COUNT * 3}", W / 2f + 30f, H - game.safeBottom - 60f, 52f, Color.WHITE)
    }

    private fun drawLogo(c: Canvas) {
        val t = game.time
        val y1 = game.safeTop + H * 0.1f
        drawWord(c, "POP", y1, 250f, t, 0)
        drawWord(c, "PARTY", y1 + 230f, 200f, t, 3)
    }

    private fun drawWord(c: Canvas, word: String, y: Float, size: Float, t: Float, colorOffset: Int) {
        val spacing = size * 0.04f
        var total = 0f
        for (ch in word) total += Gfx.textWidth(ch.toString(), size) + spacing
        var x = W / 2f - total / 2f
        for ((i, ch) in word.withIndex()) {
            val s = ch.toString()
            val w = Gfx.textWidth(s, size)
            val cx = x + w / 2f
            val bounce = sin(t * 3.2f - i * 0.6f - colorOffset) * 22f
            val rot = sin(t * 2.2f + i * 1.3f) * 6f
            val sc = 1f + 0.05f * sin(t * 4f + i)
            c.save()
            c.translate(cx, y + bounce)
            c.rotate(rot)
            c.scale(sc, sc)
            Gfx.text(c, s, 0f, 0f, size, letterColors[(i + colorOffset) % letterColors.size], outlineScale = 0.22f)
            c.restore()
            x += w + spacing
        }
    }
}
