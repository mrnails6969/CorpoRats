package com.example.projectgamecorporats

import android.content.Context
import android.graphics.Matrix
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatImageView

class PortraitImageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : AppCompatImageView(context, attrs, defStyleAttr) {

    var verticalBias: Float = 0.28f
        set(value) {
            field = value.coerceIn(0f, 1f)
            updateCropMatrix()
        }

    init {
        scaleType = ScaleType.MATRIX
    }

    override fun setFrame(l: Int, t: Int, r: Int, b: Int): Boolean {
        val changed = super.setFrame(l, t, r, b)
        updateCropMatrix()
        return changed
    }

    override fun setImageDrawable(drawable: android.graphics.drawable.Drawable?) {
        super.setImageDrawable(drawable)
        updateCropMatrix()
    }

    private fun updateCropMatrix() {
        val d = drawable ?: return
        val viewWidth = width - paddingLeft - paddingRight
        val viewHeight = height - paddingTop - paddingBottom
        val drawWidth = d.intrinsicWidth
        val drawHeight = d.intrinsicHeight

        if (viewWidth <= 0 || viewHeight <= 0 || drawWidth <= 0 || drawHeight <= 0) {
            imageMatrix = Matrix()
            return
        }

        val scale = maxOf(
            viewWidth.toFloat() / drawWidth.toFloat(),
            viewHeight.toFloat() / drawHeight.toFloat()
        )

        val scaledWidth = drawWidth * scale
        val scaledHeight = drawHeight * scale

        val dx = paddingLeft + (viewWidth - scaledWidth) * 0.5f
        val dy = paddingTop + (viewHeight - scaledHeight) * verticalBias

        imageMatrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(dx, dy)
        }
    }
}