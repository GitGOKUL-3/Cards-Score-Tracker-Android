package com.cardscoretracker.pro.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cardscoretracker.pro.data.ActiveGameRepository
import com.cardscoretracker.pro.data.GameWithRoundsAndScores
import com.cardscoretracker.pro.data.PlayerNameRepository
import com.cardscoretracker.pro.data.ThemePreferences
import com.cardscoretracker.pro.data.mapper.toGameWithRoundsAndScores
import com.cardscoretracker.pro.data.repository.GameRepository
import com.cardscoretracker.pro.data.repository.GameRepositoryFactory
import com.cardscoretracker.pro.model.Game
import com.cardscoretracker.pro.model.GameMode
import com.cardscoretracker.pro.model.Player
import com.cardscoretracker.pro.model.PlayerScore
import com.cardscoretracker.pro.model.Round
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.util.Date

@Serializable
data class GameState(
    val currentGameId: String = "",
    val gameMode: GameMode = GameMode.MODE_240,
    val players: List<Player> = emptyList(),
    val currentRound: Int = 1,
    val totalRounds: Int = 0, // 0 = unlimited (240 mode)
    val roundInputs: Map<Int, String> = emptyMap(), // playerId -> input string
    val chanceUsedThisRound: Set<Int> = emptySet(), // playerIds who used chance this round
    val isGameOver: Boolean = false,
    val loserName: String = "",
    val loserMessage: String = "",
    val roundHistory: List<RoundRecord> = emptyList(),
    val showLoserDialog: Boolean = false
)

@Serializable
data class RoundRecord(
    val roundNumber: Int = 0,
    val scores: Map<String, Int> = emptyMap(), // playerName -> score for this round
    val isDoubled: Boolean = false
)

