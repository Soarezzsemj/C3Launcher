package com.soarezz.c3launcher

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import android.view.animation.DecelerateInterpolator
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * C3 renderizado em 3D (Blender) e empilhado em camadas PNG/WebP.
 *
 * Índices de estado:
 * 0 = porta do motorista, 1 = passageiro, 2 = traseira esquerda,
 * 3 = traseira direita, 4 = porta-malas (sem imagem ainda), 5 = farol.
 */
class CarView(context: Context) : View(context) {

    private val level = FloatArray(6)
    private val animators = arrayOfNulls<ValueAnimator>(6)

    private val spritePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
    }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private fun load(id: Int): Bitmap? {
        val o = BitmapFactory.Options().apply { inScaled = false }
        return BitmapFactory.decodeResource(resources, id, o)
    }

    private val body = load(R.drawable.car_body)

    // ordem de desenho: lado distante primeiro, depois o lado da câmera
    private val closed = arrayOf(
        load(R.drawable.car_door_fl_closed), load(R.drawable.car_door_fr_closed),
        load(R.drawable.car_door_rl_closed), load(R.drawable.car_door_rr_closed)
    )
    private val open = arrayOf(
        load(R.drawable.car_door_fl_open), load(R.drawable.car_door_fr_open),
        load(R.drawable.car_door_rl_open), load(R.drawable.car_door_rr_open)
    )
    // índice de estado -> posição nos arrays acima (FL, FR, RL, RR)
    // estados: 0 motorista(FL), 1 passageiro(FR), 2 tras. esq(RL), 3 tras. dir(RR)
    private val drawOrder = intArrayOf(1, 3, 0, 2)

    private val src = Rect()
    private val dst = RectF()

    private val shadowShader = RadialGradient(0f, 0f, 1f, 0x99000000.toInt(), 0x00000000, Shader.TileMode.CLAMP)
    private val warmShader = RadialGradient(0f, 0f, 1f, 0xCCFFE9A6.toInt(), 0x00FFB020, Shader.TileMode.CLAMP)

    // Posição dos faróis dentro da imagem (1000 x 783). Ajuste aqui se precisar.
    private val headlights = arrayOf(
        floatArrayOf(329f, 594f, 70f), // farol do lado do motorista (perto da câmera)
        floatArrayOf(40f, 468f, 46f)   // farol do outro lado (longe)
    )

    var palette: Palette = Palettes.DARK
        set(value) {
            field = value
            invalidate()
        }

    /** Liga/desliga uma parte do carro, com animação. */
    fun setState(index: Int, on: Boolean) {
        val to = if (on) 1f else 0f
        if (level[index] == to && animators[index] == null) return
        animators[index]?.cancel()
        animators[index] = ValueAnimator.ofFloat(level[index], to).apply {
            duration = if (index == 5) 450 else 650
            interpolator = DecelerateInterpolator(1.6f)
            addUpdateListener {
                level[index] = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun glow(c: Canvas, shader: Shader, cx: Float, cy: Float, rx: Float, ry: Float, alpha: Float) {
        val a = alpha.coerceIn(0f, 1f)
        if (a <= 0.01f) return
        glowPaint.shader = shader
        glowPaint.alpha = (a * 255f).roundToInt()
        c.save()
        c.translate(cx, cy)
        c.scale(rx, ry)
        c.drawCircle(0f, 0f, 1f, glowPaint)
        c.restore()
    }

    private fun drawLayer(c: Canvas, bmp: Bitmap?, alpha: Float) {
        if (bmp == null || alpha <= 0.01f) return
        spritePaint.alpha = (alpha.coerceIn(0f, 1f) * 255f).roundToInt()
        src.set(0, 0, bmp.width, bmp.height)
        c.drawBitmap(bmp, src, dst, spritePaint)
    }

    override fun onDraw(canvas: Canvas) {
        val b = body ?: return
        if (width <= 0 || height <= 0) return
        val pal = palette

        // escala o carro para caber na área, mantendo proporção
        val s = min(width / b.width.toFloat(), height / b.height.toFloat()) * 0.96f
        val w = b.width * s
        val h = b.height * s
        val ox = (width - w) / 2f
        val oy = (height - h) / 2f
        dst.set(ox, oy, ox + w, oy + h)

        // cenário: anéis e sombra no chão
        ringPaint.color = pal.ring
        canvas.drawCircle(width / 2f, height / 2f, min(width, height) * 0.48f, ringPaint)
        canvas.drawCircle(width / 2f, height / 2f, min(width, height) * 0.36f, ringPaint)
        glow(canvas, shadowShader, ox + w * 0.52f, oy + h * 0.80f, w * 0.42f, h * 0.14f, pal.shadowAlpha)

        // carroceria (sem portas) + portas
        drawLayer(canvas, b, 1f)
        for (i in drawOrder) {
            val f = level[i].coerceIn(0f, 1f)
            drawLayer(canvas, closed[i], 1f - f)
            drawLayer(canvas, open[i], f)
        }

        // brilho dos faróis
        val l = level[5]
        if (l > 0.01f) {
            for (p in headlights) {
                glow(canvas, warmShader, ox + p[0] * s, oy + p[1] * s, p[2] * s * 1.8f, p[2] * s * 1.3f, l)
            }
        }
    }

    override fun onDetachedFromWindow() {
        for (a in animators) a?.cancel()
        super.onDetachedFromWindow()
    }
}
