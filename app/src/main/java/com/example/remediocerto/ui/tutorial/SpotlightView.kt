package com.example.remediocerto.ui.tutorial

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.example.remediocerto.R

/**
 * Camada escura que cobre a tela, com um "furo" redondo em volta de [alvo] (a aba que o tutorial está
 * explicando). Sem [alvo], escurece a tela inteira.
 */
class SpotlightView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private val densidade = resources.displayMetrics.density

    private val tinta = Paint().apply { color = 0xB8000000.toInt() }
    private val furo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    }
    private val anel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3 * densidade
        color = ContextCompat.getColor(context, R.color.rc_amarelo)
    }

    /** Área a destacar, nas coordenadas desta view. */
    var alvo: RectF? = null
        set(valor) {
            if (field != valor) {
                field = valor?.let { RectF(it) }
                invalidate()
            }
        }

    init {
        // O "furo" (modo CLEAR) precisa de uma camada própria para apagar só esta view.
        setLayerType(LAYER_TYPE_SOFTWARE, null)
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), tinta)
        alvo?.let {
            val raio = 18 * densidade
            canvas.drawRoundRect(it, raio, raio, furo)
            canvas.drawRoundRect(it, raio, raio, anel)
        }
    }
}
