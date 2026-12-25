package com.starvoyager.game.data

import android.content.Context
import android.content.SharedPreferences

class HighScoreManager(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("star_voyager_prefs", Context.MODE_PRIVATE)

    fun getHighScore(): Int = prefs.getInt(KEY_HIGH_SCORE, 0)

    fun getBestDistance(): Int = prefs.getInt(KEY_BEST_DISTANCE, 0)

    fun getBestPlanets(): Int = prefs.getInt(KEY_BEST_PLANETS, 0)

    fun saveRunStats(score: Int, distanceKm: Int, planetsCrossed: Int): Boolean {
        val currentHigh = getHighScore()
        val isNewHigh = score > currentHigh
        prefs.edit().apply {
            if (isNewHigh) putInt(KEY_HIGH_SCORE, score)
            if (distanceKm > getBestDistance()) putInt(KEY_BEST_DISTANCE, distanceKm)
            if (planetsCrossed > getBestPlanets()) putInt(KEY_BEST_PLANETS, planetsCrossed)
            apply()
        }
        return isNewHigh
    }

    companion object {
        private const val KEY_HIGH_SCORE = "high_score"
        private const val KEY_BEST_DISTANCE = "best_distance"
        private const val KEY_BEST_PLANETS = "best_planets"
    }
}
