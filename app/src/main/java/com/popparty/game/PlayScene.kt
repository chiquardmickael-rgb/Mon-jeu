package com.popparty.game

import android.graphics.Canvas
import android.graphics.Color
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Une partie : bulles, score, combos, vies, bonus, pause, victoire et défaite. */
class PlayScene(game: Game, private val level: LevelDef) : Scene(game) {

    private companion object {
        const val INTRO = 0
        const val PLAY = 1
        const val PAUSED = 2
        const val ENDING = 3
        const val WON = 4
        const val LOST = 5

        const val INTRO_TIME = 2.8f
        const val COMBO_WINDOW = 1.1f
        const val MAX_LIVES = 5
        const val SLOW_TIME = 5f
        const val MAX_BUBBLES = 40
    }

    private val bg = Background(level.world)
    private val palette = Worlds.palettes[level.world]
    private val bubbles = ArrayList<Bubble>()
    private val fx = Effects()
    private val mascot = Mascot()

    private var state = INTRO
    private var stateBeforePause = INTRO
    private var stateTime = 0f

    private var score = 0
    private var shownScore = 0f
    private var lives = 3
    private var timeLeft = level.duration
    private var playTime = 0f
    private var spawnTimer = 0.2f
    private var slowTimer = 0f
    private var slowVisual = 0f
    private var comboCount = 0
    private var comboColor = -1
    private var lastPopTime = -10f
    private var shake = 0f
    private var flash = 0f
    private var flashColor = Color.RED
    private var goTimer = 0f
    private var lostByLives = false
    private var lastTick = 99
    private var starsEarned = 0
    private var newBest = false
    private var starsShown = 0
    private var confettiTimer = 0f
    private var hudTop = 0f

    // ---------------- Mise en place ----------------

    override fun layout() {
        hudTop = game.safeTop
        if (state == WON || state == LOST) {
            mascot.x = W / 2f
            mascot.y = H * 0.5f
        } else {
            mascot.x = W - 125f
            mascot.y = H - game.safeBottom - 120f
            mascot.size = 78f
        }
        setupButtons()
    }

    override fun enter() {
        game.sound.setTheme(level.world)
        game.lastWorld = level.world
        mascot.setMood(Mascot.HAPPY, 1.2f)
    }

    private fun setupButtons() {
        buttons.clear()
        when (state) {
            INTRO, PLAY -> {
                buttons.add(Button(90f, hudTop + 62f, 116f, 116f, "", Color.rgb(255, 120, 60), Gfx.ICON_PAUSE) {
                    pause()
                }.apply { appear = 1f })
            }
            PAUSED -> {
                val cy = H * 0.5f
                buttons.add(Button(W / 2f, cy - 150f, 600f, 150f, "Reprendre", Color.rgb(60, 200, 110), Gfx.ICON_PLAY) {
                    resume()
                }.apply { textSize = 62f })
                buttons.add(Button(W / 2f, cy + 30f, 600f, 150f, "Recommencer", Color.rgb(255, 150, 40), Gfx.ICON_RESTART) {
                    game.goTo { PlayScene(game, level) }
                }.apply { textSize = 58f; delay = 0.05f })
                buttons.add(Button(W / 2f, cy + 210f, 600f, 150f, "Carte", Color.rgb(90, 150, 255), Gfx.ICON_MAP) {
                    game.goTo { MapScene(game) }
                }.apply { textSize = 62f; delay = 0.1f })
                buttons.add(Button(W / 2f - 100f, cy + 390f, 140f, 140f, "", Color.rgb(190, 90, 255), Gfx.ICON_MUSIC) {
                    game.toggleMusic()
                }.apply { offState = { !game.sound.musicOn }; delay = 0.15f })
                buttons.add(Button(W / 2f + 100f, cy + 390f, 140f, 140f, "", Color.rgb(60, 210, 160), Gfx.ICON_SOUND) {
                    game.toggleSfx()
                }.apply { offState = { !game.sound.sfxOn }; delay = 0.2f })
            }
            WON -> {
                val y0 = H * 0.5f + 300f
                val hasNext = level.index + 1 < Levels.COUNT
                if (hasNext) {
                    buttons.add(Button(W / 2f, y0, 600f, 150f, "Suivant", Color.rgb(60, 200, 110), Gfx.ICON_NEXT) {
                        game.goTo { PlayScene(game, Levels.all[level.index + 1]) }
                    }.apply { textSize = 64f; pulse = true; delay = 1.6f })
                }
                val y1 = if (hasNext) y0 + 180f else y0
                buttons.add(Button(W / 2f - 150f, y1, 260f, 140f, "Rejouer", Color.rgb(255, 150, 40)) {
                    game.goTo { PlayScene(game, level) }
                }.apply { textSize = 50f; delay = 1.75f })
                buttons.add(Button(W / 2f + 150f, y1, 260f, 140f, "Carte", Color.rgb(90, 150, 255)) {
                    game.goTo { MapScene(game) }
                }.apply { textSize = 50f; delay = 1.85f })
            }
            LOST -> {
                val y0 = H * 0.5f + 300f
                buttons.add(Button(W / 2f, y0, 600f, 150f, "Rejouer", Color.rgb(255, 150, 40), Gfx.ICON_RESTART) {
                    game.goTo { PlayScene(game, level) }
                }.apply { textSize = 64f; pulse = true; delay = 0.8f })
                buttons.add(Button(W / 2f, y0 + 180f, 600f, 150f, "Carte", Color.rgb(90, 150, 255), Gfx.ICON_MAP) {
                    game.goTo { MapScene(game) }
                }.apply { textSize = 64f; delay = 0.9f })
            }
        }
    }

