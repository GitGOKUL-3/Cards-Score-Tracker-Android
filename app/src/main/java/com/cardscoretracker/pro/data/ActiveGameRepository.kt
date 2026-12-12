package com.cardscoretracker.pro.data

import android.content.Context
import android.content.SharedPreferences
import com.cardscoretracker.pro.viewmodel.GameState
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Persists active (in-progress) game state using SharedPreferences and kotlinx.serialization.
 * Allows users to resume an ongoing match if the app process is terminated or swiped away.
 */
object ActiveGameRepository {

    private const val PREFS_NAME = "card_score_active_game_prefs"
    private const val KEY_ACTIVE_GAME = "active_game_state_json"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Serializes and saves the active [GameState] to SharedPreferences.
     * Clears storage if the game is already completed or has no players.
     */
    fun saveActiveGame(context: Context, state: GameState) {
        if (state.isGameOver || state.players.isEmpty()) {
            clearActiveGame(context)
            return
        }
        try {
            val jsonString = json.encodeToString(state)
            prefs(context).edit().putString(KEY_ACTIVE_GAME, jsonString).apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Loads and deserializes the saved active [GameState] safely.
     * Returns `null` if no active game exists, or if deserialization fails / game is completed.
     */
    fun loadActiveGame(context: Context): GameState? {
        val raw = prefs(context).getString(KEY_ACTIVE_GAME, null) ?: return null
        if (raw.isBlank()) return null
        return try {
            val state = json.decodeFromString<GameState>(raw)
            if (state.isGameOver || state.players.isEmpty()) {
                clearActiveGame(context)
                null
            } else {
                state
            }
        } catch (e: Exception) {
            e.printStackTrace()
            clearActiveGame(context)
            null
        }
    }

    /**
     * Removes the active game entry from SharedPreferences.
     */
    fun clearActiveGame(context: Context) {
        prefs(context).edit().remove(KEY_ACTIVE_GAME).apply()
    }
}
