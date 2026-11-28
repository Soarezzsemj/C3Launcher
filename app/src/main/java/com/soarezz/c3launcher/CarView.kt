package com.soarezz.c3launcher

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.core.graphics.PathParser
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * C3 Tendance branco visto de cima, desenhado direto no Canvas.
 *
 * Índices de estado:
 * 0 = porta do motorista, 1 = passageiro, 2 = traseira esquerda,
 * 3 = traseira direita, 4 = porta-malas, 5 = farol.
 */
class CarView(context: Context) : View(context) {

    private val level = FloatArray(6)
    private val animators = arrayOfNulls<ValueAnimator>(6)
    private val evaluator = ArgbEvaluator()

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val beamPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val oval = RectF()

    private fun parse(d: String): Path = PathParser.createPathFromPathData(d)

    private val bodyPath = parse("M200 150C150 150 122 168 118 218L112 380C112 480 120 530 135 550C150 566 175 570 200 570C225 570 250 566 265 550C280 530 288 480 288 380L282 218C278 168 250 150 200 150Z")
    private val hoodL = parse("M150 232C150 200 160 178 176 166")
    private val hoodR = parse("M250 232C250 200 240 178 224 166")
    private val glassPath = parse("M152 236C176 228 224 228 248 236L262 360C262 372 254 380 244 382L156 382C146 380 138 372 138 360Z")
    private val streak1 = parse("M176 244L158 366")
    private val streak2 = parse("M192 242L176 372")
    private val rearGlass = parse("M156 452C180 446 220 446 244 452L250 482C224 490 176 490 150 482Z")
    private val lightL = parse("M126 180C126 168 140 160 166 162L170 174C150 174 138 178 130 188Z")
    private val lightR = parse("M274 180C274 168 260 160 234 162L230 174C250 174 262 178 270 188Z")
    private val beamL = parse("M124 176L176 168L236 10L64 10Z")
    private val beamR = parse("M276 176L224 168L164 10L336 10Z")

    private val bodyShader = LinearGradient(
        112f, 0f, 288f, 0f,
        intArrayOf(0xFFD3D8DE.toInt(), 0xFFFFFFFF.toInt(), 0xFFF1F3F6.toInt(), 0xFFCBD1D8.toInt()),
        floatArrayOf(0f, 0.35f, 0.65f, 1f), Shader.TileMode.CLAMP
    )
    private val glassShader = LinearGradient(0f, 228f, 0f, 382f, 0xFF2E3A4A.toInt(), 0xFF0D1219.toInt(), Shader.TileMode.CLAMP)
    private val rearGlassShader = LinearGradient(0f, 446f, 0f, 490f, 0xFF2E3A4A.toInt(), 0xFF0D1219.toInt(), Shader.TileMode.CLAMP)
    private val shadowShader = RadialGradient(0f, 0f, 1f, rgba(0x000000, 0.6f), rgba(0x000000, 0f), Shader.TileMode.CLAMP)
    private val warmShader = RadialGradient(0f, 0f, 1f, rgba(0xFFB020, 0.5f), rgba(0xFFB020, 0f), Shader.TileMode.CLAMP)
    private val redShader = RadialGradient(0f, 0f, 1f, rgba(0xFF3B30, 0.55f), rgba(0xFF3B30, 0f), Shader.TileMode.CLAMP)

    private val doorEdgeOpen = 0xFFFFB020.toInt()

    var palette: Palette = Palettes.DARK
        set(value) {
            field = value
            beamPaint.shader = beamShader(value.beam)
            invalidate()
        }

    init {
        beamPaint.shader = beamShader(palette.beam)
    }

