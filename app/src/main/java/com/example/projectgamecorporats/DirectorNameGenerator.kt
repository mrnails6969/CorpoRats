package com.example.projectgamecorporats

object DirectorNameGenerator {

    private val firstNames = listOf(
        "Кай", "Рен", "Акира", "Вектор", "Сора", "Маркус", "Нова", "Юки", "Дрейк", "Элиас", "Валери", "Винсент", "Дженсен", "Айзек"
    )

    private val lastNames = listOf(
        "Кросс", "Такахаси", "Вейн", "Куросава", "Стил", "Мерсер", "Сато", "Ванс", "Кортес", "Нэш", "Каннигнем", "Хуанг", "Азимов", "Кларк"
    )

    private val codenames = listOf(
        "«Архитектор»", "«Ликвидатор»", "«Оракул»", "«Клерк»", "«Синдикат»",
        "«Аудитор»", "«Фантом»", "«Брокер»", "«Технократ»", "«Наследник»"
    )

    fun generate(generation: Int): String {
        val first = firstNames.random()
        val last = lastNames.random()
        val code = codenames.random()
        return "$first $last $code"
    }
}