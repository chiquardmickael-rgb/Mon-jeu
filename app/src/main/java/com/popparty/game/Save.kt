package com.popparty.game

import android.content.Context

/** Sauvegarde locale : niveaux débloqués, étoiles, meilleurs scores et réglages du son. */
class Save(context: Context) {

    private val prefs = context.getSharedPreferences("pop_party_save", Context.MODE_PRIVATE)

    /** Index (0..19) du plus haut niveau débloqué. */
    var unlocked: Int
        get() = prefs.getInt("unlocked", 0).coerceIn(0, Levels.COUNT - 1)
        set(v) {
            prefs.edit().putInt("unlocked", v.coerceIn(0, Levels.COUNT - 1)).apply()
        }

    var musicOn: Boolean
        get() = prefs.getBoolean("music", true)
        set(v) {
            prefs.edit().putBoolean("music", v).apply()
        }

    var sfxOn: Boolean
        get() = prefs.getBoolean("sfx", true)
        set(v) {
            prefs.edit().putBoolean("sfx", v).apply()
        }

    fun stars(level: Int): Int = prefs.getInt("stars_$level", 0)

    fun best(level: Int): Int = prefs.getInt("best_$level", 0)

    fun totalStars(): Int {
        var t = 0
        for (i in 0 until Levels.COUNT) t += stars(i)
        return t
    }

    /**
     * Enregistre le résultat d'un niveau gagné.
     * Retourne true si c'est un nouveau meilleur score.
     */
    fun recordWin(level: Int, score: Int, stars: Int): Boolean {
        val e = prefs.edit()
        val newBest = score > best(level)
        if (newBest) e.putInt("best_$level", score)
        if (stars > stars(level)) e.putInt("stars_$level", stars)
        if (level + 1 < Levels.COUNT && unlocked < level + 1) e.putInt("unlocked", level + 1)
        e.apply()
        return newBest
    }
}
