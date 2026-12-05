package com.mexaclic.ads

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.FrameLayout
import android.widget.TextView

/** Intersticial, recompensado o app open, según el formato del ID. Carga con antelación y muestra en una pausa natural. */
class MexaclicFullscreenAd(private val unitId: String) {
    var listener: AdListener? = null
    private var ad: Ad? = null
    private var loading = false

    /** Un anuncio vence una hora después de cargarse. */
    val isReady: Boolean get() = ad?.let { it.expiresAt > System.currentTimeMillis() + 5000 } == true

    fun load() {
        if (loading || isReady) return
        loading = true
        val m = runCatching { MexaclicAds.app.resources.displayMetrics }.getOrNull()
        val w = m?.let { (it.widthPixels / it.density).toInt() } ?: 360; val h = m?.let { (it.heightPixels / it.density).toInt() } ?: 640
        MexaclicAds.request(unitId, w, h) { a, e ->
            loading = false; ad = a
            if (a != null) listener?.onAdLoaded() else listener?.onAdFailed(e!!)
        }
    }

    /** Devuelve false si todavía no hay anuncio: la app sigue su flujo normal. */
    fun show(activity: Activity): Boolean {
        val a = ad?.takeIf { isReady } ?: return false
        if (MexaclicAdActivity.current != null) return false
        ad = null
        MexaclicAdActivity.current = a to listener
        activity.startActivity(Intent(activity, MexaclicAdActivity::class.java))
        return true
    }
}

/** No exportada: solo la abre el SDK. */
class MexaclicAdActivity : Activity() {
    companion object { internal var current: Pair<Ad, AdListener?>? = null }

    private lateinit var ad: Ad
    private var ls: AdListener? = null
    private var web: AdWeb? = null
    private var left = 0
    private var rewarded = false
    private var muted = false
    private var ready = false
    private lateinit var x: TextView
    private val tick = object : Runnable {
        override fun run() {
            if (hasWindowFocus() && ready) left--
            if (left <= 0) { if (ad.kind != "video") reward(); label() } else { label(); x.postDelayed(this, 1000) }
        }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val c = current ?: return finish()
        ad = c.first; ls = c.second
        val rew = ad.format == "rewarded"
        left = if (rew) 15 else 5
        val root = FrameLayout(this).apply { setBackgroundColor(0xFF0B1220.toInt()) }
        val m = resources.displayMetrics
        val v = AdWeb(this, ad) { e ->
            when (e) {
                "ready" -> if (!ready) { ready = true; MexaclicAds.track(ad, "impression"); Watch(root, ad).start(); ls?.onAdImpression() }
                "click" -> ls?.onAdClicked()
                "muted" -> muted = true
                "complete" -> reward()
                "close" -> { muted = true; finish() } // cerrar antes de tiempo renuncia a la recompensa
                "error" -> { ls?.onAdFailed("La creatividad no cargó"); finish() }
            }
        }
        web = v
        root.addView(v, FrameLayout.LayoutParams(if (ad.width > 0) minOf(px(ad.width), m.widthPixels) else -1, if (ad.height > 0) minOf(px(ad.height), m.heightPixels - px(72)) else -1, Gravity.CENTER))
        x = TextView(this).apply {
            setTextColor(Color.WHITE); textSize = 14f; typeface = Brand.bold; gravity = Gravity.CENTER; minWidth = px(48); minHeight = px(48); setPadding(px(16), 0, px(16), 0)
            background = GradientDrawable().apply { cornerRadius = px(24).toFloat(); setColor(0xCC1B2740.toInt()); setStroke(px(1), 0x66FFFFFF) }
            setOnClickListener { if (left <= 0) finish() }
        }
        root.addView(x, FrameLayout.LayoutParams(-2, px(48), Gravity.TOP or Gravity.END).apply { setMargins(px(12), px(12), px(12), 0) })
        root.setOnApplyWindowInsetsListener { w, i ->
            @Suppress("DEPRECATION")
            if (android.os.Build.VERSION.SDK_INT >= 30) i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()).let { w.setPadding(it.left, it.top, it.right, it.bottom) }
            else w.setPadding(i.systemWindowInsetLeft, i.systemWindowInsetTop, i.systemWindowInsetRight, i.systemWindowInsetBottom)
            i
        }
        setContentView(root); label(); v.start()
        x.postDelayed(tick, 1000)
        // Si la creatividad no responde, nadie se queda atrapado en la pantalla.
        x.postDelayed({ if (!ready && !isFinishing) { ls?.onAdFailed("Tiempo de espera agotado"); finish() } }, 8000)
        // Con target 36 o superior el gesto Atrás no pasa por onBackPressed.
        if (android.os.Build.VERSION.SDK_INT >= 33) onBackInvokedDispatcher.registerOnBackInvokedCallback(0) { if (left <= 0) finish() }
    }

    private fun label() {
        x.text = if (left > 0) (if (ad.format == "rewarded") "Recompensa en $left s" else "Cerrar en $left s") else "✕"
        x.contentDescription = if (left > 0) x.text else "Cerrar anuncio"
    }

    private fun reward() {
        if (ad.format != "rewarded" || rewarded || muted) return
        rewarded = true
        MexaclicAds.track(ad, "reward")
        ls?.onReward(ad.reward?.optInt("amount", 1) ?: 1, ad.reward?.optString("name") ?: "recompensa")
    }

    @Deprecated("Solo Android 12 y anteriores") @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
    override fun onBackPressed() { if (left <= 0) super.onBackPressed() }
    override fun onPause() { web?.onPause(); super.onPause() }
    override fun onResume() { super.onResume(); web?.onResume() }
    override fun onDestroy() {
        if (::x.isInitialized) x.handler?.removeCallbacksAndMessages(null)
        web?.kill(); web = null
        if (isFinishing && ::ad.isInitialized) { current = null; ls?.onAdClosed(); ls = null }
        super.onDestroy()
    }
}
