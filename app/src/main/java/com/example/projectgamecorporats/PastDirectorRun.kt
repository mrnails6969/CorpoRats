package com.example.projectgamecorporats

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class PastDirectorRun(
    val id: Long,
    val generationNumber: Int,       // №1, №2, №3... в династии директоров
    val directorName: String,        // Имя и позывной/титул
    val turnsSurvived: Int,          // Сколько ходов/кварталов продержался
    val endReasonTitle: String,      // Краткий заголовок финала ("Банкротство", "Бунт команды")
    val endReasonDetail: String?,     // Полный текст концовки
    val fatalStatKey: String,        // Какая шкала довела до конца ("budget", "boardofdirectors" и т.д.)
    val portraitResName: String? = null // Задел под будущий 2D-портрет от партнёра
)

class DirectorsRepository(context: Context) {

    private val prefs = context.getSharedPreferences("corporats_archive", Context.MODE_PRIVATE)

    fun getAllRuns(): List<PastDirectorRun> {
        val raw = prefs.getString(KEY_RUNS, null) ?: return emptyList()
        val array = JSONArray(raw)
        val result = mutableListOf<PastDirectorRun>()
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            result.add(
                PastDirectorRun(
                    id = obj.getLong("id"),
                    generationNumber = obj.getInt("generationNumber"),
                    directorName = obj.getString("directorName"),
                    turnsSurvived = obj.getInt("turnsSurvived"),
                    endReasonTitle = obj.getString("endReasonTitle"),
                    endReasonDetail = obj.getString("endReasonDetail"),
                    fatalStatKey = obj.optString("fatalStatKey", ""),
                    portraitResName = obj.optString("portraitResName").takeIf { it.isNotEmpty() }
                )
            )
        }
        return result
    }

    fun addRun(run: PastDirectorRun) {
        val current = getAllRuns().toMutableList()
        current.add(run) // Хронологический порядок: от первого директора вниз к последнему
        val array = JSONArray()
        current.forEach { item ->
            array.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("generationNumber", item.generationNumber)
                    put("directorName", item.directorName)
                    put("turnsSurvived", item.turnsSurvived)
                    put("endReasonTitle", item.endReasonTitle)
                    put("endReasonDetail", item.endReasonDetail)
                    put("fatalStatKey", item.fatalStatKey)
                    put("portraitResName", item.portraitResName ?: "")
                }
            )
        }
        prefs.edit().putString(KEY_RUNS, array.toString()).apply()
    }

    fun nextGenerationNumber(): Int = getAllRuns().size + 1

    companion object {
        private const val KEY_RUNS = "past_director_runs"
    }
}