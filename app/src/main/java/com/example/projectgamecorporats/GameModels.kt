package com.example.projectgamecorporats

data class StatDelta(
    val reputation: Int = 0,
    val budget: Int = 0,
    val pteam: Int = 0,
    val security: Int = 0,
    val boardofdirectors: Int = 0,
)

data class Card(
    val id: String,
    val author: String,
    val text: String,
    val leftText: String,
    val leftDelta: StatDelta,
    val rightText: String,
    val rightDelta: StatDelta
)

data class Stats(
    val reputation: Int = 50,
    val budget: Int = 50,
    val pteam: Int = 50,
    val security: Int = 50,
    val boardofdirectors: Int = 50,
) {
    fun apply(delta: StatDelta): Stats = Stats(
        reputation = (reputation + delta.reputation).coerceIn(0, 100),
        budget = (budget + delta.budget).coerceIn(0, 100),
        pteam = (pteam + delta.pteam).coerceIn(0, 100),
        security = (security + delta.security).coerceIn(0, 100),
        boardofdirectors = (boardofdirectors + delta.boardofdirectors).coerceIn(0, 100)
    )

    fun gameOverReason(): String? = when {
        reputation <= 0 -> "Репутация на нуле - вас одинаково ненавидят коллеги, конкуренты, случайные наёмники и простые люди. Вам нет места в Сайбамачи."
        reputation >= 100 -> "Слишком громкий пиар - вы так хорошо проявили себя, что вас перенаправили в более худшее место и вам приходится начинать с начала в ещё более худшем городе."
        budget <= 0 -> "Бюджет вашего отдела иссяк - вам нечем платить даже уборщикам, ваш отдел закрыли и всех оставшихся распустили. Удачи на улицах Сайбамачи!!"
        budget >= 100 -> "Переизбыток денег - акционеры правят компаниями, в Сайбамачи нет человека который не владел бы акциями компании. Её практически разорвали на части! Из хорошего - вы все ещё директор, пускай и липовый."
        pteam <= 0 -> "Ваш лишный состав иссяк - те кто ещё не мертв - уволились в чужие корпы и уже продают ваши секреты."
        pteam >= 100 -> "Вы дали слишком много ресурсов для своей команды - вас сбросили с поста исполнительного директора, и буквально из вашего офиса и заменили вашей правой рукой."
        security <= 0 -> "Ваша безопасность на нуле - из вашей корпы воруют даже дети, а про кибербезопасность и говорить не стоит. В один неудачный день группа бунтующих панков вторглась в ваш офис и смеху ради вас подожгли."
        security >= 100 -> "Вы дали много возможностей отделу безопасности - в компании произошёл военный переворот, а вас пощалили лишь за то, что для киборгов вы уж больно забавны."
        boardofdirectors <= 0 -> "Совет директоров разочарован - вы стали лишним для своей же компании и вас быстро уволили. С завтрашнего дня вас больше не желают видеть в пределах вашего офиса."
        boardofdirectors >= 100 -> "Вы слишком сильно обрадовали директоров - один из них даже забрал вас как своего наследника. Жизнь будет прекрасной, правда, уже не вашей."
        else -> null
    }
}

enum class SwipeDirection { LEFT, RIGHT }

data class GameUiState(
    val stats: Stats = Stats(),
    val turn: Int = 0,
    val currentCard: Card? = null,
    val gameOverReason: String? = null,
    val isGameOver: Boolean = false,
    val isVictory: Boolean = false,
    val telemetryEnabled: Boolean = false,
    val activePerks: List<ActivePerk> = emptyList(),
    val pendingPerkOffer: PerkDefinition? = null,
    val bannerMessage: String? = null
)