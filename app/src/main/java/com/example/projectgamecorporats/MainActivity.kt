package com.example.projectgamecorporats

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.viewModels
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.projectgamecorporats.databinding.ActivityMainBinding
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var swipeController: CardSwipeController
    private lateinit var artSwipeController: CardSwipeController
    private lateinit var statsSwipeController: CardSwipeController
    private lateinit var activeRunRepo: ActiveRunRepository
    private lateinit var soundManager: SoundManager
    private val viewModel: GameViewModel by viewModels()

    private var activeCard: Card? = null
    private var activePerkOffer: PerkDefinition? = null

    private var isRunRecorded = false
    private var currentGeneration = 1
    private var currentDirectorName = ""
    private var lastIsGameOver = false
    private var isShowingDirectorStats = false

    private var hasTelemetrySkill = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        activeRunRepo = ActiveRunRepository(this)
        soundManager = SoundManager.get(this)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, binding.root).let { controller ->
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        applyCutoutInsets()

        initNewDirectorSession()
        setupSwipeController()
        setupGameOverFlow()

        binding.btnMenu.setOnClickListener {
            saveCurrentRunIfPossible()
            soundManager.playMenuTheme()
            val intent = Intent(this, MenuActivity::class.java).apply {
                putExtra(
                    MenuActivity.EXTRA_HAS_ACTIVE_GAME,
                    activeRunRepo.hasSavedRun() || !lastIsGameOver
                )
            }
            startActivity(intent)
        }

        observeUiState()
        handleIntentExtras(intent)
    }

    override fun onStart() {
        super.onStart()
        val state = viewModel.uiState.value
        when {
            state.isVictory -> soundManager.playWinTheme()
            state.isGameOver -> soundManager.playLoseTheme()
            else -> soundManager.playGameTheme()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntentExtras(intent)
    }

    override fun onStop() {
        super.onStop()
        saveCurrentRunIfPossible()
    }

    private fun handleIntentExtras(targetIntent: Intent?) {
        if (targetIntent == null) return
        when {
            targetIntent.getBooleanExtra(EXTRA_CONTINUE_GAME, false) -> {
                val saved = activeRunRepo.loadRun()
                if (saved != null) {
                    isRunRecorded = false
                    lastIsGameOver = false
                    isShowingDirectorStats = false
                    currentGeneration = saved.generationNumber
                    currentDirectorName = saved.directorName
                    resetAllSwipeControllers()
                    soundManager.playGameTheme()
                    viewModel.restoreRun(saved)
                }
            }
            targetIntent.getBooleanExtra(MenuActivity.EXTRA_START_NEW_GAME, false) -> {
                startFreshGame()
            }
        }
    }

    private fun applyCutoutInsets() {
        val initialStart = binding.root.paddingStart
        val initialEnd = binding.root.paddingEnd
        val minTopPadding = (8 * resources.displayMetrics.density).toInt()
        val minBottomPadding = (12 * resources.displayMetrics.density).toInt()

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, windowInsets ->
            val cutout = windowInsets.getInsets(WindowInsetsCompat.Type.displayCutout())
            val systemBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())

            view.updatePadding(
                left = initialStart + maxOf(cutout.left, systemBars.left),
                top = maxOf(cutout.top, systemBars.top, minTopPadding),
                right = initialEnd + maxOf(cutout.right, systemBars.right),
                bottom = maxOf(cutout.bottom, systemBars.bottom, minBottomPadding)
            )
            windowInsets
        }
    }

    private fun initNewDirectorSession() {
        isRunRecorded = false
        lastIsGameOver = false
        isShowingDirectorStats = false
        currentGeneration = DirectorsRepository(this).nextGenerationNumber()
        currentDirectorName = DirectorNameGenerator.generate(currentGeneration)
    }

    private fun resetAllSwipeControllers() {
        swipeController.resetPosition()
        artSwipeController.resetPosition()
        statsSwipeController.resetPosition()
    }

    private fun startFreshGame() {
        activeRunRepo.clearRun()
        initNewDirectorSession()
        resetAllSwipeControllers()
        soundManager.playGameTheme()
        viewModel.startNewGame()
    }

    private fun saveCurrentRunIfPossible() {
        val state = viewModel.uiState.value
        val card = state.currentCard ?: return
        if (state.isGameOver || lastIsGameOver) {
            activeRunRepo.clearRun()
            return
        }
        activeRunRepo.saveRun(
            SavedActiveRun(
                stats = state.stats,
                turn = state.turn,
                currentCard = card,
                generationNumber = currentGeneration,
                directorName = currentDirectorName
            )
        )
    }

    private fun setupSwipeController() {
        swipeController = CardSwipeController(
            cardView = binding.cardEvent,
            onChoicePreview = { preview, strength ->
                val perk = activePerkOffer
                val card = activeCard

                if (perk != null) {
                    if (preview != null && strength > 0f) {
                        binding.tvChoiceHint.text = when (preview) {
                            SwipeDirection.LEFT -> "◀ ${perk.declineLabel.ifBlank { "Отказать" }}"
                            SwipeDirection.RIGHT -> "${perk.acceptLabel.ifBlank { "Принять" }} ▶"
                        }
                        binding.tvChoiceHint.alpha = strength
                    } else {
                        binding.tvChoiceHint.alpha = 0f
                        binding.tvChoiceHint.text = ""
                    }
                    val costDelta = if (strength >= 0.35f && preview == SwipeDirection.RIGHT) {
                        perk.instantCost.toPreviewStatDelta()
                    } else {
                        null
                    }
                    renderStats(viewModel.uiState.value.stats, previewDelta = costDelta)
                    return@CardSwipeController
                }

                if (card != null && preview != null && strength > 0f) {
                    binding.tvChoiceHint.text = when (preview) {
                        SwipeDirection.LEFT -> "◀ ${card.leftText}"
                        SwipeDirection.RIGHT -> "${card.rightText} ▶"
                    }
                    binding.tvChoiceHint.alpha = strength
                } else {
                    binding.tvChoiceHint.alpha = 0f
                    binding.tvChoiceHint.text = ""
                }

                val delta = if (strength >= 0.35f) {
                    when (preview) {
                        SwipeDirection.LEFT -> activeCard?.leftDelta
                        SwipeDirection.RIGHT -> activeCard?.rightDelta
                        null -> null
                    }
                } else {
                    null
                }
                renderStats(viewModel.uiState.value.stats, previewDelta = delta)
            },
            onSwipeConfirmed = { direction ->
                soundManager.playCardSwipe()
                if (activePerkOffer != null) {
                    val accepted = direction == SwipeDirection.RIGHT
                    swipeController.animateOut(direction) {
                        viewModel.resolvePerkOffer(accepted = accepted)
                    }
                } else {
                    swipeController.animateOut(direction) {
                        viewModel.onSwipe(direction)
                    }
                }
            }
        ).apply { attach() }
    }

    private fun Map<String, Int>.toPreviewStatDelta(): StatDelta? {
        if (isEmpty()) return null
        return StatDelta(
            reputation = get("reputation") ?: 0,
            budget = get("budget") ?: 0,
            pteam = get("pteam") ?: get("team") ?: 0,
            security = get("security") ?: 0,
            boardofdirectors = get("boardofdirectors") ?: 0
        )
    }

    private fun setupGameOverFlow() {
        binding.gameOverArtLayout.setOnClickListener {
            if (!isShowingDirectorStats) {
                showDirectorStatsStep()
            }
        }

        artSwipeController = CardSwipeController(
            cardView = binding.gameOverArtLayout,
            onChoicePreview = { preview, strength ->
                val hint = binding.tvGameOverContinueHint
                if (!isShowingDirectorStats && preview != null && strength > 0f) {
                    hint.text = "Отпустите для статистики директора"
                    hint.alpha = (0.6f + strength * 0.4f).coerceAtMost(1f)
                } else {
                    hint.text = "◀ Свайпните или нажмите для статистики директора ▶"
                    hint.alpha = 0.85f
                }
            },
            onSwipeConfirmed = { direction ->
                if (!isShowingDirectorStats) {
                    soundManager.playCardSwipe()
                    artSwipeController.animateOut(direction) {
                        showDirectorStatsStep()
                    }
                }
            }
        ).apply { attach() }

        statsSwipeController = CardSwipeController(
            cardView = binding.directorStatsLayout,
            onChoicePreview = { preview, strength ->
                val hint = binding.tvSwipeToRestartHint
                if (preview != null && strength > 0f) {
                    hint.text = "Отпустите для начала новой игры"
                    hint.alpha = (0.55f + strength * 0.45f).coerceAtMost(1f)
                } else {
                    hint.text = "◀ Свайпните влево или вправо для новой игры ▶"
                    hint.alpha = 1f
                }
            },
            onSwipeConfirmed = { direction ->
                soundManager.playCardSwipe()
                statsSwipeController.animateOut(direction) {
                    startFreshGame()
                }
            }
        ).apply { attach() }
    }

    private fun enterGameOverFlow(state: GameUiState) {
        isShowingDirectorStats = false
        binding.gameOverFlowLayout.isVisible = true
        binding.gameOverArtLayout.isVisible = true
        binding.gameOverArtLayout.alpha = 1f
        binding.directorStatsLayout.isVisible = false
        artSwipeController.resetPosition()
        statsSwipeController.resetPosition()

        if (state.isVictory) {
            soundManager.playWinTheme()
        } else {
            soundManager.playLoseTheme()
        }

        binding.ivGameOverArt.setImageResource(gameOverArtResForState(state))
        binding.tvGameOverTitle.text = if (state.isVictory) "Триумф CEO" else "Отставка CEO"
        binding.tvGameOverTitle.setTextColor(
            if (state.isVictory) getColor(R.color.neon_cyan) else 0xFFFF4EC9.toInt()
        )
        binding.tvGameOverReason.text = state.gameOverReason
        binding.tvDirectorName.text = "$currentDirectorName · Поколение #$currentGeneration"
        binding.tvFinalTurns.text = "Вы проработали: ${state.turn} циклов."
        binding.tvDirectorStatsSummary.text = buildDirectorStatsText(state)
    }

    private fun showDirectorStatsStep() {
        isShowingDirectorStats = true
        statsSwipeController.resetPosition()
        binding.directorStatsLayout.alpha = 0f
        binding.directorStatsLayout.isVisible = true

        binding.gameOverArtLayout.animate()
            .alpha(0f)
            .setDuration(180L)
            .withEndAction {
                binding.gameOverArtLayout.isVisible = false
                binding.gameOverArtLayout.alpha = 1f
                artSwipeController.resetPosition()
            }
            .start()

        binding.directorStatsLayout.animate()
            .alpha(1f)
            .setDuration(220L)
            .start()
    }

    private fun buildDirectorStatsText(state: GameUiState): CharSequence {
        val s = state.stats
        val pink = 0xFFFF4EC9.toInt()
        val cyan = getColor(R.color.neon_cyan)

        val rows = listOf(
            "Репутация" to s.reputation,
            "Бюджет" to s.budget,
            "Команда" to s.pteam,
            "Безопасность" to s.security,
            "Совет директоров" to s.boardofdirectors
        )

        return SpannableStringBuilder().apply {
            rows.forEachIndexed { index, (label, value) ->
                val labelStart = length
                append("$label: ")
                setSpan(
                    ForegroundColorSpan(cyan),
                    labelStart,
                    length,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )

                val valStart = length
                append(value.toString())
                setSpan(
                    ForegroundColorSpan(pink),
                    valStart,
                    length,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )

                if (index < rows.lastIndex) {
                    append("\n")
                }
            }
        }
    }

    private fun gameOverArtResForState(state: GameUiState): Int {
        if (state.isVictory) {
            return R.drawable.ending_good
        }
        val s = state.stats
        return when {
            s.reputation <= 0 -> R.drawable.ending_reputation_low
            s.reputation >= 100 -> R.drawable.ending_reputation_high
            s.budget <= 0 -> R.drawable.ending_budget_low
            s.budget >= 100 -> R.drawable.ending_budget_high
            s.pteam <= 0 -> R.drawable.ending_team_low
            s.pteam >= 100 -> R.drawable.ending_team_high
            s.security <= 0 -> R.drawable.ending_security_low
            s.security >= 100 -> R.drawable.ending_security_high
            s.boardofdirectors <= 0 -> R.drawable.ending_board_low
            s.boardofdirectors >= 100 -> R.drawable.ending_board_high
            else -> android.R.drawable.ic_dialog_alert
        }
    }

    private fun portraitResForAuthor(author: String): Int = when (author.trim()) {
        "Финансист Йен Франклин" -> R.drawable.portrait_franklin
        "Коммандор Кабуто" -> R.drawable.portrait_kabuto
        "Главный Инженер Николо" -> R.drawable.portrait_nicolo
        "Главный Редактор Юпи Накамура" -> R.drawable.portrait_yupi
        "Директор Ода Мацуёши" -> R.drawable.portrait_oda
        "Глава Службы Разведки Линь Сяо Уэй" -> R.drawable.portrait_lin
        "Руководитель HR Джозефина Хорхе" -> R.drawable.portrait_josephine
        "Главный Юрист Марсий Вайнштейн" -> R.drawable.portrait_marcy
        "Директор по Логистике Тимур Хан" -> R.drawable.portrait_timur
        "Фиксер Амадей" -> R.drawable.portrait_amadeus
        "Хейди из группы \"АнтиКорп\"" -> R.drawable.portrait_heidi
        else -> android.R.drawable.sym_def_app_icon
    }

    private fun portraitResForPerkName(portraitName: String): Int = when (portraitName.trim()) {
        "portrait_franklin" -> R.drawable.portrait_franklin
        "portrait_kabuto" -> R.drawable.portrait_kabuto
        "portrait_nicolo" -> R.drawable.portrait_nicolo
        "portrait_yupi" -> R.drawable.portrait_yupi
        "portrait_oda" -> R.drawable.portrait_oda
        "portrait_lin" -> R.drawable.portrait_lin
        "portrait_josephine" -> R.drawable.portrait_josephine
        "portrait_marcy" -> R.drawable.portrait_marcy
        "portrait_timur" -> R.drawable.portrait_timur
        "portrait_amadeus" -> R.drawable.portrait_amadeus
        "portrait_heidi" -> R.drawable.portrait_heidi
        else -> android.R.drawable.sym_def_app_icon
    }

    private fun renderStats(stats: Stats, previewDelta: StatDelta? = null) {
        val exactAllowed = viewModel.uiState.value.telemetryEnabled || hasTelemetrySkill
        binding.gaugeReputation.updateState(
            value = stats.reputation,
            delta = previewDelta?.reputation ?: 0,
            exactDeltaAllowed = exactAllowed
        )
        binding.gaugeBudget.updateState(
            value = stats.budget,
            delta = previewDelta?.budget ?: 0,
            exactDeltaAllowed = exactAllowed
        )
        binding.gaugeTeam.updateState(
            value = stats.pteam,
            delta = previewDelta?.pteam ?: 0,
            exactDeltaAllowed = exactAllowed
        )
        binding.gaugeSecurity.updateState(
            value = stats.security,
            delta = previewDelta?.security ?: 0,
            exactDeltaAllowed = exactAllowed
        )
        binding.gaugeBoard.updateState(
            value = stats.boardofdirectors,
            delta = previewDelta?.boardofdirectors ?: 0,
            exactDeltaAllowed = exactAllowed
        )
    }

    private fun renderActivePerksBar(activePerks: List<ActivePerk>) {
        binding.perksContainer.removeAllViews()
        val pink = 0xFFFF4EC9.toInt()
        val cyan = getColor(R.color.neon_cyan)
        val density = resources.displayMetrics.density

        for (active in activePerks) {
            val def = active.definition
            val durationShort = when {
                def.durationTurns > 0 -> " (${active.remainingTurns}ц)"
                def.durationTurns == -1 -> " (1 раз)"
                else -> " (∞)"
            }
            val durationFull = when {
                def.durationTurns > 0 -> "Осталось циклов: ${active.remainingTurns}"
                def.durationTurns == -1 -> "Спасёт от проигрыша 1 раз"
                else -> "Действует до конца забега"
            }

            val chipLabel = SpannableStringBuilder().apply {
                val titleStart = length
                append(def.title)
                setSpan(
                    ForegroundColorSpan(cyan),
                    titleStart,
                    length,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )

                val durStart = length
                append(durationShort)
                setSpan(
                    ForegroundColorSpan(pink),
                    durStart,
                    length,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }

            val chip = Button(this).apply {
                text = chipLabel
                isAllCaps = false
                textSize = 12f
                background = getDrawable(R.drawable.bg_neon_perk_box)
                setPadding(
                    (10 * density).toInt(),
                    (6 * density).toInt(),
                    (10 * density).toInt(),
                    (6 * density).toInt()
                )
                minHeight = 0
                minimumHeight = 0
                setOnClickListener {
                    showPerkDetailsDialog(def, durationFull)
                }
            }

            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = (8 * density).toInt()
            }
            binding.perksContainer.addView(chip, lp)
        }
    }

    private fun showPerkDetailsDialog(def: PerkDefinition, durationText: String) {
        val pink = 0xFFFF4EC9.toInt()
        val cyan = getColor(R.color.neon_cyan)
        val density = resources.displayMetrics.density

        val titleView = TextView(this).apply {
            text = "${def.title} • ${def.characterName}"
            setTextColor(cyan)
            textSize = 17f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(
                (18 * density).toInt(),
                (16 * density).toInt(),
                (18 * density).toInt(),
                (8 * density).toInt()
            )
            background = getDrawable(R.drawable.bg_neon_perk_box)
        }

        val bodyText = SpannableStringBuilder().apply {
            val descStart = length
            append(def.description)
            setSpan(
                ForegroundColorSpan(cyan),
                descStart,
                length,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            append("\n\n")
            val durStart = length
            append(durationText)
            setSpan(
                ForegroundColorSpan(pink),
                durStart,
                length,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }

        val messageView = TextView(this).apply {
            text = bodyText
            textSize = 15f
            setLineSpacing(4f * density, 1f)
            setPadding(
                (18 * density).toInt(),
                (12 * density).toInt(),
                (18 * density).toInt(),
                (18 * density).toInt()
            )
            background = getDrawable(R.drawable.bg_neon_perk_box)
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF0B0A10.toInt())
            val pad = (12 * density).toInt()
            setPadding(pad, pad, pad, pad)
            addView(titleView)
            val gapLp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = (8 * density).toInt()
            }
            addView(messageView, gapLp)
        }

        AlertDialog.Builder(this)
            .setView(container)
            .setPositiveButton("Закрыть", null)
            .create()
            .also { dialog ->
                dialog.setOnShowListener {
                    dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(pink)
                }
                dialog.show()
            }
    }

    private fun animateCardEntrance() {
        swipeController.resetPosition()
        binding.cardEvent.alpha = 0.85f
        binding.cardEvent.scaleX = 0.96f
        binding.cardEvent.scaleY = 0.96f
        binding.cardEvent.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(180L)
            .start()
    }

    private fun observeUiState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    renderStats(state.stats, previewDelta = null)
                    renderActivePerksBar(state.activePerks)
                    binding.tvTurn.text = "Цикл: ${state.turn}"

                    state.bannerMessage?.let { msg ->
                        if (msg.isNotBlank()) {
                            Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                        }
                        viewModel.consumeBannerMessage()
                    }

                    if (state.isGameOver) {
                        activePerkOffer = null
                        swipeController.resetPosition()
                        recordFinishedRunIfNeeded(state)
                        activeRunRepo.clearRun()

                        binding.cardEvent.isVisible = false
                        binding.tvAuthor.isVisible = false
                        binding.tvChoiceHint.isVisible = false
                        binding.perksScrollView.isVisible = false

                        if (!lastIsGameOver) {
                            lastIsGameOver = true
                            enterGameOverFlow(state)
                        }
                    } else {
                        lastIsGameOver = false
                        isShowingDirectorStats = false
                        binding.gameOverFlowLayout.isVisible = false
                        binding.gameOverArtLayout.isVisible = true
                        binding.directorStatsLayout.isVisible = false
                        artSwipeController.resetPosition()
                        statsSwipeController.resetPosition()

                        binding.cardEvent.isVisible = true
                        binding.tvAuthor.isVisible = true
                        binding.tvChoiceHint.isVisible = true
                        binding.perksScrollView.isVisible = true

                        val offer = state.pendingPerkOffer
                        activePerkOffer = offer

                        if (offer != null) {
                            activeCard = null
                            binding.tvAuthor.text = "${offer.characterName} · ${offer.characterRole}"
                            binding.tvCardText.text = buildString {
                                append("【${offer.title}】\n")
                                if (offer.pitchText.isNotBlank()) {
                                    append("${offer.pitchText}\n\n")
                                }
                                append(offer.description)
                            }
                            binding.ivPortrait.setImageResource(portraitResForPerkName(offer.portraitName))
                        } else {
                            val card = state.currentCard ?: return@collect
                            activeCard = card
                            binding.tvAuthor.text = card.author
                            binding.tvCardText.text = card.text
                            binding.ivPortrait.setImageResource(portraitResForAuthor(card.author))
                        }

                        binding.tvChoiceHint.text = ""
                        binding.tvChoiceHint.alpha = 0f
                        animateCardEntrance()
                    }
                }
            }
        }
    }

    private fun recordFinishedRunIfNeeded(state: GameUiState) {
        if (isRunRecorded) return
        isRunRecorded = true

        val repository = DirectorsRepository(applicationContext)
        val finishedRun = PastDirectorRun(
            id = System.currentTimeMillis(),
            generationNumber = currentGeneration,
            directorName = currentDirectorName,
            turnsSurvived = state.turn,
            endReasonTitle = if (state.isVictory) "Триумф CEO" else "Отставка CEO",
            endReasonDetail = state.gameOverReason,
            fatalStatKey = if (state.isVictory) "victory" else detectFatalStatKey(state.stats)
        )
        repository.addRun(finishedRun)
    }

    private fun detectFatalStatKey(stats: Stats): String = when {
        stats.reputation <= 0 || stats.reputation >= 100 -> "reputation"
        stats.budget <= 0 || stats.budget >= 100 -> "budget"
        stats.pteam <= 0 || stats.pteam >= 100 -> "pteam"
        stats.security <= 0 || stats.security >= 100 -> "security"
        stats.boardofdirectors <= 0 || stats.boardofdirectors >= 100 -> "boardofdirectors"
        else -> ""
    }

    companion object {
        const val EXTRA_CONTINUE_GAME = "extra_continue_game"
    }
}