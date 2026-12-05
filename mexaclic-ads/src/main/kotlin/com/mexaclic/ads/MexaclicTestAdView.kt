package com.mexaclic.ads

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.mexaclic.ads.sdk.R

/** Versión nativa de MexaClicTestAd: funciona sin red. Uso: `MexaclicTestAdView(context, Variant.BANNER).apply { onClose = { … } }` */
class MexaclicTestAdView @JvmOverloads constructor(
    c: Context, a: AttributeSet? = null,
    val variant: Variant = Variant.CARD, private val english: Boolean = false,
) : FrameLayout(c, a) {
    constructor(c: Context, variant: Variant, english: Boolean = false) : this(c, null, variant, english)

    enum class Variant(val w: Int, val h: Int) { BANNER_SMALL(320, 50), BANNER(320, 100), CARD(300, 250), INTERSTITIAL(320, 480) }

    var onClose: (() -> Unit)? = null
    var onCtaClick: (() -> Unit)? = null
    private fun t(es: String, en: String) = if (english) en else es
    private val row = variant.h <= 100
    private val mini = variant.h <= 50

    val title = label(t("Tu anuncio aparecerá aquí", "Your ad will appear here"), if (mini) 12.5f else if (variant == Variant.INTERSTITIAL) 24f else 16f, true, 0xFF0B1F3A.toInt())
    val description = label(t("La integración funciona. No genera ingresos ni cargos.", "Your integration works. No earnings, no charges."), if (variant == Variant.INTERSTITIAL) 15f else 12.5f, false, 0xFF40506B.toInt())
    val cta = label(t("Probar clic", "Test click"), 13f, true, Color.WHITE).apply {
        background = round(99, Brand.BLUE); gravity = Gravity.CENTER; setPadding(d(16), 0, d(16), 0); minHeight = d(if (mini) 30 else 36)
        setOnClickListener { onCtaClick?.invoke() }
    }
    private val mascot = ImageView(c).apply { setImageResource(R.drawable.mexaclic_mascota); scaleType = ImageView.ScaleType.FIT_CENTER; contentDescription = t("Mascota de MexaClic", "MexaClic mascot") }
    private val tip = LinearLayout(c).apply {
        orientation = if (row) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL; gravity = Gravity.CENTER; setBackgroundColor(0xF7FFFFFF.toInt()); visibility = GONE; isClickable = true; setPadding(d(12), d(2), d(12), d(2))
        addView(label(t("Anuncio de prueba servido por MexaClic Ads", "Test ad served by MexaClic Ads"), if (mini) 12f else 14f, true, 0xFF0B1F3A.toInt()).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(if (row) 0 else -2, -2, if (row) 1f else 0f))
        addView(label(t("Entendido", "Got it"), 13f, true, 0xFF0062D6.toInt()).apply { gravity = Gravity.CENTER; setPadding(d(12), d(12), d(12), d(12)); setOnClickListener { this@MexaclicTestAdView.tipVisible(false) } })
    }
    private val float = ObjectAnimator.ofFloat(mascot, View.TRANSLATION_Y, 0f, -d(6).toFloat()).apply { duration = 1600; repeatCount = ValueAnimator.INFINITE; repeatMode = ValueAnimator.REVERSE; interpolator = AccelerateDecelerateInterpolator() }

    init {
        contentDescription = t("Anuncio de prueba", "Test ad")
        background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xFFFFF6E4.toInt(), 0xFFF2F8FF.toInt(), 0xFFE3F7EF.toInt())).apply { setStroke(d(1), 0xFFCFE0F7.toInt()) }
        clipToPadding = false
        val badge = label(t("Anuncio de prueba", "Test Ad"), if (mini) 9f else 11f, true, 0xFF0B1F3A.toInt()).apply { background = Ring(d(1) * 1.5f); setPadding(d(9), d(if (mini) 0 else 2), d(9), d(if (mini) 0 else 2)) }
        if (row) {
            val body = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL }
            body.addView(badge, LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = d(if (mini) 1 else 5) })
            title.maxLines = if (mini) 1 else 2; title.ellipsize = TextUtils.TruncateAt.END; body.addView(title)
            if (!mini) body.addView(cta, LinearLayout.LayoutParams(-2, d(32)).apply { topMargin = d(4) })
            val line = LinearLayout(c).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(d(6), d(4), d(if (mini) 64 else 10), d(4)) }
            line.addView(mascot, LinearLayout.LayoutParams(d(if (mini) 42 else 86), -1).apply { marginEnd = d(8) })
            line.addView(body, LinearLayout.LayoutParams(0, -2, 1f))
            addView(line, LayoutParams(-1, -1))
        } else {
            val col = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(d(14), d(34), d(14), d(14)) }
            title.gravity = Gravity.CENTER; description.gravity = Gravity.CENTER
            col.addView(mascot, LinearLayout.LayoutParams(-1, 0, 1f).apply { bottomMargin = d(6) })
            col.addView(title); col.addView(description)
            col.addView(cta, LinearLayout.LayoutParams(-2, d(if (variant == Variant.INTERSTITIAL) 48 else 38)).apply { topMargin = d(8) })
            addView(col, LayoutParams(-1, -1))
            addView(badge, LayoutParams(-2, -2, Gravity.TOP or Gravity.START).apply { setMargins(d(8), d(8), 0, 0) })
        }
        addView(tip, LayoutParams(-1, -1))
        val caps = LinearLayout(c).apply { background = round(99, 0xF2FFFFFF.toInt()).apply { setStroke(d(1), 0xFFBCD7F8.toInt()) } }
        caps.addView(button(Glyph(true), t("Información del anuncio", "Ad information")) { tipVisible(tip.visibility != VISIBLE) })
        caps.addView(button(Glyph(false), t("Cerrar anuncio", "Close ad")) { visibility = GONE; onClose?.invoke() })
        addView(caps, LayoutParams(-2, -2, (if (mini) Gravity.CENTER_VERTICAL else Gravity.TOP) or Gravity.END).apply { setMargins(0, d(4), d(4), d(4)) })
        Brand.onReady { fun f(v: View) { if (v is TextView) v.typeface = if (v.tag == true) Brand.bold else Brand.regular else if (v is android.view.ViewGroup) for (i in 0 until v.childCount) f(v.getChildAt(i)) }; f(this) }
    }

    override fun onMeasure(ws: Int, hs: Int) {
        val w = d(variant.w).let { if (MeasureSpec.getMode(ws) == MeasureSpec.UNSPECIFIED) it else minOf(it, MeasureSpec.getSize(ws)) }
        val h = if (MeasureSpec.getMode(hs) == MeasureSpec.EXACTLY) MeasureSpec.getSize(hs) else d(variant.h)
        super.onMeasure(MeasureSpec.makeMeasureSpec(if (MeasureSpec.getMode(ws) == MeasureSpec.EXACTLY) MeasureSpec.getSize(ws) else w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY))
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); if (ValueAnimator.areAnimatorsEnabled()) float.start() }
    override fun onDetachedFromWindow() { float.cancel(); super.onDetachedFromWindow() }

    private fun tipVisible(s: Boolean) { tip.visibility = if (s) VISIBLE else GONE }
    private fun d(v: Int) = context.px(v)
    private fun round(r: Int, color: Int) = GradientDrawable().apply { cornerRadius = d(r).toFloat(); setColor(color) }
    private fun label(s: String, size: Float, b: Boolean, color: Int) = TextView(context).apply { text = s; textSize = size; setTextColor(color); tag = b; typeface = if (b) Brand.bold else Brand.regular; includeFontPadding = false }
    private fun button(g: Drawable, desc: String, f: () -> Unit) = ImageView(context).apply {
        setImageDrawable(g); contentDescription = desc; tooltipText = desc; isFocusable = true; setPadding(d(4), d(3), d(4), d(3)); layoutParams = LinearLayout.LayoutParams(d(30), d(28)); setOnClickListener { f() }
    }

    /** Borde con los tres colores de la marca. */
    private class Ring(private val w: Float) : Drawable() {
        private val fill = Paint(1).apply { color = Color.WHITE }; private val line = Paint(1).apply { style = Paint.Style.STROKE; strokeWidth = w }
        override fun onBoundsChange(b: android.graphics.Rect) { line.shader = LinearGradient(b.left.toFloat(), 0f, b.right.toFloat(), 0f, intArrayOf(Brand.BLUE, Brand.GREEN, Brand.ORANGE), null, Shader.TileMode.CLAMP) }
        override fun draw(c: Canvas) { val b = bounds; val h = w / 2; val r = b.height() / 2f; for (p in arrayOf(fill, line)) c.drawRoundRect(b.left + h, b.top + h, b.right - h, b.bottom - h, r, r, p) }
        override fun setAlpha(a: Int) {}
        override fun setColorFilter(f: android.graphics.ColorFilter?) {}
        @Deprecated("Requerido por la plataforma") override fun getOpacity() = android.graphics.PixelFormat.TRANSLUCENT
    }

    /** Los dos SVG entregados para la marca, en su cuadrícula de 20×20. */
    private class Glyph(private val info: Boolean) : Drawable() {
        private val s = Paint(1).apply { color = Brand.BLUE; style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
        private val f = Paint(1).apply { color = Brand.BLUE }
        private val tri = Path().apply { moveTo(4.5f, 3.5f); lineTo(16.5f, 10f); lineTo(4.5f, 16.5f); close() }
        override fun draw(c: Canvas) {
            c.save(); c.translate(bounds.left.toFloat(), bounds.top.toFloat()); c.scale(bounds.width() / 20f, bounds.height() / 20f)
            if (info) { s.strokeWidth = 1.6f; c.drawPath(tri, s); c.drawCircle(7.9f, 7.5f, 1f, f); s.strokeWidth = 1.7f; c.drawLine(7.9f, 9.7f, 7.9f, 12.8f, s) }
            else { s.strokeWidth = 2.2f; c.drawLine(5f, 5f, 15f, 15f, s); c.drawLine(15f, 5f, 5f, 15f, s) }
            c.restore()
        }
        override fun getIntrinsicWidth() = 60
        override fun getIntrinsicHeight() = 60
        override fun setAlpha(a: Int) {}
        override fun setColorFilter(f: android.graphics.ColorFilter?) {}
        @Deprecated("Requerido por la plataforma") override fun getOpacity() = android.graphics.PixelFormat.TRANSLUCENT
    }
}