    private fun setState(s: Int) {
        state = s
        stateTime = 0f
        setupButtons()
    }

    private fun pause() {
        if (state != PLAY && state != INTRO) return
        stateBeforePause = state
        state = PAUSED
        setupButtons()
        game.sound.musicPaused = true
    }

    private fun resume() {
        if (state != PAUSED) return
        state = stateBeforePause
        setupButtons()
        game.sound.musicPaused = false
    }

    override fun onBack() {
        when (state) {
            INTRO, PLAY -> pause()
            PAUSED -> resume()
            WON, LOST -> game.goTo { MapScene(game) }
        }
    }

    override fun onAppPaused() {
        pause()
    }

    // ---------------- Logique ----------------

    private fun rnd(a: Float, b: Float) = a + Random.nextFloat() * (b - a)

    private fun spawnBubble() {
        if (bubbles.size >= MAX_BUBBLES) return
        val roll = Random.nextFloat()
        val type = when {
            roll < level.bombChance -> BubbleType.BOMB
            roll < level.bombChance + level.bonusChance -> {
                val b = Random.nextFloat()
                when {
                    b < 0.42f -> BubbleType.STAR
                    b < 0.7f -> BubbleType.RAINBOW
                    lives < MAX_LIVES -> BubbleType.HEART
                    else -> BubbleType.STAR
                }
            }
            roll < level.bombChance + level.bonusChance + level.specialChance -> pickSpecial()
            else -> BubbleType.NORMAL
        }
        val r = when (type) {
            BubbleType.NORMAL -> rnd(70f, 92f)
            BubbleType.BOMB -> 74f
            BubbleType.CANDY -> 90f
            BubbleType.FISH -> 68f
            BubbleType.SEED -> 86f
            BubbleType.UFO -> 70f
            else -> 72f
        }
        val speedFactor = when (type) {
            BubbleType.CANDY -> 0.85f
            BubbleType.FISH -> 1.1f
            BubbleType.STAR, BubbleType.RAINBOW, BubbleType.HEART -> 1.2f
            else -> 1f
        }
        val ci = Random.nextInt(level.colors)
        val color = palette[ci]
        val margin = r + (if (type == BubbleType.FISH) 140f else 20f)
        val x = rnd(margin, W - margin)
        val y = H + r + rnd(0f, 60f)
        bubbles.add(Bubble(type, x, y, r, ci, color, rnd(level.speedMin, level.speedMax) * speedFactor))
    }

    private fun pickSpecial(): Int {
        // l'élément du monde actuel est plus fréquent ; ceux des mondes précédents reviennent parfois
        val w = level.world
        if (w == 0 || Random.nextFloat() < 0.6f) return Worlds.specialType(w)
        return Worlds.specialType(Random.nextInt(w))
    }

