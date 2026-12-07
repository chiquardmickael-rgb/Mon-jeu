package com.popparty.game

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import kotlin.math.max

/**
 * Cœur du jeu : gère les scènes, les transitions, la mise à l'échelle et les ressources partagées.
 * Tout est dessiné dans un repère virtuel de 1080 unités de large ; la hauteur dépend de l'écran.
 */
class Game(val context: Context) {

    companion object {
        const val DOWN = 0
        const val MOVE = 1
        const val UP = 2
        const val CANCEL = 3
        const val BACK = 4
        const val VW = 1080f
    }

    val save = Save(context)
    val sound = SoundEngine()

    var onHaptic: (() -> Unit)? = null
    var onExit: (() -> Unit)? = null

    var hasSize = false
        private set
    var scale = 1f
        private set
    var W = VW
        private set
    var H = 1920f
        private set
    var safeTop = 50f
        private set
    var safeBottom = 40f
        private set

    private var insetTopPx = 0
    private var insetBottomPx = 0

    var time = 0f
        private set
    var lastWorld = 0

    private var scene: Scene? = null
    private var pending: (() -> Scene)? = null
    private var fade = 1f
    private var fadingOut = false

    init {
        sound.musicOn = save.musicOn
        sound.sfxOn = save.sfxOn
        lastWorld = (save.unlocked / 5).coerceIn(0, 3)
    }

    fun setSize(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        scale = w / VW
        W = VW
        H = h / scale
        hasSize = true
        updateSafe()
        scene?.layout()
    }

    fun setInsets(topPx: Int, bottomPx: Int) {
        insetTopPx = topPx
        insetBottomPx = bottomPx
        updateSafe()
        scene?.layout()
    }

    private fun updateSafe() {
        safeTop = max(insetTopPx / scale + 18f, 56f)
        safeBottom = max(insetBottomPx / scale + 18f, 48f)
    }

    /** Change de scène avec un fondu. */
    fun goTo(factory: () -> Scene) {
        if (pending != null) return
        pending = factory
        fadingOut = true
    }

    fun update(dt: Float) {
        time += dt
        if (scene == null) {
            scene = TitleScene(this).also { it.layout(); it.enter() }
            fade = 1f
        }
        if (fadingOut) {
            fade += dt * 4.5f
            if (fade >= 1f) {
                fade = 1f
                val f = pending
                pending = null
                fadingOut = false
                if (f != null) scene = f().also { it.layout(); it.enter() }
            }
        } else if (fade > 0f) {
            fade -= dt * 3.5f
            if (fade < 0f) fade = 0f
        }
        scene?.update(dt)
    }

    fun draw(c: Canvas) {
        c.drawColor(Color.BLACK)
        c.save()
        c.scale(scale, scale)
        scene?.draw(c)
        if (fade > 0f) {
            Gfx.fill.shader = null
            Gfx.fill.color = Color.argb((fade * 255).toInt().coerceIn(0, 255), 46, 14, 70)
            c.drawRect(0f, 0f, W, H, Gfx.fill)
        }
        c.restore()
    }

    fun touch(action: Int, x: Float, y: Float, id: Int) {
        if (fadingOut) return
        val s = scene ?: return
        if (action == BACK) s.onBack() else s.onTouch(action, x / scale, y / scale, id)
    }

    fun onAppPaused() {
        scene?.onAppPaused()
    }

    fun toggleMusic() {
        sound.musicOn = !sound.musicOn
        save.musicOn = sound.musicOn
    }

    fun toggleSfx() {
        sound.sfxOn = !sound.sfxOn
        save.sfxOn = sound.sfxOn
    }

    fun click() {
        sound.play(sound.fx.click, 0.7f)
    }

    fun haptic() {
        onHaptic?.invoke()
    }

    fun exit() {
        onExit?.invoke()
    }
}
