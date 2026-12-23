package com.example.projectgamecorporats

import android.content.Context
import org.json.JSONArray
import kotlin.random.Random

class PerkManager(
    private val context: Context,
    private val offerChance: Float = 0.10f
) {
    private val allPerks: List<PerkDefinition> = loadPerksFromAssets()
    private val activePerks = mutableListOf<ActivePerk>()

    var telemetryEnabled: Boolean = false
        private set

    fun getActivePerks(): List<ActivePerk> = activePerks.toList()

    fun resetForNewRun() {
        activePerks.clear()
        telemetryEnabled = false
    }

    fun rollDealOffer(random: Random = Random.Default): PerkDefinition? {
        if (random.nextFloat() > offerChance) return null

        val activeIds = activePerks.map { it.definition.id }.toSet()
        val candidates = allPerks.filter { perk ->
            perk.id !in activeIds &&
                    !(perk.effectType == PerkEffectType.ENABLE_TELEMETRY && telemetryEnabled)
        }
        if (candidates.isEmpty()) return null
        return candidates.random(random)
    }

    fun acceptPerk(perk: PerkDefinition, stats: MutableMap<String, Int>) {
        for ((rawKey, delta) in perk.instantCost) {
            val key = normalizePerkStatKey(rawKey)
            val current = stats[key] ?: 50
            stats[key] = (current + delta).coerceIn(0, 100)
        }

        when (perk.effectType) {
            PerkEffectType.ENABLE_TELEMETRY -> {
                telemetryEnabled = true
            }
            PerkEffectType.SAVE_FROM_DEFEAT -> {
                activePerks.removeAll { it.definition.id == perk.id }
                activePerks.add(ActivePerk(perk, remainingTurns = -1))
            }
            PerkEffectType.PREVENT_LOSS,
            PerkEffectType.STAT_FLOOR,
            PerkEffectType.PREVENT_LOSS_AND_FLOOR -> {
                val initialTurns = if (perk.durationTurns > 0) perk.durationTurns else 0
                activePerks.removeAll { it.definition.id == perk.id }
                activePerks.add(ActivePerk(perk, remainingTurns = initialTurns))
                enforceActiveFloors(stats)
            }
        }
    }

    fun applyActiveProtections(beforeTurnStats: Map<String, Int>, stats: MutableMap<String, Int>) {
        val protectedStats = mutableSetOf<String>()
        for (active in activePerks) {
            val def = active.definition
            if (def.effectType == PerkEffectType.PREVENT_LOSS ||
                def.effectType == PerkEffectType.PREVENT_LOSS_AND_FLOOR
            ) {
                def.protectedStats.mapTo(protectedStats) { normalizePerkStatKey(it) }
            }
        }

        for (statKey in protectedStats) {
            val prev = beforeTurnStats[statKey] ?: (stats[statKey] ?: 50)
            val current = stats[statKey] ?: prev
            if (current < prev) {
                stats[statKey] = prev
            }
        }

        enforceActiveFloors(stats)
    }

    private fun enforceActiveFloors(stats: MutableMap<String, Int>) {
        for (active in activePerks) {
            val def = active.definition
            if (def.effectType == PerkEffectType.STAT_FLOOR ||
                def.effectType == PerkEffectType.PREVENT_LOSS_AND_FLOOR
            ) {
                for ((rawKey, floorValue) in def.floorValues) {
                    val key = normalizePerkStatKey(rawKey)
                    val current = stats[key] ?: floorValue
                    if (current < floorValue) {
                        stats[key] = floorValue.coerceIn(0, 100)
                    }
                }
            }
        }
    }

    fun tickEndOfTurn(stats: MutableMap<String, Int>): PerkTickResult {
        val expiredMessages = mutableListOf<String>()
        val iterator = activePerks.iterator()

        while (iterator.hasNext()) {
            val active = iterator.next()
            val def = active.definition
            if (def.durationTurns > 0) {
                active.remainingTurns -= 1
                if (active.remainingTurns <= 0) {
                    if (def.expireText.isNotBlank()) {
                        expiredMessages.add(def.expireText)
                    }
                    iterator.remove()
                }
            }
        }

        enforceActiveFloors(stats)
        return PerkTickResult(expiredMessages = expiredMessages)
    }

    fun tryInterceptDefeat(stats: MutableMap<String, Int>, isDefeated: Boolean): String? {
        if (!isDefeated) return null

        val objectionIndex = activePerks.indexOfFirst {
            it.definition.effectType == PerkEffectType.SAVE_FROM_DEFEAT
        }
        if (objectionIndex == -1) return null

        val objectionPerk = activePerks.removeAt(objectionIndex).definition

        for ((key, value) in stats) {
            if (value <= 0) stats[key] = 25
            if (value >= 100) stats[key] = 75
        }
        enforceActiveFloors(stats)

        return objectionPerk.saveText.ifBlank {
            "OBJECTION! Критический провал предотвращён."
        }
    }

    private fun loadPerksFromAssets(): List<PerkDefinition> {
        return try {
            val raw = context.assets.open("perks.json").bufferedReader().use { it.readText() }
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    add(PerkDefinition.fromJson(obj))
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}