    override fun update(dt: Float) {
        super.update(dt)
        if (state != PAUSED) {
            bg.update(dt)
            fx.update(dt)
            mascot.update(dt)
        }
        if (shake > 0f) shake = max(0f, shake - dt)
        if (flash > 0f) flash = max(0f, flash - dt * 2.5f)
        shownScore += (score - shownScore) * min(1f, dt * 10f)
        if (kotlin.math.abs(score - shownScore) < 1f) shownScore = score.toFloat()
        val slowTarget = if (slowTimer > 0f) 1f else 0f
        slowVisual += (slowTarget - slowVisual) * min(1f, dt * 4f)

        when (state) {
            PAUSED -> return
            INTRO -> {
                stateTime += dt
                if (stateTime >= INTRO_TIME) startPlay()
            }
            PLAY -> updatePlay(dt)
            ENDING -> {
                stateTime += dt
                updateBubbles(dt, false)
                if (stateTime > (if (lostByLives) 1.4f else 1.1f)) finish()
            }
            WON -> {
                stateTime += dt
                confettiTimer -= dt
                if (stateTime < 4f && confettiTimer <= 0f) {
                    confettiTimer = 0.12f
                    fx.confettiRain(W, -20f, 5)
                }
                val shouldShow = when {
                    stateTime > 1.5f -> 3
                    stateTime > 1.05f -> 2
                    stateTime > 0.6f -> 1
                    else -> 0
                }.coerceAtMost(starsEarned)
                while (starsShown < shouldShow) {
                    starsShown++
                    game.sound.play(game.sound.fx.ding, 0.9f, 0.9f + starsShown * 0.12f)
                    val sx = W / 2f + (starsShown - 2) * 210f
                    fx.sparkle(sx, starPanelY(), Color.rgb(255, 230, 80), 14)
                    mascot.setMood(Mascot.HAPPY, 30f)
                }
            }
            LOST -> stateTime += dt
        }
    }

    private fun startPlay() {
        setState(PLAY)
        goTimer = 0.9f
        game.sound.play(game.sound.fx.combo, 0.8f, 1f)
    }

    private fun updatePlay(dt: Float) {
        playTime += dt
        timeLeft -= dt
        goTimer = max(0f, goTimer - dt)
        val sec = ceil(timeLeft).toInt()
        if (sec in 1..5 && sec < lastTick) {
            lastTick = sec
            game.sound.play(game.sound.fx.tick, 0.8f, 1f)
        }
        if (timeLeft <= 0f) {
            timeLeft = 0f
            endLevel(false)
            return
        }
        if (slowTimer > 0f) slowTimer = max(0f, slowTimer - dt)
        val bdt = if (slowTimer > 0f) dt * 0.4f else dt
        spawnTimer -= bdt
        if (spawnTimer <= 0f) {
            spawnTimer += level.spawnInterval * rnd(0.7f, 1.3f)
            spawnBubble()
            if (Random.nextFloat() < level.burstChance) spawnBubble()
        }
        updateBubbles(bdt, true)
        if (comboCount > 0 && playTime - lastPopTime > COMBO_WINDOW) comboCount = 0
    }

    private fun updateBubbles(dt: Float, penalize: Boolean) {
        var i = bubbles.size - 1
        while (i >= 0) {
            val b = bubbles[i]
            b.update(dt, W)
            if (b.teleported) {
                fx.sparkle(b.oldX, b.oldY, Color.rgb(150, 255, 255), 6)
                fx.ring(b.x, b.y, b.r * 0.3f, b.r * 1.4f, 0.3f, Color.rgb(150, 255, 255), 10f)
            }
            if (b.y + b.r < -10f) {
                bubbles.removeAt(i)
                if (penalize && b.isColored) {
                    if (comboCount >= 2) fx.text(W / 2f, hudTop + 230f, "Combo perdu", Color.rgb(255, 200, 220), 48f)
                    comboCount = 0
                    mascot.setMood(Mascot.SURPRISED, 0.7f)
                    game.sound.play(game.sound.fx.miss, 0.35f)
                }
            }
            i--
        }
    }

    private fun endLevel(byLives: Boolean) {
        lostByLives = byLives
        setState(ENDING)
        buttons.clear()
        if (byLives) {
            fx.text(W / 2f, H * 0.4f, "PLUS DE VIES !", Color.rgb(255, 90, 90), 96f, 1.4f, 60f)
        } else {
            fx.text(W / 2f, H * 0.4f, "TEMPS ÉCOULÉ !", Color.rgb(255, 230, 80), 96f, 1.2f, 60f)
        }
    }