class GameViewModel @JvmOverloads constructor(
    application: Application,
    private val repository: GameRepository = GameRepositoryFactory.getRepository()
) : AndroidViewModel(application) {

    private val _gameState = MutableStateFlow(GameState())
    val gameState: StateFlow<GameState> = _gameState.asStateFlow()

    // Saved active game state for resume feature
    private val _savedActiveGame = MutableStateFlow<GameState?>(null)
    val savedActiveGame: StateFlow<GameState?> = _savedActiveGame.asStateFlow()

    // Previously used player names for autocomplete suggestions
    private val _savedPlayerNames = MutableStateFlow<List<String>>(emptyList())
    val savedPlayerNames: StateFlow<List<String>> = _savedPlayerNames.asStateFlow()

    // Theme preference
    private val _isDarkTheme = MutableStateFlow(ThemePreferences.isDarkTheme(application))
    val isDarkTheme: StateFlow<Boolean> = _isDarkTheme.asStateFlow()

    // Reactive stream from Firestore converted to StateFlow
    val allGames: StateFlow<List<Game>> = repository.getAllGames()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    init {
        _savedPlayerNames.value = PlayerNameRepository.getSavedNames(application)
        _savedActiveGame.value = ActiveGameRepository.loadActiveGame(application)
    }

    fun toggleTheme() {
        val newValue = !_isDarkTheme.value
        _isDarkTheme.value = newValue
        ThemePreferences.setDarkTheme(getApplication(), newValue)
    }

    private fun persistActiveGameState(state: GameState = _gameState.value) {
        if (state.isGameOver || state.players.isEmpty()) {
            ActiveGameRepository.clearActiveGame(getApplication())
            _savedActiveGame.value = null
        } else {
            ActiveGameRepository.saveActiveGame(getApplication(), state)
        }
    }

    // ─── Active Game Management ──────────────────────────────────────────────

    fun resumeSavedGame() {
        val saved = _savedActiveGame.value ?: return
        _gameState.value = saved
        _savedActiveGame.value = null
    }

    fun discardSavedGame() {
        ActiveGameRepository.clearActiveGame(getApplication())
        _savedActiveGame.value = null
    }

    fun exitCurrentGame() {
        ActiveGameRepository.clearActiveGame(getApplication())
        _savedActiveGame.value = null
        _gameState.value = GameState()
    }

    // ─── Setup ───────────────────────────────────────────────────────────────

    fun startGame(mode: GameMode, playerNames: List<String>) {
        val players = playerNames.mapIndexed { index, name ->
            Player(id = index, name = name)
        }
        val totalRounds = when (mode) {
            GameMode.MODE_7S -> 7
            GameMode.MODE_5S -> 5
            GameMode.MODE_240 -> 0
        }

        val newGameState = GameState(
            currentGameId = "",
            gameMode = mode,
            players = players,
            currentRound = 1,
            totalRounds = totalRounds,
            roundInputs = players.associate { it.id to "" }
        )
        _gameState.value = newGameState
        _savedActiveGame.value = null
        persistActiveGameState(newGameState)

        // Asynchronously initialize the game in Firestore
        viewModelScope.launch {
            val initialGame = Game(
                gameMode = mode,
                playerNames = playerNames,
                totalRounds = totalRounds,
                createdAt = Date()
            )
            val gameId = repository.createGame(initialGame)
            val updatedState = _gameState.value.copy(currentGameId = gameId)
            _gameState.value = updatedState
            persistActiveGameState(updatedState)
        }
    }

    // ─── Input Handling ───────────────────────────────────────────────────────

    fun updateRoundInput(playerId: Int, value: String) {
        val current = _gameState.value
        val updated = current.copy(
            roundInputs = current.roundInputs + (playerId to value)
        )
        _gameState.value = updated
        persistActiveGameState(updated)
    }

    // ─── Chance (240 Mode only) ───────────────────────────────────────────────

    fun useChance(playerId: Int) {
        val current = _gameState.value
        if (current.gameMode != GameMode.MODE_240) return
        val player = current.players.find { it.id == playerId } ?: return
        if (player.chances >= 3) return
        // Don't allow if chance already used this round for this player
        if (current.chanceUsedThisRound.contains(playerId)) return

        // Mark chance used this round and auto-set score input to "20"
        val updated = current.copy(
            chanceUsedThisRound = current.chanceUsedThisRound + playerId,
            roundInputs = current.roundInputs + (playerId to "20")
        )
        _gameState.value = updated
        persistActiveGameState(updated)
    }

    /**
     * Cancels an active chance used this round by a specific player and resets their score input.
     */
    fun cancelChance(playerId: Int) {
        val current = _gameState.value
        val updated = current.copy(
            chanceUsedThisRound = current.chanceUsedThisRound - playerId,
            roundInputs = current.roundInputs + (playerId to "")
        )
        _gameState.value = updated
        persistActiveGameState(updated)
    }

    /**
     * Clears all score inputs for the current round and undoes any chance usage.
     */
    fun resetCurrentRoundData() {
        val current = _gameState.value
        val updated = current.copy(
            roundInputs = current.players.associate { it.id to "" },
            chanceUsedThisRound = emptySet()
        )
        _gameState.value = updated
        persistActiveGameState(updated)
    }

    // ─── Submit Round ─────────────────────────────────────────────────────────

    fun submitRound() {
        val current = _gameState.value
        val inputs = current.roundInputs

        // Validate all inputs are filled
        val allFilled = current.players.all { p ->
            inputs[p.id]?.isNotBlank() == true && inputs[p.id]?.toIntOrNull() != null
        }
        if (!allFilled) return

        val roundNumber = current.currentRound
        val isDoubled = isRoundDoubled(current.gameMode, roundNumber, current.totalRounds)

        // Calculate scores for this round
        val roundScores = mutableMapOf<String, Int>()
        val updatedPlayers = current.players.map { player ->
            val rawScore = inputs[player.id]!!.toInt()
            val actualScore = if (isDoubled) rawScore * 2 else rawScore
            roundScores[player.name] = actualScore
            val usedChance = current.chanceUsedThisRound.contains(player.id)
            player.copy(
                totalScore = player.totalScore + actualScore,
                chances = if (usedChance) player.chances + 1 else player.chances
            )
        }

        val roundRecord = RoundRecord(
            roundNumber = roundNumber,
            scores = roundScores,
            isDoubled = isDoubled
        )

        val newHistory = current.roundHistory + roundRecord

        // Persist round in Firestore asynchronously (offline cache handles immediate storage)
        viewModelScope.launch {
            val gameId = current.currentGameId
            if (gameId.isNotBlank()) {
                val round = Round(
                    gameId = gameId,
                    roundNumber = roundNumber,
                    isDoubled = isDoubled,
                    roundScores = roundScores,
                    playerScores = updatedPlayers.map { p ->
                        val score = roundScores[p.name] ?: 0
                        val runningTotal = newHistory
                            .filter { it.roundNumber <= roundNumber }
                            .sumOf { it.scores[p.name] ?: 0 }
                        PlayerScore(
                            playerName = p.name,
                            score = score,
                            chanceUsed = current.chanceUsedThisRound.contains(p.id),
                            runningTotal = runningTotal
                        )
                    }
                )
                repository.addRound(gameId, round)
            }
        }

        when (current.gameMode) {
            GameMode.MODE_240 -> {
                // Check if any player reached 240
                val over240 = updatedPlayers.filter { it.totalScore >= 240 }
                if (over240.isNotEmpty()) {
                    val loser = over240.maxByOrNull { it.totalScore }!!
                    val finalPlayers = updatedPlayers.map { p ->
                        if (p.id == loser.id) p.copy(isLoser = true) else p
                    }
                    val newState = current.copy(
                        players = finalPlayers,
                        currentRound = roundNumber + 1,
                        roundInputs = updatedPlayers.associate { it.id to "" },
                        chanceUsedThisRound = emptySet(),
                        roundHistory = newHistory,
                        isGameOver = true,
                        loserName = loser.name,
                        loserMessage = "${loser.name} You are lost ",
                        showLoserDialog = true
                    )
                    _gameState.value = newState
                    persistActiveGameState(newState)
                    saveGameOver(newState)
                } else {
                    val newState = current.copy(
                        players = updatedPlayers,
                        currentRound = roundNumber + 1,
                        roundInputs = updatedPlayers.associate { it.id to "" },
                        chanceUsedThisRound = emptySet(),
                        roundHistory = newHistory
                    )
                    _gameState.value = newState
                    persistActiveGameState(newState)
                }
            }
            GameMode.MODE_7S, GameMode.MODE_5S -> {
                val isLastRound = roundNumber == current.totalRounds
                if (isLastRound) {
                    val loser = updatedPlayers.maxByOrNull { it.totalScore }!!
                    val finalPlayers = updatedPlayers.map { p ->
                        if (p.id == loser.id) p.copy(isLoser = true) else p
                    }
                    val newState = current.copy(
                        players = finalPlayers,
                        currentRound = roundNumber + 1,
                        roundInputs = updatedPlayers.associate { it.id to "" },
                        chanceUsedThisRound = emptySet(),
                        roundHistory = newHistory,
                        isGameOver = true,
                        loserName = loser.name,
                        loserMessage = "${loser.name} You are lost ",
                        showLoserDialog = true
                    )
                    _gameState.value = newState
                    persistActiveGameState(newState)
                    saveGameOver(newState)
                } else {
                    val newState = current.copy(
                        players = updatedPlayers,
                        currentRound = roundNumber + 1,
                        roundInputs = updatedPlayers.associate { it.id to "" },
                        chanceUsedThisRound = emptySet(),
                        roundHistory = newHistory
                    )
                    _gameState.value = newState
                    persistActiveGameState(newState)
                }
            }
        }
    }

    private fun isRoundDoubled(mode: GameMode, round: Int, totalRounds: Int): Boolean {
        return when (mode) {
            GameMode.MODE_240 -> false
            GameMode.MODE_7S, GameMode.MODE_5S -> round == 1 || round == totalRounds
        }
    }

    fun dismissLoserDialog() {
        _gameState.value = _gameState.value.copy(showLoserDialog = false)
        ActiveGameRepository.clearActiveGame(getApplication())
        _savedActiveGame.value = null
    }

    fun resetGame() {
        _gameState.value = GameState()
        ActiveGameRepository.clearActiveGame(getApplication())
        _savedActiveGame.value = null
    }

    // ─── Persistence ──────────────────────────────────────────────────────────

    private fun saveGameOver(state: GameState) {
        viewModelScope.launch {
            // Persist player names for future autocomplete suggestions
            val playerNamesList = state.players.map { it.name }
            PlayerNameRepository.saveNames(getApplication(), playerNamesList)
            _savedPlayerNames.value = PlayerNameRepository.getSavedNames(getApplication())

            val finalScoresMap = state.players.associate { it.name to it.totalScore }
            val gameId = state.currentGameId
            if (gameId.isNotBlank()) {
                repository.updateGameStatus(
                    gameId = gameId,
                    loserName = state.loserName,
                    totalRounds = state.roundHistory.size,
                    finalScores = finalScoresMap
                )
            } else {
                val game = Game(
                    gameMode = state.gameMode,
                    playerNames = playerNamesList,
                    loserName = state.loserName,
                    totalRounds = state.roundHistory.size,
                    rounds = state.roundHistory.map { rec ->
                        Round(
                            roundNumber = rec.roundNumber,
                            isDoubled = rec.isDoubled,
                            roundScores = rec.scores,
                            playerScores = state.players.map { p ->
                                val score = rec.scores[p.name] ?: 0
                                val runningTotal = state.roundHistory
                                    .filter { it.roundNumber <= rec.roundNumber }
                                    .sumOf { it.scores[p.name] ?: 0 }
                                PlayerScore(
                                    playerName = p.name,
                                    score = score,
                                    runningTotal = runningTotal
                                )
                            }
                        )
                    },
                    createdAt = Date()
                )
                val newId = repository.createGame(game)
                _gameState.value = _gameState.value.copy(currentGameId = newId)
            }
        }
    }

    fun deleteGame(gameId: String) {
        viewModelScope.launch {
            repository.deleteGame(gameId)
        }
    }

    // ─── History ──────────────────────────────────────────────────────────────

    suspend fun getGameWithDetails(gameId: String): Game? {
        return repository.getGameWithDetails(gameId)
    }

    suspend fun getGameWithDetails(gameId: Long): GameWithRoundsAndScores? {
        val game = repository.getGameWithDetails(gameId.toString())
        return game?.toGameWithRoundsAndScores()
    }
}
