package com.example.projectgamecorporats

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import com.example.projectgamecorporats.databinding.ActivityMenuBinding

class MenuActivity : ComponentActivity() {

    private lateinit var binding: ActivityMenuBinding
    private lateinit var activeRunRepo: ActiveRunRepository
    private lateinit var soundManager: SoundManager

    override fun onStart() {
        super.onStart()
        soundManager.playMenuTheme()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        soundManager = SoundManager.get(this)
        binding = ActivityMenuBinding.inflate(layoutInflater)
        setContentView(binding.root)

        activeRunRepo = ActiveRunRepository(this)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, binding.root).let { controller ->
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        applyCutoutInsets()

        binding.btnContinue.setOnClickListener {
            val intent = Intent(this, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_CONTINUE_GAME, true)
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            startActivity(intent)
        }

        binding.btnNewGame.setOnClickListener {
            binding.btnContinue.isVisible = false
            val intent = Intent(this, MainActivity::class.java).apply {
                putExtra(EXTRA_START_NEW_GAME, true)
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            startActivity(intent)
        }

        binding.btnPastDirectors.setOnClickListener {
            startActivity(Intent(this, PastDirectorsActivity::class.java))
        }

        refreshContinueButton(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        refreshContinueButton(intent)
    }

    override fun onResume() {
        super.onResume()
        refreshContinueButton(intent)
    }

    private fun refreshContinueButton(targetIntent: Intent?) {
        val extraHasActiveGame = targetIntent?.getBooleanExtra(EXTRA_HAS_ACTIVE_GAME, false) ?: false
        val hasSavedRun = activeRunRepo.hasSavedRun()
        binding.btnContinue.isVisible = extraHasActiveGame || hasSavedRun
    }

    private fun applyCutoutInsets() {
        val targetView = binding.menuButtonsContainer.parent as? android.view.View ?: binding.root
        val initialStart = targetView.paddingStart
        val initialEnd = targetView.paddingEnd
        val minTopPadding = (12 * resources.displayMetrics.density).toInt()
        val minBottomPadding = (16 * resources.displayMetrics.density).toInt()

        ViewCompat.setOnApplyWindowInsetsListener(targetView) { view, windowInsets ->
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

    companion object {
        const val EXTRA_HAS_ACTIVE_GAME = "extra_has_active_game"
        const val EXTRA_START_NEW_GAME = "extra_start_new_game"
    }
}