    private fun finish() {
        for (b in bubbles) {
            if (b.type == BubbleType.BOMB) fx.puff(b.x, b.y, Color.rgb(80, 70, 100)) else fx.burst(b.x, b.y, b.color, b.r)
        }
        bubbles.clear()
        slowTimer = 0f
        game.sound.musicPaused = true
        val won = !lostByLives && score >= level.target
        mascot.size = 95f
        mascot.x = W / 2f
        mascot.y = H * 0.5f
        if (won) {
            starsEarned = level.starsFor(score)
            newBest = game.save.recordWin(level.index, score, starsEarned)
            val next = level.index + 1
            if (next < Levels.COUNT && next / 5 != level.world) game.lastWorld = next / 5
            game.sound.play(game.sound.fx.victory, 1f)
            mascot.setMood(Mascot.HAPPY, 30f)
            setState(WON)
        } else {
            game.sound.play(game.sound.fx.defeat, 1f)
            mascot.setMood(Mascot.SAD, 999f)
            setState(LOST)
        }
    }

    // ---------------- Interactions ----------------

    override fun onTouch(action: Int, x: Float, y: Float, id: Int) {
        if (handleButtons(action, x, y)) return
        if (action != Game.DOWN) return
        when (state) {
            INTRO -> if (stateTime > 0.4f && stateTime < INTRO_TIME - 0.4f) stateTime = INTRO_TIME - 0.4f
            PLAY -> tapAt(x, y)
        }
    }

    private fun tapAt(x: Float, y: Float) {
        var best: Bubble? = null
        var bestD = Float.MAX_VALUE
        for (b in bubbles) {
            if (b.appear < 0.3f) continue
            val d = hypot(x - b.x, y - b.y) / b.r
            if (d < 1.2f && d < bestD) {
                bestD = d
                best = b
            }
        }
        val b = best ?: return
        mascot.lookX = (b.x - mascot.x) / 300f
        mascot.lookY = (b.y - mascot.y) / 300f
        hit(b)
    }

    private fun hit(b: Bubble) {
        when (b.type) {
            BubbleType.BOMB -> {
                bubbles.remove(b)
                bombHit(b)
            }
            BubbleType.CANDY -> {
                if (b.hp > 1) {
                    b.hp--
                    b.hitFlash = 1f
                    fx.puff(b.x, b.y - b.r * 0.6f, Color.rgb(255, 200, 90), 8)
                    fx.text(b.x, b.y - b.r, "Crac !", Color.rgb(255, 210, 120), 50f, 0.6f)
                    game.sound.play(game.sound.fx.crack, 0.9f)
                } else {
                    bubbles.remove(b)
                    popColored(b, 150)
                }
            }
            BubbleType.SEED -> {
                bubbles.remove(b)
                popColored(b, 100)
                for (k in -1..1) {
                    if (bubbles.size >= MAX_BUBBLES) break
                    val mini = Bubble(BubbleType.NORMAL, b.x + k * 40f, b.y, 50f, b.colorIndex, b.color, b.speed * 1.25f)
                    mini.driftVx = k * 420f
                    mini.appear = 0.2f
                    bubbles.add(mini)
                }
            }
            BubbleType.FISH -> {
                bubbles.remove(b)
                popColored(b, 200)
            }
            BubbleType.UFO -> {
                bubbles.remove(b)
                popColored(b, 250)
            }
            BubbleType.STAR -> {
                bubbles.remove(b)
                slowTimer = SLOW_TIME
                score += 50
                bonusFx(b, "RALENTI !", Color.rgb(150, 220, 255))
                game.sound.play(game.sound.fx.bonus, 1f, 0.9f)
            }
            BubbleType.RAINBOW -> {
                bubbles.remove(b)
                score += 50
                bonusFx(b, "ARC-EN-CIEL !", Color.rgb(255, 240, 120))
                rainbowBlast()
            }
            BubbleType.HEART -> {
                bubbles.remove(b)
                lives = min(MAX_LIVES, lives + 1)
                score += 50
                bonusFx(b, "+1 VIE", Color.rgb(255, 120, 170))
                game.sound.play(game.sound.fx.bonus, 1f, 0.8f)
            }
            else -> {
                bubbles.remove(b)
                popColored(b, 100)
            }
        }
    }

