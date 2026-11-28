package com.soarezz.c3launcher

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import androidx.core.graphics.PathParser
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Ícones desenhados a partir de caminhos (grade 24x24), sem arquivos de imagem. */
object Icons {
    const val NAV = "M3 11l18-8-8 18-2-8z"
    const val NOTE = "M9 18V5l12-2v13M9 18a3 3 0 1 1-6 0 3 3 0 0 1 6 0zM21 16a3 3 0 1 1-6 0 3 3 0 0 1 6 0z"
    const val CAR = "M4 13l2-6h12l2 6v5h-3v-2H7v2H4zM6 13h12"
    const val AUTO = "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM8 16l4-9 4 9M9.5 13h5"
    const val GRID = "M5 5h5v5H5zM14 5h5v5h-5zM5 14h5v5H5zM14 14h5v5h-5z"
    const val CLOSE = "M6 6l12 12M18 6L6 18"
    const val PHONE = "M5 4h4l2 5-2.5 1.5a11 11 0 0 0 5 5L15 13l5 2v4a2 2 0 0 1-2 2A16 16 0 0 1 3 6a2 2 0 0 1 2-2z"
    const val CAMERA = "M4 8h3l2-3h6l2 3h3v11H4zM12 17a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7z"
    const val SLIDERS = "M4 7h10M18 7h2M4 17h2M10 17h10M16 5v4M8 15v4"
    const val CLOUD = "M7 18h10a4 4 0 0 0 .6-7.95A6 6 0 0 0 6.1 9.2 4.4 4.4 0 0 0 7 18z"
    const val PREV = "M19 20 9 12l10-8zM5 19V5"
    const val NEXT = "M5 4l10 8-10 8zM19 5v14"
    const val PAUSE = "M8 5v14M16 5v14"
    const val SUN = "M16 12a4 4 0 1 1-8 0 4 4 0 0 1 8 0zM12 2v2M12 20v2M2 12h2M20 12h2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"
    const val MOON = "M20 14.5A8 8 0 0 1 9.5 4 8 8 0 1 0 20 14.5z"
}

/** Desenha um ícone de traço na cor escolhida. */
class IconView(context: Context, pathData: String, private val strokeUnits: Float = 1.7f) : View(context) {
    private val path = PathParser.createPathFromPathData(pathData)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    var color: Int = Color.WHITE
        set(value) {
            field = value
            invalidate()
        }

    override fun onDraw(canvas: Canvas) {
        val s = min(width, height) / 24f
        canvas.save()
        canvas.translate((width - 24f * s) / 2f, (height - 24f * s) / 2f)
        canvas.scale(s, s)
        paint.color = color
        paint.strokeWidth = strokeUnits
        canvas.drawPath(path, paint)
        canvas.restore()
    }
}

/** Fundo da tela: cor sólida com um brilho suave no centro. */
class BackdropView(context: Context) : View(context) {
    var base: Int = 0xFF0B0E13.toInt()
        set(value) {
            field = value
            invalidate()
        }
    var glow: Int = 0xFF1B2432.toInt()
        set(value) {
            field = value
            invalidate()
        }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(base)
        if (width == 0 || height == 0) return
        paint.shader = RadialGradient(
            width * 0.5f, height * 0.58f, width * 0.55f,
            glow, glow and 0x00FFFFFF, Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
    }
}

/** Onda de luz que sai do botão de tema e se espalha pela tela. */
class RippleView(context: Context) : View(context) {
    private var cx = 0f
    private var cy = 0f
    private var progress = 1f
    private var color = Color.WHITE
    private var anim: ValueAnimator? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    fun start(x: Float, y: Float, c: Int) {
        cx = x
        cy = y
        color = c
        anim?.cancel()
        anim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1000
            interpolator = DecelerateInterpolator(1.4f)
            addUpdateListener {
                progress = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        if (progress <= 0f || progress >= 1f) return
        val maxR = hypot(max(cx, width - cx), max(cy, height - cy)) * 1.1f
        val r = maxR * progress
        paint.strokeWidth = max(2f, r * 0.14f)
        paint.color = color
        paint.alpha = ((1f - progress) * 0.6f * 255f).roundToInt()
        canvas.drawCircle(cx, cy, r, paint)
    }

    override fun onDetachedFromWindow() {
        anim?.cancel()
        super.onDetachedFromWindow()
    }
}

/** Interruptor sol/lua. A bolinha desliza e os ícones giram e trocam. */
class ThemeSwitch(context: Context) : View(context) {
    var palette: Palette = Palettes.DARK
        set(value) {
            field = value
            invalidate()
        }

    private var progress = 1f // 1 = escuro (lua), 0 = claro (sol)
    private var anim: ValueAnimator? = null
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 2f
    }
    private val sun = PathParser.createPathFromPathData(Icons.SUN)
    private val moon = PathParser.createPathFromPathData(Icons.MOON)

    fun setDark(dark: Boolean, animate: Boolean) {
        val target = if (dark) 1f else 0f
        anim?.cancel()
        if (!animate) {
            progress = target
            invalidate()
            return
        }
        anim = ValueAnimator.ofFloat(progress, target).apply {
            duration = 550
            interpolator = OvershootInterpolator(1.2f)
            addUpdateListener {
                progress = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val border = max(1f, h * 0.022f)

        fill.style = Paint.Style.FILL
        fill.color = palette.toggleTrack
        canvas.drawRoundRect(0f, 0f, w, h, h / 2f, h / 2f, fill)
        fill.style = Paint.Style.STROKE
        fill.strokeWidth = border
        fill.color = palette.toggleBorder
        canvas.drawRoundRect(border / 2f, border / 2f, w - border / 2f, h - border / 2f, h / 2f, h / 2f, fill)

        val pad = h * 0.09f
        val d = h - 2f * pad
        val x = pad + (w - 2f * pad - d) * progress
        val cx = x + d / 2f
        val cy = h / 2f
        fill.style = Paint.Style.FILL
        fill.color = palette.thumb
        canvas.drawCircle(cx, cy, d / 2f, fill)

        val icon = d * 0.58f
        drawIcon(canvas, sun, cx, cy, icon, progress * 90f, 1f - 0.6f * progress, 1f - progress)
        drawIcon(canvas, moon, cx, cy, icon, -90f * (1f - progress), 0.4f + 0.6f * progress, progress)
    }

    private fun drawIcon(c: Canvas, path: android.graphics.Path, cx: Float, cy: Float, size: Float, rot: Float, scale: Float, alpha: Float) {
        val a = alpha.coerceIn(0f, 1f)
        if (a <= 0.01f) return
        val s = size / 24f * scale
        c.save()
        c.translate(cx, cy)
        c.scale(s, s)
        c.rotate(rot)
        c.translate(-12f, -12f)
        line.color = palette.thumbInk
        line.alpha = (a * 255f).roundToInt()
        c.drawPath(path, line)
        c.restore()
    }

    override fun onDetachedFromWindow() {
        anim?.cancel()
        super.onDetachedFromWindow()
    }
}
