package com.example.projectgamecorporats

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.projectgamecorporats.databinding.ActivityPastDirectorsBinding
import com.example.projectgamecorporats.databinding.ItemDirectorTreeNodeBinding

class PastDirectorsActivity : ComponentActivity() {

    private lateinit var binding: ActivityPastDirectorsBinding
    private lateinit var soundManager: SoundManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setupImmersiveMode()
        soundManager = SoundManager.get(this)

        binding = ActivityPastDirectorsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applyCutoutInsets()

        val runs = DirectorsRepository(this).getAllRuns()
        if (runs.isEmpty()) {
            binding.tvEmptyArchive.visibility = View.VISIBLE
            binding.rvDirectorsTree.visibility = View.GONE
        } else {
            binding.tvEmptyArchive.visibility = View.GONE
            binding.rvDirectorsTree.visibility = View.VISIBLE
            binding.rvDirectorsTree.layoutManager = LinearLayoutManager(this)
            binding.rvDirectorsTree.adapter = DirectorsTreeAdapter(runs)
        }

        binding.btnBackToMenu.setOnClickListener {
            finish()
        }
    }

    override fun onStart() {
        super.onStart()
        soundManager.playMenuTheme()
    }

    private fun setupImmersiveMode() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).let { controller ->
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private fun applyCutoutInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.pastDirectorsRoot) { view, windowInsets ->
            val cutout = windowInsets.getInsets(WindowInsetsCompat.Type.displayCutout())
            val systemBottom = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
            val minTopPadding = (16 * resources.displayMetrics.density).toInt()

            view.updatePadding(
                top = maxOf(cutout.top, minTopPadding),
                bottom = systemBottom
            )
            windowInsets
        }
    }

    private class DirectorsTreeAdapter(
        private val items: List<PastDirectorRun>
    ) : RecyclerView.Adapter<DirectorsTreeAdapter.NodeViewHolder>() {

        class NodeViewHolder(val binding: ItemDirectorTreeNodeBinding) :
            RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): NodeViewHolder {
            val binding = ItemDirectorTreeNodeBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false
            )
            return NodeViewHolder(binding)
        }

        override fun onBindViewHolder(holder: NodeViewHolder, position: Int) {
            val item = items[position]
            with(holder.binding) {
                lineTop.visibility = if (position == 0) View.INVISIBLE else View.VISIBLE
                lineBottom.visibility = if (position == items.lastIndex) View.INVISIBLE else View.VISIBLE

                tvGenerationAndTurns.text = "CEO #${item.generationNumber} • Ходов: ${item.turnsSurvived}"
                tvDirectorName.text = item.directorName
                tvEndReasonTitle.text = item.endReasonTitle
                tvEndReasonDetail.text = item.endReasonDetail
            }
        }

        override fun getItemCount(): Int = items.size
    }
}