    private fun popColored(b: Bubble, base: Int) {
        if (b.colorIndex == comboColor && playTime - lastPopTime < COMBO_WINDOW) {
            comboCount++
        } else {
            comboCount = 1
            comboColor = b.colorIndex
        }
        lastPopTime = playTime
        val mult = min(comboCount, 5)
        val pts = base * mult
        score += pts
        fx.burst(b.x, b.y, b.color, b.r)
        fx.text(b.x, b.y - 20f, "+$pts", if (mult > 1) Color.rgb(255, 235, 90) else Color.WHITE, 60f + mult * 6f)
        game.sound.play(game.sound.fx.pop, 0.9f, 0.92f + 0.08f * min(comboCount - 1, 7) + Random.nextFloat() * 0.08f)
        if (mult >= 2) {
            fx.text(b.x, b.y - 100f, "COMBO x$mult", Gfx.lighten(b.color, 0.2f), 54f + mult * 6f, 1.0f, 120f)
            game.sound.play(game.sound.fx.combo, 0.55f, 0.9f + 0.1f * mult)
            if (mult >= 3) {
                mascot.setMood(Mascot.HAPPY, 1.2f)
                fx.ring(b.x, b.y, b.r, b.r * 2.6f, 0.45f, b.color, 16f)
            }
            if (mult == 5) fx.sparkle(b.x, b.y, Color.rgb(255, 240, 120), 10)
        } else if (Random.nextFloat() < 0.2f) {
            mascot.setMood(Mascot.HAPPY, 0.6f)
        }
    }

    private fun bonusFx(b: Bubble, label: String, color: Int) {
        fx.burst(b.x, b.y, color, b.r)
        fx.sparkle(b.x, b.y, Color.rgb(255, 240, 140), 16)
        fx.text(W / 2f, H * 0.36f, label, color, 92f, 1.3f, 80f)
        mascot.setMood(Mascot.SURPRISED, 0.6f)
        flash = 0.5f
        flashColor = Color.WHITE
    }

    private fun rainbowBlast() {
        game.sound.play(game.sound.fx.bonus, 1f, 1.15f)
        game.sound.play(game.sound.fx.combo, 0.8f, 1.2f)
        var gained = 0
        for (o in bubbles) {
            if (o.type == BubbleType.BOMB) {
                fx.puff(o.x, o.y, Color.rgb(120, 110, 140), 12)
            } else {
                fx.burst(o.x, o.y, o.color, o.r)
                val pts = when (o.type) {
                    BubbleType.FISH -> 200
                    BubbleType.UFO -> 250
                    BubbleType.CANDY -> 150
                    else -> 100
                }
                gained += pts
                fx.text(o.x, o.y, "+$pts", Color.WHITE, 54f)
                if (o.type == BubbleType.HEART) lives = min(MAX_LIVES, lives + 1)
                if (o.type == BubbleType.STAR) slowTimer = SLOW_TIME
            }
        }
        bubbles.clear()
        score += gained
        mascot.setMood(Mascot.HAPPY, 1.5f)
    }

    private fun bombHit(b: Bubble) {
        lives--
        comboCount = 0
        shake = 0.5f
        flash = 0.9f
        flashColor = Color.rgb(255, 40, 60)
        fx.explosion(b.x, b.y)
        fx.text(b.x, b.y - 40f, "BOUM !", Color.rgb(255, 120, 60), 88f, 1.0f, 120f)
        game.sound.play(game.sound.fx.bomb, 1f)
        game.haptic()
        mascot.setMood(Mascot.SAD, 1.6f)
        if (lives <= 0) {
            lives = 0
            endLevel(true)
        }
    }

    // ---------------- Dessin ----------------

