package com.example.projectgamecorporats

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import androidx.core.graphics.withClip

class StatIconGaugeView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var iconDrawable: Drawable? = null
    private var progress: Int = 50
    private var previewDelta: Int = 0
    private var showExactDelta: Boolean = false

    private val baseTint = ContextCompat.getColor(context, R.color.stat_bar_track)
    private val fillTint = ContextCompat.getColor(context, R.color.stat_bar_purple)
    private val upTint = ContextCompat.getColor(context, R.color.neon_cyan)
    private val downTint = ContextCompat.getColor(context, R.color.neon_pink)
    private val textColor = ContextCompat.getColor(context, R.color.white)

    private val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val deltaTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textColor
        textSize = 10f * resources.displayMetrics.density
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }

    init {
        context.theme.obtainStyledAttributes(attrs, R.styleable.StatIconGaugeView, 0, 0).apply {
            try {
                iconDrawable = getDrawable(R.styleable.StatIconGaugeView_statIcon)
                progress = getInt(R.styleable.StatIconGaugeView_statProgress, 50).coerceIn(0, 100)
            } finally {
                recycle()
            }
        }
    }

    fun setIcon(drawable: Drawable?) {
        iconDrawable = drawable
        invalidate()
    }

    fun updateState(value: Int, delta: Int = 0, exactDeltaAllowed: Boolean = false) {
        progress = value.coerceIn(0, 100)
        previewDelta = delta
        showExactDelta = exactDeltaAllowed && delta != 0

        val scale = if (delta != 0) 1.12f else 1.0f
        animate().scaleX(scale).scaleY(scale).setDuration(110L).start()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val icon = iconDrawable ?: return

        val density = resources.displayMetrics.density
        val baseDotRadius = (minOf(width, height) * 0.075f).coerceAtLeast(2.5f * density)
        val maxDotRadius = baseDotRadius * 1.65f

        val topReserve = maxDotRadius * 2f + 4f * density
        val bottomReserve = if (showExactDelta) 13f * density else 2f * density

        val availHeight = (height - topReserve - bottomReserve).coerceAtLeast(1f)
        val iconSize = minOf(width.toFloat() * 0.72f, availHeight).toInt().coerceAtLeast(1)

        val left = ((width - iconSize) / 2f).toInt()
        val top = (topReserve + (availHeight - iconSize) / 2f).toInt()
        val right = left + iconSize
        val bottom = top + iconSize

        // 1. Базовый тусклый контур/заливка
        val baseIcon = icon.mutate()
        DrawableCompat.setTint(baseIcon, baseTint)
        baseIcon.setBounds(left, top, right, bottom)
        baseIcon.draw(canvas)

        // 2. Активное заполнение снизу вверх по проценту (0..100)
        val fillFraction = progress / 100f
        val fillTop = bottom - (iconSize * fillFraction)
        canvas.withClip(left.toFloat(), fillTop, right.toFloat(), bottom.toFloat()) {
            val activeIcon = icon.mutate()
            DrawableCompat.setTint(activeIcon, fillTint)
            activeIcon.setBounds(left, top, right, bottom)
            activeIcon.draw(this)
        }

        // 3. Индикатор свайпа — размер зависит от иконки и модуля дельты (5 -> меньше, 50 -> больше)
        if (previewDelta != 0) {
            val magnitudeFactor = (kotlin.math.abs(previewDelta).coerceAtMost(50)) / 50f
            val scaleMultiplier = 0.75f + 0.90f * magnitudeFactor // от 0.75x до 1.65x
            val dotRadius = (baseDotRadius * scaleMultiplier).coerceAtMost(maxDotRadius)

            badgePaint.color = if (previewDelta > 0) upTint else downTint
            val dotCenterY = (top - 2f * density - dotRadius).coerceAtLeast(dotRadius + 1f * density)
            canvas.drawCircle(width / 2f, dotCenterY, dotRadius, badgePaint)
        }

        // 4. Точное число дельты — только если открыт скилл
        if (showExactDelta) {
            val label = if (previewDelta > 0) "+$previewDelta" else "$previewDelta"
            deltaTextPaint.color = if (previewDelta > 0) upTint else downTint
            canvas.drawText(label, width / 2f, height - 2f * density, deltaTextPaint)
        }
    }
}

