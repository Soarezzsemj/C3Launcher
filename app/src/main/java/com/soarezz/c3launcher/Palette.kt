package com.soarezz.c3launcher

import android.animation.ArgbEvaluator
import android.graphics.Color
import kotlin.math.roundToInt

/** Cor com transparência. Exemplo: rgba(0xFFFFFF, 0.5f) = branco 50%. */
fun rgba(rgb: Int, alpha: Float): Int =
    Color.argb((alpha * 255f).roundToInt(), (rgb shr 16) and 0xFF, (rgb shr 8) and 0xFF, rgb and 0xFF)

/** Cor de destaque (azul-claro). Troque aqui pra mudar o app inteiro. */
val ACCENT: Int = 0xFF4CC9F0.toInt()

/** Conjunto de cores de um tema (claro ou escuro). */
class Palette(
    val root: Int,
    val glow: Int,
    val text: Int,
    val sub: Int,
    val muted: Int,
    val faint: Int,
    val card: Int,
    val cardBorder: Int,
    val big: Int,
    val bigBorder: Int,
    val tile: Int,
    val tileBorder: Int,
    val pill: Int,
    val track: Int,
    val btn: Int,
    val btnBorder: Int,
    val ring: Int,
    val bodyStroke: Int,
    val edgeClosed: Int,
    val beam: Int,
    val toggleTrack: Int,
    val toggleBorder: Int,
    val thumb: Int,
    val thumbInk: Int,
    val accentInk: Int,
    val chipOff: Int,
    val chipOffBorder: Int,
    val chipOffText: Int,
    val chipOnText: Int,
    val shadowAlpha: Float
)

object Palettes {
    private val ev = ArgbEvaluator()

    val DARK = Palette(
        root = 0xFF0B0E13.toInt(),
        glow = 0xFF1B2432.toInt(),
        text = 0xFFF3F5F7.toInt(),
        sub = rgba(0xFFFFFF, 0.78f),
        muted = rgba(0xFFFFFF, 0.68f),
        faint = rgba(0xFFFFFF, 0.62f),
        card = rgba(0xFFFFFF, 0.055f),
        cardBorder = rgba(0xFFFFFF, 0.09f),
        big = rgba(0xFFFFFF, 0.065f),
        bigBorder = rgba(0xFFFFFF, 0.12f),
        tile = rgba(0xFFFFFF, 0.06f),
        tileBorder = rgba(0xFFFFFF, 0.10f),
        pill = rgba(0xFFFFFF, 0.07f),
        track = rgba(0xFFFFFF, 0.14f),
        btn = rgba(0xFFFFFF, 0.07f),
        btnBorder = rgba(0xFFFFFF, 0.16f),
        ring = rgba(0xFFFFFF, 0.07f),
        bodyStroke = rgba(0x141A22, 0.25f),
        edgeClosed = rgba(0x141A22, 0.28f),
        beam = 0xFFFFF1B8.toInt(),
        toggleTrack = 0xFF161D29.toInt(),
        toggleBorder = rgba(0xFFFFFF, 0.14f),
        thumb = 0xFF2C3749.toInt(),
        thumbInk = 0xFFDDE6F5.toInt(),
        accentInk = ACCENT,
        chipOff = rgba(0xFFFFFF, 0.05f),
        chipOffBorder = rgba(0xFFFFFF, 0.14f),
        chipOffText = rgba(0xFFFFFF, 0.74f),
        chipOnText = 0xFFFFFFFF.toInt(),
        shadowAlpha = 1f
    )

    val LIGHT = Palette(
        root = 0xFFE8ECF1.toInt(),
        glow = 0xFFFFFFFF.toInt(),
        text = 0xFF121820.toInt(),
        sub = rgba(0x121820, 0.78f),
        muted = rgba(0x121820, 0.70f),
        faint = rgba(0x121820, 0.68f),
        card = rgba(0xFFFFFF, 0.72f),
        cardBorder = rgba(0x121820, 0.08f),
        big = rgba(0xFFFFFF, 0.82f),
        bigBorder = rgba(0x121820, 0.10f),
        tile = rgba(0xFFFFFF, 0.95f),
        tileBorder = rgba(0x121820, 0.10f),
        pill = rgba(0xFFFFFF, 0.90f),
        track = rgba(0x121820, 0.12f),
        btn = 0xFFFFFFFF.toInt(),
        btnBorder = rgba(0x121820, 0.14f),
        ring = rgba(0x121820, 0.09f),
        bodyStroke = rgba(0x141A22, 0.50f),
        edgeClosed = rgba(0x141A22, 0.50f),
        beam = 0xFFFFC21A.toInt(),
        toggleTrack = 0xFFD3DAE3.toInt(),
        toggleBorder = rgba(0x121820, 0.14f),
        thumb = 0xFFFFC93C.toInt(),
        thumbInk = 0xFF3A2A00.toInt(),
        accentInk = 0xFF1E5060.toInt(),
        chipOff = rgba(0xFFFFFF, 0.80f),
        chipOffBorder = rgba(0x121820, 0.16f),
        chipOffText = rgba(0x121820, 0.78f),
        chipOnText = 0xFF0B0E13.toInt(),
        shadowAlpha = 0.6f
    )

    /** Mistura dois temas. t = 0 devolve [a], t = 1 devolve [b]. */
    fun lerp(a: Palette, b: Palette, t: Float): Palette {
        fun c(x: Int, y: Int): Int = ev.evaluate(t, x, y) as Int
        return Palette(
            root = c(a.root, b.root),
            glow = c(a.glow, b.glow),
            text = c(a.text, b.text),
            sub = c(a.sub, b.sub),
            muted = c(a.muted, b.muted),
            faint = c(a.faint, b.faint),
            card = c(a.card, b.card),
            cardBorder = c(a.cardBorder, b.cardBorder),
            big = c(a.big, b.big),
            bigBorder = c(a.bigBorder, b.bigBorder),
            tile = c(a.tile, b.tile),
            tileBorder = c(a.tileBorder, b.tileBorder),
            pill = c(a.pill, b.pill),
            track = c(a.track, b.track),
            btn = c(a.btn, b.btn),
            btnBorder = c(a.btnBorder, b.btnBorder),
            ring = c(a.ring, b.ring),
            bodyStroke = c(a.bodyStroke, b.bodyStroke),
            edgeClosed = c(a.edgeClosed, b.edgeClosed),
            beam = c(a.beam, b.beam),
            toggleTrack = c(a.toggleTrack, b.toggleTrack),
            toggleBorder = c(a.toggleBorder, b.toggleBorder),
            thumb = c(a.thumb, b.thumb),
            thumbInk = c(a.thumbInk, b.thumbInk),
            accentInk = c(a.accentInk, b.accentInk),
            chipOff = c(a.chipOff, b.chipOff),
            chipOffBorder = c(a.chipOffBorder, b.chipOffBorder),
            chipOffText = c(a.chipOffText, b.chipOffText),
            chipOnText = c(a.chipOnText, b.chipOnText),
            shadowAlpha = a.shadowAlpha + (b.shadowAlpha - a.shadowAlpha) * t
        )
    }
}