    override fun draw(c: Canvas) {
        bg.draw(c, W, H, slowVisual)
        c.save()
        if (shake > 0f) {
            val a = shake * 60f
            c.translate(rnd(-a, a), rnd(-a, a))
        }
        val t = game.time
        for (b in bubbles) BubbleArt.draw(c, b, t)
        val result = state == WON || state == LOST
        if (!result) {
            fx.draw(c)
            mascot.draw(c)
        }
        c.restore()

        if (!result) {
            drawHud(c)
            fx.drawTexts(c)
        }

        if (flash > 0f) {
            Gfx.fill.color = Gfx.alpha(flashColor, (flash * 110).toInt())
            c.drawRect(0f, 0f, W, H, Gfx.fill)
        }
        if (state == INTRO) drawIntro(c)
        if (state == PLAY && goTimer > 0f) {
            val k = 1f - goTimer / 0.9f
            val s = 0.6f + Ease.backOut(min(1f, k * 3f)) * 0.6f + k * 0.4f
            c.save()
            c.translate(W / 2f, H * 0.45f)
            c.scale(s, s)
            Gfx.text(c, "GO !", 0f, 0f, 190f, Color.rgb(255, 235, 80), alpha = ((1f - k) * 255).toInt().coerceIn(0, 255))
            c.restore()
        }
        when (state) {
            PAUSED -> drawPause(c)
            WON -> drawWon(c)
            LOST -> drawLost(c)
        }
        drawButtons(c)
    }

    private fun drawHud(c: Canvas) {
        val top = hudTop
        // score
        Gfx.text(c, Gfx.fmt(shownScore.toInt()), W / 2f, top + 52f, 84f, Color.WHITE)
        // barre de progression vers 3 étoiles
        val bl = 250f
        val br = W - 250f
        val by = top + 128f
        Gfx.roundRect(c, bl - 8f, by - 22f, br + 8f, by + 22f, 22f, Gfx.OUTLINE)
        Gfx.roundRect(c, bl, by - 14f, br, by + 14f, 14f, Gfx.alpha(Color.WHITE, 90))
        val frac = (shownScore / level.star3).coerceIn(0f, 1f)
        if (frac > 0.02f) {
            Gfx.roundRect(c, bl, by - 14f, bl + (br - bl) * frac, by + 14f, 14f, Color.rgb(255, 210, 50))
            Gfx.roundRect(c, bl + 6f, by - 10f, bl + (br - bl) * frac - 6f, by - 3f, 4f, Gfx.alpha(Color.WHITE, 140))
        }
        val marks = intArrayOf(level.target, level.star2, level.star3)
        for ((i, mk) in marks.withIndex()) {
            val mx = bl + (br - bl) * (mk.toFloat() / level.star3)
            val got = shownScore >= mk
            val sz = if (got) 30f + 3f * sin(game.time * 6f + i) else 26f
            Gfx.star(c, mx.coerceAtMost(br - 4f), by, sz, if (got) Color.rgb(255, 215, 0) else Color.rgb(200, 200, 215))
        }
        Gfx.text(c, "Objectif ${Gfx.fmt(level.target)}", W / 2f, by + 54f, 36f, Color.WHITE, outlineScale = 0.22f)

        // chrono
        val tx = W - 90f
        val ty = top + 62f
        val low = timeLeft <= 10f && state == PLAY
        val pulse = if (low) 1f + 0.08f * sin(game.time * 14f) else 1f
        Gfx.fill.color = Gfx.OUTLINE
        c.drawCircle(tx, ty, 62f * pulse, Gfx.fill)
        Gfx.fill.color = Color.WHITE
        c.drawCircle(tx, ty, 54f * pulse, Gfx.fill)
        Gfx.fill.color = if (low) Color.rgb(255, 70, 90) else Color.rgb(80, 200, 255)
        Gfx.rect.set(tx - 46f * pulse, ty - 46f * pulse, tx + 46f * pulse, ty + 46f * pulse)
        c.drawArc(Gfx.rect, -90f, 360f * (timeLeft / level.duration), true, Gfx.fill)
        Gfx.text(c, "${ceil(timeLeft).toInt()}", tx, ty, 50f, Color.WHITE)
        Gfx.text(c, "${level.world + 1}-${level.number}", tx, ty + 92f, 38f, Color.WHITE, outlineScale = 0.22f)

        // vies
        for (i in 0 until max(3, lives)) {
            val hx = 62f + i * 66f
            val hy = top + 168f
            if (i < lives) {
                val beat = if (lives == 1) 1f + 0.12f * sin(game.time * 10f) else 1f
                Gfx.heart(c, hx, hy, 28f * beat, Color.rgb(255, 50, 90))
            } else {
                Gfx.heart(c, hx, hy, 24f, Gfx.alpha(Color.WHITE, 80), Gfx.alpha(Gfx.OUTLINE, 150))
            }
        }

        // combo en cours
        if (comboCount >= 2 && state == PLAY) {
            val remain = (1f - (playTime - lastPopTime) / COMBO_WINDOW).coerceIn(0f, 1f)
            val col = palette[comboColor.coerceIn(0, palette.size - 1)]
            val cy = top + 238f
            val s = 1f + 0.06f * sin(game.time * 12f)
            c.save()
            c.translate(W / 2f, cy)
            c.scale(s, s)
            Gfx.text(c, "COMBO x${min(comboCount, 5)}", 0f, 0f, 62f, col)
            c.restore()
            Gfx.roundRect(c, W / 2f - 150f, cy + 42f, W / 2f + 150f, cy + 56f, 7f, Gfx.alpha(Gfx.OUTLINE, 160))
            Gfx.roundRect(c, W / 2f - 150f, cy + 42f, W / 2f - 150f + 300f * remain, cy + 56f, 7f, col)
        }
        // ralenti
        if (slowTimer > 0f) {
            Gfx.star(c, 60f, top + 240f, 30f, Color.rgb(150, 220, 255), rot = game.time * 3f)
            Gfx.text(c, "${ceil(slowTimer).toInt()}s", 120f, top + 240f, 42f, Color.rgb(200, 240, 255))
        }
    }