    private fun beamShader(color: Int): Shader {
        val rgb = color and 0xFFFFFF
        return LinearGradient(0f, 176f, 0f, 10f, rgba(rgb, 0.66f), rgba(rgb, 0f), Shader.TileMode.CLAMP)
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

    private fun mix(a: Int, b: Int, t: Float): Int = evaluator.evaluate(t.coerceIn(0f, 1f), a, b) as Int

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

    private fun drawDoor(
        c: Canvas, l: Float, t: Float, r: Float, b: Float,
        gl: Float, gt: Float, gr: Float, gb: Float,
        pivotX: Float, pivotY: Float, sign: Float, f: Float, pal: Palette
    ) {
        c.save()
        c.rotate(sign * 62f * f, pivotX, pivotY)
        fill.shader = bodyShader
        c.drawRoundRect(l, t, r, b, 6f, 6f, fill)
        fill.shader = null
        line.color = mix(pal.edgeClosed, doorEdgeOpen, f)
        line.strokeWidth = 1.5f
        c.drawRoundRect(l, t, r, b, 6f, 6f, line)
        fill.color = 0xFF1A212B.toInt()
        c.drawRoundRect(gl, gt, gr, gb, 3f, 3f, fill)
        c.restore()
    }

    override fun onDraw(canvas: Canvas) {
        val s = min(width / 400f, height / 620f)
        if (s <= 0f) return
        val pal = palette

        canvas.save()
        canvas.translate((width - 400f * s) / 2f, (height - 620f * s) / 2f)
        canvas.scale(s, s)

        // Cenário: anéis, sombra e luzes no chão
        line.shader = null
        line.color = pal.ring
        line.strokeWidth = 1.5f
        canvas.drawCircle(200f, 360f, 195f, line)
        canvas.drawCircle(200f, 360f, 150f, line)
        glow(canvas, shadowShader, 200f, 365f, 130f, 235f, pal.shadowAlpha)
        glow(canvas, warmShader, 62f, 350f, 54f, 72f, level[0])
        glow(canvas, warmShader, 338f, 350f, 54f, 72f, level[1])
        glow(canvas, warmShader, 66f, 455f, 46f, 56f, level[2])
        glow(canvas, warmShader, 334f, 455f, 46f, 56f, level[3])
        glow(canvas, warmShader, 200f, 606f, 84f, 26f, level[4])
        glow(canvas, redShader, 200f, 588f, 104f, 22f, level[5])

        // Feixes do farol
        beamPaint.alpha = (level[5].coerceIn(0f, 1f) * 255f).roundToInt()
        canvas.drawPath(beamL, beamPaint)
        canvas.drawPath(beamR, beamPaint)

        // Rodas
        fill.shader = null
        fill.color = 0xFF12161C.toInt()
        canvas.drawRoundRect(103f, 205f, 118f, 269f, 6f, 6f, fill)
        canvas.drawRoundRect(282f, 205f, 297f, 269f, 6f, 6f, fill)
        canvas.drawRoundRect(103f, 455f, 118f, 519f, 6f, 6f, fill)
        canvas.drawRoundRect(282f, 455f, 297f, 519f, 6f, 6f, fill)

        // Carroceria
        fill.color = 0xFFFFFFFF.toInt()
        fill.shader = bodyShader
        canvas.drawPath(bodyPath, fill)
        fill.shader = null
        line.color = pal.bodyStroke
        line.strokeWidth = 1.5f
        canvas.drawPath(bodyPath, line)
        line.color = rgba(0x141A22, 0.14f)
        canvas.drawPath(hoodL, line)
        canvas.drawPath(hoodR, line)

        // Vidros
        fill.color = 0xFFFFFFFF.toInt()
        fill.shader = glassShader
        canvas.drawPath(glassPath, fill)
        fill.shader = rearGlassShader
        canvas.drawPath(rearGlass, fill)
        fill.shader = null
        line.color = rgba(0xFFFFFF, 0.2f)
        line.strokeWidth = 3f
        canvas.drawPath(streak1, line)
        line.color = rgba(0xFFFFFF, 0.1f)
        line.strokeWidth = 6f
        canvas.drawPath(streak2, line)

        // Retrovisores
        fill.color = 0xFFF3F5F7.toInt()
        line.color = rgba(0x141A22, 0.3f)
        line.strokeWidth = 1.2f
        oval.set(91f, 285f, 113f, 299f)
        canvas.drawOval(oval, fill)
        canvas.drawOval(oval, line)
        oval.set(287f, 285f, 309f, 299f)
        canvas.drawOval(oval, fill)
        canvas.drawOval(oval, line)

        // Faróis dianteiros
        fill.color = mix(0xFFBFC6CE.toInt(), 0xFFFFF4C2.toInt(), level[5])
        canvas.drawPath(lightL, fill)
        canvas.drawPath(lightR, fill)
        line.color = rgba(0x141A22, 0.35f)
        line.strokeWidth = 1.2f
        canvas.drawPath(lightL, line)
        canvas.drawPath(lightR, line)

        // Lanternas traseiras
        fill.color = mix(0xFF8D2F2F.toInt(), 0xFFFF4D4D.toInt(), level[5])
        canvas.drawRoundRect(128f, 524f, 150f, 536f, 5f, 5f, fill)
        canvas.drawRoundRect(250f, 524f, 272f, 536f, 5f, 5f, fill)

        // Porta-malas
        val trunk = level[4].coerceIn(0f, 1f)
        if (trunk > 0f) {
            fill.color = 0xFF151A21.toInt()
            fill.alpha = (trunk * 255f).roundToInt()
            canvas.drawRoundRect(156f, 532f, 244f, 556f, 8f, 8f, fill)
            fill.alpha = 255
        }
        canvas.save()
        canvas.translate(0f, 34f * level[4])
        fill.color = 0xFFFFFFFF.toInt()
        fill.shader = bodyShader
        canvas.drawRoundRect(150f, 552f, 250f, 568f, 7f, 7f, fill)
        fill.shader = null
        line.color = mix(pal.edgeClosed, doorEdgeOpen, level[4])
        line.strokeWidth = 1.5f
        canvas.drawRoundRect(150f, 552f, 250f, 568f, 7f, 7f, line)
        canvas.restore()

        // Portas (a dobradiça fica na frente de cada porta)
        drawDoor(canvas, 107f, 300f, 121f, 400f, 111f, 312f, 117f, 376f, 114f, 300f, 1f, level[0], pal)
        drawDoor(canvas, 279f, 300f, 293f, 400f, 283f, 312f, 289f, 376f, 286f, 300f, -1f, level[1], pal)
        drawDoor(canvas, 107f, 402f, 121f, 490f, 111f, 412f, 117f, 468f, 114f, 402f, 1f, level[2], pal)
        drawDoor(canvas, 279f, 402f, 293f, 490f, 283f, 412f, 289f, 468f, 286f, 402f, -1f, level[3], pal)

        canvas.restore()
    }

    override fun onDetachedFromWindow() {
        for (a in animators) a?.cancel()
        super.onDetachedFromWindow()
    }
}
