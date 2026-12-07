package com.popparty.game

import android.graphics.Color
import kotlin.math.roundToInt

/** Paramètres d'un niveau. */
class LevelDef(
    val index: Int,
    val world: Int,
    val number: Int,
    val duration: Float,
    val target: Int,
    val spawnInterval: Float,
    val speedMin: Float,
    val speedMax: Float,
    val bombChance: Float,
    val bonusChance: Float,
    val specialChance: Float,
    val colors: Int,
    val burstChance: Float
) {
    val star2: Int = ((target * 1.5f) / 100f).roundToInt() * 100
    val star3: Int = target * 2

    fun starsFor(score: Int): Int = when {
        score >= star3 -> 3
        score >= star2 -> 2
        score >= target -> 1
        else -> 0
    }
}

/** Les 20 niveaux, générés avec une difficulté progressive. */
object Levels {
    const val COUNT = 20

    val all: List<LevelDef> = List(COUNT) { build(it) }

    private fun build(i: Int): LevelDef {
        val world = i / 5
        val sub = i % 5
        val t = i / (COUNT - 1f)
        val duration = floatArrayOf(60f, 68f, 75f, 82f, 90f)[sub]
        val interval = 0.85f - 0.019f * i
        val speedMin = 250f + 15f * i
        val speedMax = speedMin + 110f + 3f * i
        val bomb = 0.06f + 0.011f * i
        val bonus = 0.055f
        val special = 0.08f + 0.02f * sub + 0.01f * world
        val colors = when {
            i < 4 -> 3
            i < 10 -> 4
            else -> 5
        }
        val burst = 0.08f + 0.022f * i
        val expected = duration / interval * (1f + burst)
        val normalShare = 1f - bomb - bonus
        val raw = expected * normalShare * 100f * (0.5f - 0.1f * t)
        val target = (raw / 100f).roundToInt() * 100
        return LevelDef(
            i, world, sub + 1, duration, target, interval, speedMin, speedMax,
            bomb, bonus, special, colors, burst
        )
    }
}

/** Données des 4 mondes : noms, couleurs, nouvel élément. */
object Worlds {
    val names = arrayOf("Bonbons", "Océan", "Jungle", "Espace")

    val palettes: Array<IntArray> = arrayOf(
        intArrayOf(
            Color.rgb(255, 63, 164), Color.rgb(255, 210, 63), Color.rgb(63, 224, 176),
            Color.rgb(180, 76, 255), Color.rgb(255, 122, 47)
        ),
        intArrayOf(
            Color.rgb(0, 229, 255), Color.rgb(255, 94, 126), Color.rgb(255, 225, 77),
            Color.rgb(77, 255, 136), Color.rgb(160, 110, 255)
        ),
        intArrayOf(
            Color.rgb(168, 255, 46), Color.rgb(255, 59, 59), Color.rgb(255, 159, 28),
            Color.rgb(255, 240, 58), Color.rgb(255, 79, 216)
        ),
        intArrayOf(
            Color.rgb(255, 46, 196), Color.rgb(46, 240, 255), Color.rgb(255, 233, 59),
            Color.rgb(91, 255, 107), Color.rgb(255, 138, 46)
        )
    )

    /** Couleur principale de chaque monde (carte, panneaux). */
    val accents = intArrayOf(
        Color.rgb(255, 79, 184), Color.rgb(20, 170, 255),
        Color.rgb(60, 200, 80), Color.rgb(150, 80, 255)
    )

    val panelColors = intArrayOf(
        Color.rgb(255, 236, 248), Color.rgb(228, 246, 255),
        Color.rgb(236, 255, 226), Color.rgb(236, 228, 255)
    )

    val specialNames = arrayOf("Bulle caramel", "Bulle poisson", "Bulle graine", "Bulle OVNI")
    val specialHints = arrayOf(
        "Tape-la 2 fois pour la casser !",
        "Elle nage en zigzag !",
        "Elle se divise en 3 petites bulles !",
        "Elle se téléporte, sois rapide !"
    )

    fun specialType(world: Int): Int = BubbleType.CANDY + world
}
