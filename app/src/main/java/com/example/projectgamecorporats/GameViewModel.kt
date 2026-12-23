package com.example.projectgamecorporats

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val allCards: List<Card> by lazy { loadCardsFromAssets() }
    private val perkManager = PerkManager(application.applicationContext, offerChance = 0.10f)

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    init {
        startNewGame()
    }

    fun startNewGame() {
        perkManager.resetForNewRun()
        val firstCard = pickNextCard(excludeId = null)
        _uiState.value = GameUiState(
            stats = Stats(),
            turn = 0,
            currentCard = firstCard,
            gameOverReason = null,
            isGameOver = false,
            isVictory = false,
            telemetryEnabled = false,
            activePerks = emptyList(),
            pendingPerkOffer = null,
            bannerMessage = null
        )
    }

    fun restoreRun(savedRun: SavedActiveRun) {
        val freshCard = allCards.find { it.id == savedRun.currentCard.id } ?: savedRun.currentCard
        _uiState.value = GameUiState(
            stats = savedRun.stats,
            turn = savedRun.turn,
            currentCard = freshCard,
            gameOverReason = null,
            isGameOver = false,
            isVictory = false,
            telemetryEnabled = perkManager.telemetryEnabled,
            activePerks = perkManager.getActivePerks(),
            pendingPerkOffer = null,
            bannerMessage = null
        )
    }

    fun onSwipe(direction: SwipeDirection) {
        val state = _uiState.value
        val card = state.currentCard ?: return
        if (state.isGameOver || state.pendingPerkOffer != null) return

        val beforeMap = state.stats.toStatMap()
        val delta = when (direction) {
            SwipeDirection.LEFT -> card.leftDelta
            SwipeDirection.RIGHT -> card.rightDelta
        }

        val statsMap = state.stats.apply(delta).toStatMap()
        perkManager.applyActiveProtections(beforeMap, statsMap)

        var updatedStats = statsFromMap(statsMap)
        val nextTurn = state.turn + 1
        var reason = updatedStats.gameOverReason()
        val messages = mutableListOf<String>()

        if (reason != null) {
            val saveMsg = perkManager.tryInterceptDefeat(statsMap, isDefeated = true)
            if (saveMsg != null) {
                updatedStats = statsFromMap(statsMap)
                reason = updatedStats.gameOverReason()
                messages.add(saveMsg)
            }
        }

        val tickResult = perkManager.tickEndOfTurn(statsMap)
        updatedStats = statsFromMap(statsMap)
        if (reason == null) {
            reason = updatedStats.gameOverReason()
        }
        messages.addAll(tickResult.expiredMessages)

        val victory = reason == null && nextTurn >= VICTORY_TURN_TARGET
        if (victory) {
            reason = VICTORY_REASON_TEXT
        }

        val roundEnded = reason != null || victory
        val nextOffer = if (!roundEnded) perkManager.rollDealOffer() else null
        val nextCard = if (!roundEnded) pickNextCard(excludeId = card.id) else null

        _uiState.update {
            it.copy(
                stats = updatedStats,
                turn = nextTurn,
                currentCard = nextCard,
                gameOverReason = reason,
                isGameOver = roundEnded,
                isVictory = victory,
                telemetryEnabled = perkManager.telemetryEnabled,
                activePerks = perkManager.getActivePerks(),
                pendingPerkOffer = nextOffer,
                bannerMessage = messages.firstOrNull()
            )
        }
    }

    fun resolvePerkOffer(accepted: Boolean) {
        val state = _uiState.value
        if (state.isGameOver) return
        val offer = state.pendingPerkOffer ?: return

        val statsMap = state.stats.toStatMap()
        if (accepted) {
            perkManager.acceptPerk(offer, statsMap)
        }

        val updatedStats = statsFromMap(statsMap)
        var reason = updatedStats.gameOverReason()
        val victory = reason == null && state.turn >= VICTORY_TURN_TARGET
        if (victory) {
            reason = VICTORY_REASON_TEXT
        }
        val roundEnded = reason != null || victory

        _uiState.update {
            it.copy(
                stats = updatedStats,
                currentCard = if (roundEnded) null else it.currentCard,
                gameOverReason = reason,
                isGameOver = roundEnded,
                isVictory = victory,
                telemetryEnabled = perkManager.telemetryEnabled,
                activePerks = perkManager.getActivePerks(),
                pendingPerkOffer = null
            )
        }
    }

    fun consumeBannerMessage() {
        _uiState.update { it.copy(bannerMessage = null) }
    }

    private fun pickNextCard(excludeId: String?): Card? {
        if (allCards.isEmpty()) return null
        val candidates = if (allCards.size > 1 && excludeId != null) {
            allCards.filter { it.id != excludeId }
        } else {
            allCards
        }
        return candidates.random()
    }

    private fun loadCardsFromAssets(): List<Card> {
        val jsonText = getApplication<Application>()
            .assets
            .open("cards.json")
            .bufferedReader()
            .use { it.readText() }

        val array = JSONArray(jsonText)
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                add(
                    Card(
                        id = obj.getString("id"),
                        author = obj.getString("author"),
                        text = obj.getString("text"),
                        leftText = obj.getString("leftText"),
                        leftDelta = obj.getJSONObject("leftDelta").toStatDelta(),
                        rightText = obj.getString("rightText"),
                        rightDelta = obj.getJSONObject("rightDelta").toStatDelta()
                    )
                )
            }
        }
    }

    private fun JSONObject.toStatDelta(): StatDelta = StatDelta(
        reputation = optInt("reputation", 0),
        budget = optInt("budget", 0),
        pteam = optInt("team", 0),
        security = optInt("security", 0),
        boardofdirectors = optInt("boardofdirectors", 0)
    )

    companion object {
        const val VICTORY_TURN_TARGET = 50
        const val VICTORY_REASON_TEXT =
            "Вы успешно продержались у руля корпорации и при вашем правлении не было никаких проблем. Вас навсегда запомнят как пример эталонного директора. Наслаждайтесь отдыхом, вы его заслужили.."
    }
}