    private fun drawIntro(c: Canvas) {
        val t = stateTime
        val inK = Ease.backOut(min(1f, t / 0.45f))
        val outK = if (t > INTRO_TIME - 0.35f) Ease.smooth((t - (INTRO_TIME - 0.35f)) / 0.35f) else 0f
        val cy = H * 0.45f + (1f - inK) * H * 0.6f - outK * H * 0.8f
        val hint = level.number == 1
        val half = if (level.index == 0) 330f else if (hint) 265f else 215f
        val accent = Worlds.accents[level.world]
        Gfx.fill.color = Gfx.alpha(Color.BLACK, (90 * (1f - outK)).toInt())
        c.drawRect(0f, 0f, W, H, Gfx.fill)
        Gfx.panel(c, 70f, cy - half, W - 70f, cy + half, Worlds.panelColors[level.world], accent)
        var y = cy - half + 80f
        Gfx.text(c, "Monde ${level.world + 1} · ${Worlds.names[level.world]}", W / 2f, y, 48f, accent, Color.WHITE, outlineScale = 0.15f)
        y += 95f
        Gfx.text(c, "NIVEAU ${level.world + 1}-${level.number}", W / 2f, y, 92f, Color.WHITE)
        y += 100f
        Gfx.star(c, W / 2f - 260f, y, 36f, Color.rgb(255, 215, 0))
        Gfx.text(c, "Objectif : ${Gfx.fmt(level.target)}", W / 2f + 30f, y, 58f, Gfx.OUTLINE, Color.WHITE, outlineScale = 0f)
        y += 70f
        Gfx.text(c, "${level.duration.toInt()} secondes", W / 2f, y, 44f, Gfx.alpha(Gfx.OUTLINE, 200), Color.WHITE, outlineScale = 0f)
        if (hint) {
            y += 100f
            val sp = Worlds.specialType(level.world)
            val demo = Bubble(sp, W / 2f - 330f, y, 54f, 0, palette[0], 0f)
            demo.appear = 1f
            demo.age = game.time
            demo.amp = 0f
            BubbleArt.draw(c, demo, game.time)
            Gfx.text(c, "Nouveau : ${Worlds.specialNames[level.world]}", W / 2f + 40f, y - 26f, 44f, accent, Color.WHITE, outlineScale = 0.15f)
            Gfx.text(c, Worlds.specialHints[level.world], W / 2f + 40f, y + 28f, 36f, Gfx.OUTLINE, outlineScale = 0f)
            if (level.index == 0) {
                y += 135f
                val bomb = Bubble(BubbleType.BOMB, W / 2f - 330f, y, 46f, 0, Color.BLACK, 0f)
                bomb.appear = 1f
                bomb.amp = 0f
                BubbleArt.draw(c, bomb, game.time)
                Gfx.text(c, "Évite les bombes !", W / 2f + 40f, y, 46f, Color.rgb(230, 40, 70), Color.WHITE, outlineScale = 0.15f)
            }
        }
    }

