package com.soarezz.c3launcher

import android.animation.ValueAnimator
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Tela inicial (launcher) do C3 Tendance.
 *
 * Toda a interface é montada aqui no código, sem XML, pra ficar leve.
 * As medidas seguem um desenho de 1280x720 e são escaladas pro tamanho real da tela.
 */
class MainActivity : AppCompatActivity() {

    companion object {
        /** Ação pra simular/receber o estado do carro (ver README no final da conversa). */
        const val ACTION_CAR_STATE = "com.soarezz.c3launcher.CAR_STATE"

        private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        private const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
        private val FAROL_ON = 0xFFFFD866.toInt()
        private val DOOR_ON = 0xFFFFB020.toInt()
        private val DOORS_OK = 0xFF6FD08C.toInt()
        private val INK = 0xFF0B0E13.toInt()
    }

    private class Shortcut(val label: String, val icon: String, val action: () -> Unit)

    private lateinit var prefs: SharedPreferences
    private val handler = Handler(Looper.getMainLooper())

    // Tema
    private var dark = true
    private var current: Palette = Palettes.DARK
    private val themed = ArrayList<(Palette) -> Unit>()
    private var themeAnim: ValueAnimator? = null

    // Escala: quantos pixels reais vale 1 unidade do desenho de 1280x720
    private var u = 1f

    // Estado do carro: 0 motorista, 1 passageiro, 2 traseira esq., 3 traseira dir., 4 porta-malas, 5 farol
    private val flags = BooleanArray(6)

    private lateinit var backdrop: BackdropView
    private lateinit var ripple: RippleView
    private lateinit var car: CarView
    private lateinit var themeSwitch: ThemeSwitch
    private lateinit var timeView: TextView
    private lateinit var dateView: TextView

    private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
    private val dateFormat = SimpleDateFormat("EEE, d MMM", Locale.forLanguageTag("pt-BR"))

    private val tick = object : Runnable {
        override fun run() {
            updateClock()
            handler.postDelayed(this, 1000)
        }
    }

