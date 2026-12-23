package com.example.projectgamecorporats

import android.content.Context
import org.json.JSONObject

data class SavedActiveRun(
    val stats: Stats,
    val turn: Int,
    val currentCard: Card,
    val generationNumber: Int,
    val directorName: String
)

class ActiveRunRepository(context: Context) {

    private val prefs = context.getSharedPreferences("corporats_active_run", Context.MODE_PRIVATE)

    fun saveRun(run: SavedActiveRun) {
        val json = JSONObject().apply {
            put("turn", run.turn)
            put("generationNumber", run.generationNumber)
            put("directorName", run.directorName)

            put("stats", JSONObject().apply {
                put("reputation", run.stats.reputation)
                put("budget", run.stats.budget)
                put("pteam", run.stats.pteam)
                put("security", run.stats.security)
                put("boardofdirectors", run.stats.boardofdirectors)
            })

            put("card", JSONObject().apply {
                put("id", run.currentCard.id)
                put("author", run.currentCard.author)
                put("text", run.currentCard.text)
                put("leftText", run.currentCard.leftText)
                put("rightText", run.currentCard.rightText)
                put("leftDelta", JSONObject().apply {
                    put("reputation", run.currentCard.leftDelta.reputation)
                    put("budget", run.currentCard.leftDelta.budget)
                    put("pteam", run.currentCard.leftDelta.pteam)
                    put("security", run.currentCard.leftDelta.security)
                    put("boardofdirectors", run.currentCard.leftDelta.boardofdirectors)
                })
                put("rightDelta", JSONObject().apply {
                    put("reputation", run.currentCard.rightDelta.reputation)
                    put("budget", run.currentCard.rightDelta.budget)
                    put("pteam", run.currentCard.rightDelta.pteam)
                    put("security", run.currentCard.rightDelta.security)
                    put("boardofdirectors", run.currentCard.rightDelta.boardofdirectors)
                })
            })
        }
        prefs.edit().putString(KEY_ACTIVE_RUN, json.toString()).apply()
    }

    fun loadRun(): SavedActiveRun? {
        val raw = prefs.getString(KEY_ACTIVE_RUN, null) ?: return null
        return runCatching {
            val root = JSONObject(raw)
            val statsJson = root.getJSONObject("stats")
            val cardJson = root.getJSONObject("card")
            val leftJson = cardJson.getJSONObject("leftDelta")
            val rightJson = cardJson.getJSONObject("rightDelta")

            SavedActiveRun(
                turn = root.getInt("turn"),
                generationNumber = root.optInt("generationNumber", 1),
                directorName = root.optString("directorName", ""),
                stats = Stats(
                    reputation = statsJson.getInt("reputation"),
                    budget = statsJson.getInt("budget"),
                    pteam = statsJson.getInt("pteam"),
                    security = statsJson.getInt("security"),
                    boardofdirectors = statsJson.getInt("boardofdirectors")
                ),
                currentCard = Card(
                    id = cardJson.optString("id", ""),
                    author = cardJson.optString("author", ""),
                    text = cardJson.optString("text", ""),
                    leftText = cardJson.optString("leftText", ""),
                    rightText = cardJson.optString("rightText", ""),
                    leftDelta = StatDelta(
                        reputation = leftJson.optInt("reputation", 0),
                        budget = leftJson.optInt("budget", 0),
                        pteam = leftJson.optInt("pteam", 0),
                        security = leftJson.optInt("security", 0),
                        boardofdirectors = leftJson.optInt("boardofdirectors", 0)
                    ),
                    rightDelta = StatDelta(
                        reputation = rightJson.optInt("reputation", 0),
                        budget = rightJson.optInt("budget", 0),
                        pteam = rightJson.optInt("pteam", 0),
                        security = rightJson.optInt("security", 0),
                        boardofdirectors = rightJson.optInt("boardofdirectors", 0)
                    )
                )
            )
        }.getOrNull()
    }

    fun hasSavedRun(): Boolean = loadRun() != null

    fun clearRun() {
        prefs.edit().remove(KEY_ACTIVE_RUN).apply()
    }

    private companion object {
        const val KEY_ACTIVE_RUN = "active_run_json"
    }
}