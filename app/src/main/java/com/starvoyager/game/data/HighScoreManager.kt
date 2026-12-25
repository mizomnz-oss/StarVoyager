package com.starvoyager.game.data

import android.content.Context
import android.content.SharedPreferences

class HighScoreManager(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("star_voyager_prefs", Context.MODE_PRIVATE)

    fun getHighScore(): Int = prefs.getInt(KEY_HIGH_SCORE, 0)
    fun getBestDistance(): Int = prefs.getInt(KEY_BEST_DISTANCE, 0)
    fun getBestPlanets(): Int = prefs.getInt(KEY_BEST_PLANETS, 0)

    fun getCredits(): Int = prefs.getInt(KEY_CREDITS, 250)
    fun setCredits(value: Int) {
        prefs.edit().putInt(KEY_CREDITS, value.coerceAtLeast(0)).apply()
    }

    fun getEngineLevel(): Int = prefs.getInt(KEY_ENGINE_LV, 1)
    fun setEngineLevel(lv: Int) = prefs.edit().putInt(KEY_ENGINE_LV, lv.coerceIn(1, 5)).apply()

    fun getShieldLevel(): Int = prefs.getInt(KEY_SHIELD_LV, 1)
    fun setShieldLevel(lv: Int) = prefs.edit().putInt(KEY_SHIELD_LV, lv.coerceIn(1, 5)).apply()

    fun getWeaponLevel(): Int = prefs.getInt(KEY_WEAPON_LV, 1)
    fun setWeaponLevel(lv: Int) = prefs.edit().putInt(KEY_WEAPON_LV, lv.coerceIn(1, 5)).apply()

    fun getBoostLevel(): Int = prefs.getInt(KEY_BOOST_LV, 1)
    fun setBoostLevel(lv: Int) = prefs.edit().putInt(KEY_BOOST_LV, lv.coerceIn(1, 5)).apply()

    fun saveRunStats(score: Int, distanceKm: Int, planetsCrossed: Int, earnedCredits: Int): Boolean {
        val currentHigh = getHighScore()
        val isNewHigh = score > currentHigh
        val newCredits = getCredits() + earnedCredits
        prefs.edit().apply {
            if (isNewHigh) putInt(KEY_HIGH_SCORE, score)
            if (distanceKm > getBestDistance()) putInt(KEY_BEST_DISTANCE, distanceKm)
            if (planetsCrossed > getBestPlanets()) putInt(KEY_BEST_PLANETS, planetsCrossed)
            putInt(KEY_CREDITS, newCredits)
            apply()
        }
        return isNewHigh
    }

    companion object {
        private const val KEY_HIGH_SCORE = "high_score"
        private const val KEY_BEST_DISTANCE = "best_distance"
        private const val KEY_BEST_PLANETS = "best_planets"
        private const val KEY_CREDITS = "space_credits"
        private const val KEY_ENGINE_LV = "upgrade_engine"
        private const val KEY_SHIELD_LV = "upgrade_shield"
        private const val KEY_WEAPON_LV = "upgrade_weapon"
        private const val KEY_BOOST_LV = "upgrade_boost"
    }
}
