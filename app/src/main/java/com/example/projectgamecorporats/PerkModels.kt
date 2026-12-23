package com.example.projectgamecorporats

import org.json.JSONObject

enum class PerkEffectType {
    PREVENT_LOSS,
    STAT_FLOOR,
    PREVENT_LOSS_AND_FLOOR,
    ENABLE_TELEMETRY,
    SAVE_FROM_DEFEAT;

    companion object {
        fun fromString(value: String?): PerkEffectType {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) }
                ?: PREVENT_LOSS
        }
    }
}

data class PerkDefinition(
    val id: String,
    val characterId: String,
    val characterName: String,
    val characterRole: String,
    val portraitName: String,
    val title: String,
    val pitchText: String,
    val description: String,
    val acceptLabel: String,
    val declineLabel: String,
    val expireText: String,
    val saveText: String,
    val durationTurns: Int,
    val instantCost: Map<String, Int>,
    val effectType: PerkEffectType,
    val protectedStats: Set<String>,
    val floorValues: Map<String, Int>
) {
    companion object {
        fun fromJson(obj: JSONObject): PerkDefinition {
            val costMap = mutableMapOf<String, Int>()
            obj.optJSONObject("instantCost")?.let { costObj ->
                costObj.keys().forEach { key ->
                    val normKey = normalizePerkStatKey(key)
                    if (normKey.isNotEmpty()) {
                        costMap[normKey] = costObj.optInt(key, 0)
                    }
                }
            }

            val protectedSet = mutableSetOf<String>()
            obj.optJSONArray("protectedStats")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val normStat = normalizePerkStatKey(arr.optString(i))
                    if (normStat.isNotEmpty()) protectedSet.add(normStat)
                }
            }

            val floorsMap = mutableMapOf<String, Int>()
            obj.optJSONObject("floorValues")?.let { floorObj ->
                floorObj.keys().forEach { key ->
                    val normKey = normalizePerkStatKey(key)
                    if (normKey.isNotEmpty()) {
                        floorsMap[normKey] = floorObj.optInt(key, 0)
                    }
                }
            }

            return PerkDefinition(
                id = obj.optString("id"),
                characterId = obj.optString("characterId"),
                characterName = obj.optString("characterName"),
                characterRole = obj.optString("characterRole"),
                portraitName = obj.optString("portraitName"),
                title = obj.optString("title"),
                pitchText = obj.optString("pitchText"),
                description = obj.optString("description"),
                acceptLabel = obj.optString("acceptLabel").ifBlank { "Принять" },
                declineLabel = obj.optString("declineLabel").ifBlank { "Отказать" },
                expireText = obj.optString("expireText"),
                saveText = obj.optString("saveText"),
                durationTurns = obj.optInt("durationTurns", 0),
                instantCost = costMap,
                effectType = PerkEffectType.fromString(obj.optString("effectType")),
                protectedStats = protectedSet,
                floorValues = floorsMap
            )
        }
    }
}

data class ActivePerk(
    val definition: PerkDefinition,
    var remainingTurns: Int
)

data class PerkTickResult(
    val expiredMessages: List<String>
)

fun normalizePerkStatKey(key: String): String = when (key.trim()) {
    "team" -> "pteam"
    else -> key.trim()
}

fun Stats.toStatMap(): MutableMap<String, Int> = mutableMapOf(
    "reputation" to reputation,
    "budget" to budget,
    "pteam" to pteam,
    "security" to security,
    "boardofdirectors" to boardofdirectors
)

fun statsFromMap(map: Map<String, Int>): Stats = Stats(
    reputation = (map["reputation"] ?: 50).coerceIn(0, 100),
    budget = (map["budget"] ?: 50).coerceIn(0, 100),
    pteam = (map["pteam"] ?: map["team"] ?: 50).coerceIn(0, 100),
    security = (map["security"] ?: 50).coerceIn(0, 100),
    boardofdirectors = (map["boardofdirectors"] ?: 50).coerceIn(0, 100)
)