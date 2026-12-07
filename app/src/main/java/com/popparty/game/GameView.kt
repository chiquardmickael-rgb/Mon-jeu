package com.popparty.game

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.WindowInsets

/**
 * SurfaceView qui fait tourner la boucle de jeu dans son propre thread.
 * Les événements tactiles sont mis en file d'attente puis traités par le thread de jeu.
 */
@SuppressLint("ViewConstructor")
class GameView(context: Context) : SurfaceView(context), SurfaceHolder.Callback, Runnable {

    val game = Game(context.applicationContext)

    private val lock = Any()
    private val events = ArrayList<FloatArray>()
    private var thread: Thread? = null
    @Volatile private var running = false
    private var hasSurface = false
    private var isResumedState = false

    init {
        holder.addCallback(this)
        isFocusable = true
        keepScreenOn = true
        game.onHaptic = { post { performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) } }
        game.onExit = { post { (context as? Activity)?.finish() } }
        setOnApplyWindowInsetsListener { _, insets ->
            readInsets(insets)
            insets
        }
    }

    private fun readInsets(insets: WindowInsets) {
        var top = 0
        var bottom = 0
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            insets.displayCutout?.let {
                top = it.safeInsetTop
                bottom = it.safeInsetBottom
            }
        }
        synchronized(lock) { game.setInsets(top, bottom) }
    }

    // ---------------- Cycle de vie ----------------

    fun resumeGame() {
        isResumedState = true
        game.sound.start()
        startIfReady()
    }

    fun pauseGame() {
        isResumedState = false
        stopThread()
        synchronized(lock) { game.onAppPaused() }
        game.sound.stop()
    }

    fun backPressed() {
        pushEvent(Game.BACK, 0f, 0f, 0)
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        hasSurface = true
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        synchronized(lock) { game.setSize(width, height) }
        startIfReady()
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        hasSurface = false
        stopThread()
    }

    private fun startIfReady() {
        if (hasSurface && isResumedState && !running && game.hasSize) {
            running = true
            thread = Thread(this, "PopGame").also { it.start() }
        }
    }

    private fun stopThread() {
        running = false
        val t = thread ?: return
        var retry = true
        while (retry) {
            try {
                t.join()
                retry = false
            } catch (_: InterruptedException) {
            }
        }
        thread = null
    }

    // ---------------- Boucle de jeu ----------------

    override fun run() {
        var last = System.nanoTime()
        val local = ArrayList<FloatArray>()
        while (running) {
            val now = System.nanoTime()
            var dt = (now - last) / 1_000_000_000f
            last = now
            if (dt > 0.05f) dt = 0.05f
            if (dt < 0f) dt = 0f

            synchronized(events) {
                local.addAll(events)
                events.clear()
            }
            synchronized(lock) {
                for (e in local) game.touch(e[0].toInt(), e[1], e[2], e[3].toInt())
                local.clear()
                game.update(dt)
            }

            var canvas: Canvas? = null
            try {
                canvas = holder.lockHardwareCanvas()
            } catch (_: Exception) {
            }
            if (canvas == null) {
                try {
                    Thread.sleep(8)
                } catch (_: InterruptedException) {
                }
                continue
            }
            try {
                synchronized(lock) { game.draw(canvas) }
            } finally {
                try {
                    holder.unlockCanvasAndPost(canvas)
                } catch (_: Exception) {
                }
            }
        }
    }

    // ---------------- Entrées tactiles ----------------

    private fun pushEvent(type: Int, x: Float, y: Float, id: Int) {
        synchronized(events) {
            if (events.size < 200) events.add(floatArrayOf(type.toFloat(), x, y, id.toFloat()))
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex
                pushEvent(Game.DOWN, e.getX(i), e.getY(i), e.getPointerId(i))
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until e.pointerCount) {
                    pushEvent(Game.MOVE, e.getX(i), e.getY(i), e.getPointerId(i))
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val i = e.actionIndex
                pushEvent(Game.UP, e.getX(i), e.getY(i), e.getPointerId(i))
            }
            MotionEvent.ACTION_CANCEL -> pushEvent(Game.CANCEL, 0f, 0f, 0)
        }
        return true
    }
}