    private val carReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val keys = arrayOf("fl", "fr", "rl", "rr", "trunk", "farol")
            for (i in keys.indices) {
                if (intent.hasExtra(keys[i])) setCar(i, intent.getBooleanExtra(keys[i], false))
            }
        }
    }

    // ---------------------------------------------------------------- ciclo de vida

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("c3launcher", MODE_PRIVATE)
        dark = prefs.getBoolean("dark", true)
        current = if (dark) Palettes.DARK else Palettes.LIGHT

        val dm = resources.displayMetrics
        val longSide = max(dm.widthPixels, dm.heightPixels)
        val shortSide = min(dm.widthPixels, dm.heightPixels)
        u = min(longSide / 1280f, shortSide / 720f)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val root = FrameLayout(this)
        backdrop = BackdropView(this)
        reg {
            backdrop.base = it.root
            backdrop.glow = it.glow
        }
        root.addView(backdrop, FrameLayout.LayoutParams(MATCH, MATCH))
        root.addView(buildContent(), FrameLayout.LayoutParams(MATCH, MATCH))
        ripple = RippleView(this)
        root.addView(ripple, FrameLayout.LayoutParams(MATCH, MATCH))
        setContentView(root)

        hideSystemBars()
        themeSwitch.setDark(dark, false)
        applyPalette(current)

        // Launcher não deve fechar com o botão voltar
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {}
        })

        ContextCompat.registerReceiver(
            this, carReceiver, IntentFilter(ACTION_CAR_STATE), ContextCompat.RECEIVER_EXPORTED
        )
    }

    override fun onResume() {
        super.onResume()
        handler.post(tick)
    }

    override fun onPause() {
        handler.removeCallbacks(tick)
        super.onPause()
    }

    override fun onDestroy() {
        themeAnim?.cancel()
        unregisterReceiver(carReceiver)
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        val c = WindowInsetsControllerCompat(window, window.decorView)
        c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        c.hide(WindowInsetsCompat.Type.systemBars())
    }

    // ---------------------------------------------------------------- tema

    private fun reg(f: (Palette) -> Unit) {
        themed.add(f)
        f(current)
    }

    private fun applyPalette(p: Palette) {
        current = p
        for (f in themed) f(p)
    }

    private fun setDarkTheme(toDark: Boolean) {
        if (toDark == dark) return
        dark = toDark
        prefs.edit().putBoolean("dark", dark).apply()

        val from = current
        val to = if (dark) Palettes.DARK else Palettes.LIGHT
        themeAnim?.cancel()
        themeAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 800
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { applyPalette(Palettes.lerp(from, to, it.animatedFraction)) }
            start()
        }
        themeSwitch.setDark(dark, true)

        val a = IntArray(2)
        val b = IntArray(2)
        themeSwitch.getLocationInWindow(a)
        ripple.getLocationInWindow(b)
        ripple.start(
            a[0] - b[0] + themeSwitch.width / 2f,
            a[1] - b[1] + themeSwitch.height / 2f,
            rgba(ACCENT and 0xFFFFFF, 0.9f)
        )
    }

    // ---------------------------------------------------------------- estado do carro

    private fun setCar(index: Int, on: Boolean) {
        flags[index] = on
        car.setState(index, on)
        applyPalette(current)
    }

    private fun doorsText(): String {
        val names = listOf(
            "Porta do motorista aberta",
            "Porta do passageiro aberta",
            "Porta traseira esquerda aberta",
            "Porta traseira direita aberta",
            "Porta-malas aberto"
        )
        val open = names.filterIndexed { i, _ -> flags[i] }
        return when (open.size) {
            0 -> "Todas as portas fechadas"
            1 -> open[0]
            else -> "${open.size} portas abertas"
        }
    }

    // ---------------------------------------------------------------- ações

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    private fun launch(intent: Intent?, fail: String) {
        if (intent == null) {
            toast(fail)
            return
        }
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            toast(fail)
        }
    }

    private fun openPackage(pkg: String) =
        launch(packageManager.getLaunchIntentForPackage(pkg), "App não instalado: $pkg")

    /** Procura um app instalado pelo nome (útil pro CarPlay, que muda de central pra central). */
    private fun openByLabel(words: List<String>, fail: String) {
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = packageManager.queryIntentActivities(main, 0)
        val hit = apps.firstOrNull { ri ->
            val label = ri.loadLabel(packageManager).toString().lowercase()
            words.any { label.contains(it) }
        }
        val intent = hit?.let { packageManager.getLaunchIntentForPackage(it.activityInfo.packageName) }
        launch(intent, fail)
    }

    /** Controla qualquer app tocando música (Spotify, CarPlay...) pelos botões de mídia do Android. */
    private fun mediaKey(code: Int) {
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }

    private fun updateClock() {
        val now = Date()
        timeView.text = timeFormat.format(now)
        dateView.text = dateFormat.format(now).replace(".", "")
    }

    // ---------------------------------------------------------------- helpers de interface

    private fun px(v: Number): Int = (v.toFloat() * u).roundToInt()
    private fun pxf(v: Number): Float = v.toFloat() * u

    private fun lp(w: Int, h: Int, weight: Float = 0f) = LinearLayout.LayoutParams(w, h, weight)

    private fun rounded(view: View, radius: Number, fill: (Palette) -> Int, border: ((Palette) -> Int)? = null) {
        val bg = GradientDrawable().apply { cornerRadius = pxf(radius) }
        view.background = bg
        reg { p ->
            bg.setColor(fill(p))
            if (border != null) bg.setStroke(max(1, px(1)), border(p))
        }
    }

    private fun text(
        s: String, size: Number, color: (Palette) -> Int,
        medium: Boolean = false, spacing: Float = 0f
    ): TextView {
        val tv = TextView(this)
        tv.text = s
        tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, pxf(size))
        tv.typeface = Typeface.create(if (medium) "sans-serif-medium" else "sans-serif", Typeface.NORMAL)
        tv.letterSpacing = spacing
        tv.includeFontPadding = false
        reg { tv.setTextColor(color(it)) }
        return tv
    }

    /** Dá um "apertinho" visual ao tocar. */
    private fun pressable(v: View) {
        v.setOnTouchListener { view, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> view.animate().scaleX(0.95f).scaleY(0.95f).setDuration(80).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    view.animate().scaleX(1f).scaleY(1f).setDuration(140).start()
            }
            false
        }
    }

    // ---------------------------------------------------------------- montagem da tela

    private fun buildContent(): View {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(28), px(20), px(28), px(22))
        }
        col.addView(buildHeader(), lp(MATCH, px(52)))
        val body = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        col.addView(body, lp(MATCH, 0, 1f).apply { topMargin = px(14) })
        body.addView(buildLeft(), lp(0, MATCH, 330f))
        body.addView(buildCenter(), lp(0, MATCH, 464f).apply {
            marginStart = px(20)
            marginEnd = px(20)
        })
        body.addView(buildRight(), lp(0, MATCH, 390f))
        return col
    }

    private fun buildHeader(): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val left = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.BOTTOM or Gravity.START
        }
        timeView = text("--:--", 38, { it.text }, medium = true, spacing = -0.02f)
        dateView = text("", 15, { it.muted })
        left.addView(timeView, lp(WRAP, WRAP))
        left.addView(dateView, lp(WRAP, WRAP).apply {
            marginStart = px(14)
            bottomMargin = px(6)
        })
        row.addView(left, lp(0, MATCH, 330f).apply { marginEnd = px(20) })

        val mid = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        mid.addView(text("C3 Tendance", 20, { it.text }, medium = true, spacing = 0.02f), lp(WRAP, WRAP))
        mid.addView(text("2016 · BRANCO", 12, { it.faint }, spacing = 0.08f), lp(WRAP, WRAP).apply { topMargin = px(3) })
        row.addView(mid, lp(0, MATCH, 464f))

        val right = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL or Gravity.END }
        themeSwitch = ThemeSwitch(this)
        themeSwitch.contentDescription = "Alternar tema claro e escuro"
        themeSwitch.setOnClickListener { setDarkTheme(!dark) }
        reg { themeSwitch.palette = it }
        right.addView(themeSwitch, lp(px(86), px(46)))
        row.addView(right, lp(0, MATCH, 390f).apply { marginStart = px(20) })
        return row
    }

    private fun buildLeft(): View {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(16), px(16), px(16), px(16))
        }
        rounded(card, 22, { it.card }, { it.cardBorder })
        card.addView(text("ATALHOS", 12, { it.muted }, medium = true, spacing = 0.08f), lp(WRAP, WRAP))

        val items = listOf(
            Shortcut("Waze", Icons.NAV) { openPackage("com.waze") },
            Shortcut("Spotify", Icons.NOTE) { openPackage("com.spotify.music") },
            Shortcut("CarPlay", Icons.CAR) {
                openByLabel(listOf("carplay", "zlink", "carlink"), "App do CarPlay não encontrado")
            },
            Shortcut("Telefone", Icons.PHONE) {
                launch(Intent(Intent.ACTION_DIAL), "Nenhum app de telefone encontrado")
            },
            Shortcut("Câmera", Icons.CAMERA) {
                openByLabel(listOf("câmera", "camera"), "App de câmera não encontrado")
            },
            Shortcut("Ajustes", Icons.SLIDERS) {
                launch(Intent(Settings.ACTION_SETTINGS), "Ajustes indisponíveis")
            }
        )
        val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        for (r in 0 until 3) {
            val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for (c in 0 until 2) {
                line.addView(tile(items[r * 2 + c]), lp(0, MATCH, 1f).apply {
                    if (c == 0) marginEnd = px(10)
                })
            }
            grid.addView(line, lp(MATCH, 0, 1f).apply {
                if (r < 2) bottomMargin = px(10)
            })
        }
        card.addView(grid, lp(MATCH, 0, 1f).apply { topMargin = px(12) })
        col.addView(card, lp(MATCH, 0, 1f))

        // Clima (ainda sem fonte de dados)
        val w = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(px(16), px(14), px(16), px(14))
        }
        rounded(w, 22, { it.card }, { it.cardBorder })
        val cloud = IconView(this, Icons.CLOUD, 1.6f)
        reg { cloud.color = it.accentInk }
        w.addView(cloud, lp(px(44), px(44)))
        w.addView(text("--°", 44, { it.text }, medium = true, spacing = -0.02f), lp(WRAP, WRAP).apply { marginStart = px(14) })
        val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        info.addView(text("Clima", 14, { it.text }), lp(WRAP, WRAP))
        info.addView(text("Em breve", 14, { it.muted }), lp(WRAP, WRAP).apply { topMargin = px(3) })
        w.addView(info, lp(WRAP, WRAP).apply { marginStart = px(14) })
        col.addView(w, lp(MATCH, WRAP).apply { topMargin = px(14) })
        return col
    }

    private fun tile(s: Shortcut): View {
        val t = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        rounded(t, 18, { it.tile }, { it.tileBorder })
        val icon = IconView(this, s.icon)
        reg { icon.color = it.accentInk }
        t.addView(icon, lp(px(40), px(40)))
        t.addView(text(s.label, 15, { it.text }, medium = true), lp(WRAP, WRAP).apply { topMargin = px(12) })
        t.contentDescription = s.label
        t.setOnClickListener { s.action() }
        pressable(t)
        return t
    }

    private fun buildCenter(): View {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }

        val pills = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        pills.addView(pill(true), lp(WRAP, WRAP))
        pills.addView(pill(false), lp(WRAP, WRAP).apply { marginStart = px(10) })
        col.addView(pills, lp(WRAP, WRAP))

        car = CarView(this)
        car.contentDescription = "C3 Tendance visto de cima, mostrando farol e portas"
        reg { car.palette = it }
        col.addView(car, lp(MATCH, 0, 1f).apply { topMargin = px(10) })

        col.addView(
            text("MODO TESTE · SIMULA OS SINAIS DO CARRO", 12, { it.faint }, spacing = 0.08f),
            lp(WRAP, WRAP).apply { topMargin = px(8) }
        )

        val defs = listOf(
            Triple("Farol", 5, FAROL_ON),
            Triple("Motorista", 0, DOOR_ON),
            Triple("Passageiro", 1, DOOR_ON),
            Triple("Traseira esq.", 2, DOOR_ON),
            Triple("Traseira dir.", 3, DOOR_ON),
            Triple("Porta-malas", 4, DOOR_ON)
        )
        for (r in 0 until 2) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for (c in 0 until 3) {
                val d = defs[r * 3 + c]
                row.addView(chip(d.first, d.second, d.third), lp(0, px(46), 1f).apply {
                    if (c < 2) marginEnd = px(8)
                })
            }
            col.addView(row, lp(MATCH, WRAP).apply { topMargin = px(8) })
        }
        return col
    }

    private fun pill(farol: Boolean): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(px(14), px(6), px(14), px(6))
        }
        rounded(row, 24, { it.pill })
        val dot = View(this)
        val dotBg = GradientDrawable().apply { shape = GradientDrawable.OVAL }
        dot.background = dotBg
        val tv = text("", 14, { it.text })
        row.addView(dot, lp(px(8), px(8)))
        row.addView(tv, lp(WRAP, WRAP).apply { marginStart = px(8) })
        reg { p ->
            if (farol) {
                tv.text = if (flags[5]) "Farol aceso" else "Farol apagado"
                dotBg.setColor(if (flags[5]) FAROL_ON else p.faint)
            } else {
                val anyOpen = (0..4).any { flags[it] }
                tv.text = doorsText()
                dotBg.setColor(if (anyOpen) DOOR_ON else DOORS_OK)
            }
        }
        return row
    }

    private fun chip(label: String, index: Int, onColor: Int): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val bg = GradientDrawable().apply { cornerRadius = pxf(14) }
        row.background = bg
        val dot = View(this)
        val dotBg = GradientDrawable().apply { shape = GradientDrawable.OVAL }
        dot.background = dotBg
        val tv = TextView(this)
        tv.text = label
        tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, pxf(14))
        tv.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        tv.includeFontPadding = false
        row.addView(dot, lp(px(8), px(8)))
        row.addView(tv, lp(WRAP, WRAP).apply { marginStart = px(8) })
        row.contentDescription = label
        row.setOnClickListener { setCar(index, !flags[index]) }
        pressable(row)
        reg { p ->
            val on = flags[index]
            bg.setColor(if (on) rgba(ACCENT and 0xFFFFFF, 0.18f) else p.chipOff)
            bg.setStroke(max(1, px(1)), if (on) p.accentInk else p.chipOffBorder)
            tv.setTextColor(if (on) p.chipOnText else p.chipOffText)
            dotBg.setColor(if (on) onColor else p.faint)
        }
        return row
    }

    private fun buildRight(): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(px(20), px(20), px(20), px(20))
        }
        rounded(card, 26, { it.big }, { it.bigBorder })

        card.addView(
            text("TOCANDO AGORA", 13, { it.muted }, medium = true, spacing = 0.08f),
            lp(WRAP, WRAP).apply { gravity = Gravity.START }
        )
        card.addView(View(this), lp(MATCH, 0, 1f))

        val art = FrameLayout(this)
        art.background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR, intArrayOf(ACCENT, 0xFF1B2433.toInt())
        ).apply { cornerRadius = pxf(28) }
        val note = IconView(this, Icons.NOTE, 1.6f)
        note.color = INK
        art.addView(note, FrameLayout.LayoutParams(px(80), px(80), Gravity.CENTER))
        card.addView(art, lp(px(190), px(190)))

        card.addView(View(this), lp(MATCH, 0, 0.6f))
        val title = text("Sem música tocando", 28, { it.text }, medium = true)
        title.gravity = Gravity.CENTER
        card.addView(title, lp(MATCH, WRAP))
        val sub = text("Abra o CarPlay ou o Spotify", 17, { it.muted })
        sub.gravity = Gravity.CENTER
        card.addView(sub, lp(MATCH, WRAP).apply { topMargin = px(6) })
        card.addView(View(this), lp(MATCH, 0, 1f))

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        controls.addView(
            roundBtn(Icons.PREV, 32, 1.8f, false, "Faixa anterior") { mediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS) },
            lp(px(76), px(76))
        )
        controls.addView(
            roundBtn(Icons.PAUSE, 38, 2.4f, true, "Tocar ou pausar") { mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) },
            lp(px(96), px(96)).apply {
                marginStart = px(24)
                marginEnd = px(24)
            }
        )
        controls.addView(
            roundBtn(Icons.NEXT, 32, 1.8f, false, "Próxima faixa") { mediaKey(KeyEvent.KEYCODE_MEDIA_NEXT) },
            lp(px(76), px(76))
        )
        card.addView(controls, lp(WRAP, WRAP))
        return card
    }

    private fun roundBtn(
        icon: String, iconSize: Int, stroke: Float, primary: Boolean,
        desc: String, action: () -> Unit
    ): View {
        val f = FrameLayout(this)
        val bg = GradientDrawable().apply { shape = GradientDrawable.OVAL }
        f.background = bg
        val ic = IconView(this, icon, stroke)
        reg { p ->
            if (primary) {
                bg.setColor(ACCENT)
                ic.color = INK
            } else {
                bg.setColor(p.btn)
                bg.setStroke(max(1, px(1)), p.btnBorder)
                ic.color = p.text
            }
        }
        f.addView(ic, FrameLayout.LayoutParams(px(iconSize), px(iconSize), Gravity.CENTER))
        f.contentDescription = desc
        f.setOnClickListener { action() }
        pressable(f)
        return f
    }
}