    private fun drawPause(c: Canvas) {
        Gfx.fill.color = Gfx.alpha(Color.rgb(20, 8, 40), 150)
        c.drawRect(0f, 0f, W, H, Gfx.fill)
        val cy = H * 0.5f
        Gfx.panel(c, 120f, cy - 400f, W - 120f, cy + 500f, Worlds.panelColors[level.world], Worlds.accents[level.world])
        Gfx.text(c, "PAUSE", W / 2f, cy - 300f, 110f, Color.WHITE, Worlds.accents[level.world])
    }

    private fun starPanelY(): Float = H * 0.5f - 410f

    private fun drawResultPanel(c: Canvas, title: String, titleColor: Int) {
        Gfx.fill.color = Gfx.alpha(Color.rgb(20, 8, 40), 140)
        c.drawRect(0f, 0f, W, H, Gfx.fill)
        val cy = H * 0.5f
        Gfx.panel(c, 70f, cy - 710f, W - 70f, cy + 200f, Worlds.panelColors[level.world], Worlds.accents[level.world])
        val k = Ease.elasticOut(min(1f, stateTime / 0.9f))
        c.save()
        c.translate(W / 2f, cy - 615f)
        c.scale(k, k)
        c.rotate(sin(game.time * 2f) * 3f)
        Gfx.text(c, title, 0f, 0f, 120f, titleColor)
        c.restore()
    }

    private fun drawWon(c: Canvas) {
        drawResultPanel(c, "BRAVO !", Color.rgb(255, 220, 60))
        val sy = starPanelY()
        for (i in 0 until 3) {
            val sx = W / 2f + (i - 1) * 210f
            val yy = sy - (if (i == 1) 30f else 0f)
            val size = if (i == 1) 92f else 76f
            Gfx.star(c, sx, yy, size, Gfx.alpha(Color.WHITE, 120), Gfx.alpha(Gfx.OUTLINE, 160))
            if (i < starsShown) {
                val appearAt = 0.6f + i * 0.45f
                val k = Ease.elasticOut(min(1f, (stateTime - appearAt) / 0.6f))
                Gfx.star(c, sx, yy, size * k, Color.rgb(255, 215, 0), rot = sin(game.time * 3f + i) * 0.1f)
            }
        }
        val cy = H * 0.5f
        val shown = (score * min(1f, stateTime / 1.2f)).toInt()
        Gfx.text(c, "Score : ${Gfx.fmt(shown)}", W / 2f, cy - 260f, 70f, Color.WHITE)
        if (newBest && stateTime > 1.3f) {
            val s = 1f + 0.08f * sin(game.time * 8f)
            c.save()
            c.translate(W / 2f, cy - 175f)
            c.scale(s, s)
            Gfx.text(c, "Nouveau record !", 0f, 0f, 52f, Color.rgb(255, 120, 200), Color.WHITE)
            c.restore()
        } else {
            Gfx.text(c, "Meilleur : ${Gfx.fmt(game.save.best(level.index))}", W / 2f, cy - 175f, 46f, Gfx.OUTLINE, outlineScale = 0f)
        }
        if (level.index + 1 >= Levels.COUNT && stateTime > 1.5f) {
            Gfx.text(c, "Tu as fini tous les mondes !", W / 2f, cy + 165f, 46f, Worlds.accents[level.world], Color.WHITE, outlineScale = 0.15f)
        }
        mascot.x = W / 2f
        mascot.y = cy + 30f
        mascot.draw(c)
        fx.draw(c)
        fx.drawTexts(c)
    }

    private fun drawLost(c: Canvas) {
        drawResultPanel(c, "OH NON...", Color.rgb(120, 190, 255))
        val cy = H * 0.5f
        val reason = if (lostByLives) "Plus de vies !" else "Objectif non atteint"
        Gfx.text(c, reason, W / 2f, cy - 420f, 64f, Color.rgb(255, 90, 110), Color.WHITE, outlineScale = 0.15f)
        Gfx.text(c, "Score : ${Gfx.fmt(score)}", W / 2f, cy - 300f, 66f, Color.WHITE)
        Gfx.text(c, "Objectif : ${Gfx.fmt(level.target)}", W / 2f, cy - 210f, 48f, Gfx.OUTLINE, outlineScale = 0f)
        mascot.x = W / 2f
        mascot.y = cy + 20f
        mascot.draw(c)
        fx.draw(c)
        fx.drawTexts(c)
    }
}
