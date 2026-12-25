package com.starvoyager.game.data

import android.content.Context
import android.content.SharedPreferences

class HighScoreManager(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("star_voyager_prefs", Context.MODE_PRIVATE)

    fun getBestRank(): Int = prefs.getInt(KEY_BEST_RANK, 12)
    fun getTotalWins(): Int = prefs.getInt(KEY_TOTAL_WINS, 0)
    fun getBestTimeMs(): Long = prefs.getLong(KEY_BEST_TIME_MS, 0L)

    fun getCredits(): Int = prefs.getInt(KEY_CREDITS, 300)
    fun setCredits(value: Int) = prefs.edit().putInt(KEY_CREDITS, value.coerceAtLeast(0)).apply()

    fun getSpeedLevel(): Int = prefs.getInt(KEY_SPEED_LV, 1)
    fun setSpeedLevel(lv: Int) = prefs.edit().putInt(KEY_SPEED_LV, lv.coerceIn(1, 5)).apply()

    fun getHandlingLevel(): Int = prefs.getInt(KEY_HANDLING_LV, 1)
    fun setHandlingLevel(lv: Int) = prefs.edit().putInt(KEY_HANDLING_LV, lv.coerceIn(1, 5)).apply()

    fun getNitroLevel(): Int = prefs.getInt(KEY_NITRO_LV, 1)
    fun setNitroLevel(lv: Int) = prefs.edit().putInt(KEY_NITRO_LV, lv.coerceIn(1, 5)).apply()

    fun getArmorLevel(): Int = prefs.getInt(KEY_ARMOR_LV, 1)
    fun setArmorLevel(lv: Int) = prefs.edit().putInt(KEY_ARMOR_LV, lv.coerceIn(1, 5)).apply()

    fun getSelectedPaintIndex(): Int = prefs.getInt(KEY_PAINT, 0)
    fun setSelectedPaintIndex(idx: Int) = prefs.edit().putInt(KEY_PAINT, idx).apply()

    fun getSelectedTrackIndex(): Int = prefs.getInt(KEY_TRACK, 0)
    fun setSelectedTrackIndex(idx: Int) = prefs.edit().putInt(KEY_TRACK, idx).apply()

    fun saveRaceResult(rank: Int, raceTimeMs: Long, earnedCredits: Int): Boolean {
        val currentBestRank = getBestRank()
        val currentBestTime = getBestTimeMs()
        val isNewRecord = (currentBestTime == 0L || raceTimeMs < currentBestTime) && rank <= 3
        val wins = getTotalWins() + if (rank == 1) 1 else 0
        prefs.edit().apply {
            if (rank < currentBestRank) putInt(KEY_BEST_RANK, rank)
            if (currentBestTime == 0L || raceTimeMs < currentBestTime) putLong(KEY_BEST_TIME_MS, raceTimeMs)
            putInt(KEY_TOTAL_WINS, wins)
            putInt(KEY_CREDITS, getCredits() + earnedCredits)
            apply()
        }
        return isNewRecord
    }

    companion object {
        private const val KEY_BEST_RANK = "best_rank"
        private const val KEY_TOTAL_WINS = "total_wins"
        private const val KEY_BEST_TIME_MS = "best_time_ms"
        private const val KEY_CREDITS = "space_credits"
        private const val KEY_SPEED_LV = "upgrade_speed"
        private const val KEY_HANDLING_LV = "upgrade_handling"
        private const val KEY_NITRO_LV = "upgrade_nitro"
        private const val KEY_ARMOR_LV = "upgrade_armor"
        private const val KEY_PAINT = "car_paint"
        private const val KEY_TRACK = "selected_track"
    }
}
