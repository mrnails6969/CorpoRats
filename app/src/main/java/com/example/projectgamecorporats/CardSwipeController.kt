package com.example.projectgamecorporats

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs

class CardSwipeController(
    private val cardView: View,
    private val thresholdFraction: Float = 0.32f,
    private val minThresholdDp: Float = 96f,
    private val maxRotationDeg: Float = 12f,
    private val onChoicePreview: (direction: SwipeDirection?, strength: Float) -> Unit = { _, _ -> },
    private val onSwipeConfirmed: (SwipeDirection) -> Unit
) {

    private var downRawX = 0f
    private var isDragging = false
    private var isAnimatingOut = false

    private val effectiveThresholdPx: Float
        get() {
            val containerWidth = (cardView.parent as? View)?.width
                ?: cardView.resources.displayMetrics.widthPixels
            val minPx = minThresholdDp * cardView.resources.displayMetrics.density
            return maxOf(containerWidth * thresholdFraction, minPx)
        }

    @SuppressLint("ClickableViewAccessibility")
    fun attach() {
        cardView.setOnTouchListener { view, event ->
            if (!view.isEnabled || isAnimatingOut) return@setOnTouchListener false

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    isDragging = true
                    view.animate().cancel()
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    if (!isDragging) return@setOnTouchListener false
                    val dx = event.rawX - downRawX
                    updateVisuals(dx)
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (!isDragging) return@setOnTouchListener false
                    isDragging = false
                    val dx = event.rawX - downRawX
                    handleRelease(dx)
                    true
                }

                else -> false
            }
        }
    }

    fun animateOut(direction: SwipeDirection, onEnd: () -> Unit) {
        isAnimatingOut = true
        isDragging = false
        onChoicePreview(null, 0f)

        val parentWidth = (cardView.parent as? View)?.width?.toFloat()
            ?: cardView.resources.displayMetrics.widthPixels.toFloat()
        val targetX = when (direction) {
            SwipeDirection.LEFT -> -parentWidth * 1.25f
            SwipeDirection.RIGHT -> parentWidth * 1.25f
        }
        val targetRotation = when (direction) {
            SwipeDirection.LEFT -> -18f
            SwipeDirection.RIGHT -> 18f
        }

        cardView.animate()
            .translationX(targetX)
            .rotation(targetRotation)
            .alpha(0f)
            .setDuration(220L)
            .withEndAction {
                isAnimatingOut = false
                onEnd()
            }
            .start()
    }

    fun resetPosition() {
        isAnimatingOut = false
        isDragging = false
        onChoicePreview(null, 0f)
        cardView.animate().cancel()
        cardView.translationX = 0f
        cardView.translationY = 0f
        cardView.rotation = 0f
        cardView.alpha = 1f
        cardView.scaleX = 1f
        cardView.scaleY = 1f
    }

    private fun updateVisuals(dx: Float) {
        val threshold = effectiveThresholdPx
        val ratio = (dx / threshold).coerceIn(-1.5f, 1.5f)
        cardView.translationX = dx
        cardView.rotation = ratio * maxRotationDeg
        cardView.alpha = 1f - (abs(ratio) * 0.15f).coerceAtMost(0.3f)

        val deadZone = threshold * 0.15f
        val direction = when {
            dx <= -deadZone -> SwipeDirection.LEFT
            dx >= deadZone -> SwipeDirection.RIGHT
            else -> null
        }
        val strength = if (direction != null) {
            ((abs(dx) - deadZone) / (threshold * 0.65f)).coerceIn(0f, 1f)
        } else {
            0f
        }

        onChoicePreview(direction, strength)
    }

    private fun handleRelease(dx: Float) {
        val threshold = effectiveThresholdPx
        val direction = when {
            dx <= -threshold -> SwipeDirection.LEFT
            dx >= threshold -> SwipeDirection.RIGHT
            else -> null
        }

        onChoicePreview(null, 0f)

        if (direction != null) {
            onSwipeConfirmed(direction)
        } else {
            cardView.animate()
                .translationX(0f)
                .translationY(0f)
                .rotation(0f)
                .alpha(1f)
                .setDuration(160L)
                .start()
        }
    }
}