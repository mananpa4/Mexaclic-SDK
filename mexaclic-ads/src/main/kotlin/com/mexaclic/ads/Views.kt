package com.mexaclic.ads

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Rect
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout

internal fun Context.px(dp: Int) = (dp * resources.displayMetrics.density + .5f).toInt()

/** Abre el destino fuera de la app. Solo esquemas seguros: nunca intent:// ni file://. */
internal fun Context.openAd(u: Uri): Boolean {
    if (u.scheme !in setOf("http", "https", "market")) return false
    return runCatching { startActivity(Intent(Intent.ACTION_VIEW, u).addCategory(Intent.CATEGORY_BROWSABLE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
}

/** WebView cerrado a lo mínimo que necesita una creatividad. */
@SuppressLint("SetJavaScriptEnabled", "ViewConstructor")
internal class AdWeb(c: Context, private val ad: Ad, private val on: (String) -> Unit) : WebView(c) {
    private val main = Handler(Looper.getMainLooper())
    private var dead = false

    init {
        setBackgroundColor(Color.TRANSPARENT)
        isVerticalScrollBarEnabled = false; isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
        settings.apply {
            javaScriptEnabled = true; domStorageEnabled = false; allowFileAccess = false; allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW; mediaPlaybackRequiresUserGesture = false
            javaScriptCanOpenWindowsAutomatically = false; setSupportMultipleWindows(false); setGeolocationEnabled(false)
            userAgentString = MexaclicAds.ua
        }
        android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
        // El puente solo recibe un texto corto y lo compara con una lista fija.
        addJavascriptInterface(object {
            @JavascriptInterface fun postMessage(m: String?) { if (m in setOf("ready", "close", "muted", "complete", "error")) main.post { if (!dead) on(m!!) } }
        }, "MexaclicNative")
        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
                // Sin un toque real del usuario no hay clic.
                if (r.hasGesture() && context.openAd(r.url)) on("click")
                return true
            }
            override fun onReceivedError(v: WebView, r: WebResourceRequest, e: WebResourceError) { if (r.isForMainFrame) on("error") }
            override fun onReceivedHttpError(v: WebView, r: WebResourceRequest, e: WebResourceResponse) { if (r.isForMainFrame) on("error") }
            override fun onRenderProcessGone(v: WebView, d: RenderProcessGoneDetail): Boolean { on("error"); return true } // sin esto, el fallo cerraría la app anfitriona
        }
    }

    fun start() = loadUrl(ad.renderUrl)
    fun kill() { if (dead) return; dead = true; (parent as? ViewGroup)?.removeView(this); destroy() }
}

/** Mide visibilidad real: 50 % de los píxeles durante 1 s (2 s en video). */
internal class Watch(private val v: View, private val ad: Ad) : Runnable {
    private val h = Handler(Looper.getMainLooper()); private val r = Rect(); private var seen = 0
    fun start() { h.postDelayed(this, 250) }
    fun stop() = h.removeCallbacks(this)
    val visible: Boolean get() = v.isShown && v.hasWindowFocus() && v.width > 0 && v.getGlobalVisibleRect(r) && r.width().toLong() * r.height() * 2 >= v.width.toLong() * v.height
    override fun run() {
        seen = if (visible) seen + 250 else 0
        if (seen >= if (ad.kind == "video") 2000 else 1000) MexaclicAds.track(ad, "viewable") else start()
    }
}

/** Banner fijo, adaptable, in-feed, in-article o anclado. Define [adUnitId] y llama a [loadAd]. */
class MexaclicBannerView @JvmOverloads constructor(c: Context, a: AttributeSet? = null) : FrameLayout(c, a) {
    var adUnitId = ""
    var listener: AdListener? = null
    /** Ancho en dp que se pide al servidor; 0 usa el ancho disponible. */
    var requestWidth = 0

    private var web: AdWeb? = null; private var watch: Watch? = null; private var gen = 0
    private val again = Runnable { if (isShown && hasWindowFocus()) loadAd() else schedule() }
    private var every = 0
    private fun schedule() { removeCallbacks(again); if (every >= 30) postDelayed(again, every * 1000L) }

    fun loadAd() {
        val g = ++gen; removeCallbacks(again)
        val w = if (requestWidth > 0) requestWidth else ((if (width > 0) width else resources.displayMetrics.widthPixels) / resources.displayMetrics.density).toInt()
        MexaclicAds.request(adUnitId, w, 0) { ad, err ->
            if (g != gen) return@request
            if (ad == null) { listener?.onAdFailed(err!!); schedule(); return@request }
            clear()
            every = ad.refresh
            val v = AdWeb(context, ad) { m ->
                if (g == gen) when (m) {
                    "ready" -> if (ad.sent.add("_ready")) { MexaclicAds.track(ad, "impression"); watch = Watch(this, ad).also { it.start() }; listener?.onAdLoaded(); listener?.onAdImpression(); schedule() }
                    "click" -> listener?.onAdClicked()
                    "close" -> { destroy(); visibility = GONE; listener?.onAdClosed() }
                    "error" -> { clear(); listener?.onAdFailed("La creatividad no cargó") }
                }
            }
            web = v
            addView(v, LayoutParams(if (ad.width > 0) context.px(ad.width) else LayoutParams.MATCH_PARENT, context.px(if (ad.height > 0) ad.height else 50), Gravity.CENTER))
            v.start()
        }
    }

    private fun clear() { watch?.stop(); watch = null; web?.kill(); web = null }
    fun destroy() { gen++; every = 0; removeCallbacks(again); clear() }
    override fun onDetachedFromWindow() { removeCallbacks(again); watch?.stop(); super.onDetachedFromWindow() }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); if (web != null) { schedule(); watch?.start() } }
}

/** Anuncio nativo: tú dibujas los textos y registras la vista. */
class MexaclicNativeAd private constructor(private val ad: Ad) {
    val headline: String get() = s("headline"); val body: String get() = s("body"); val callToAction: String get() = s("cta")
    val advertiser: String get() = s("brand"); val imageUrl: String? get() = ad.native?.optString("image")?.takeIf { it.startsWith("http") }
    val isTest get() = ad.test
    private fun s(k: String) = ad.native?.optString(k).orEmpty()

    /** La vista debe mostrar [LABEL]. La impresión se cuenta cuando al menos la mitad es visible. */
    fun register(view: View, clickable: View = view, listener: AdListener? = null) {
        val w = Watch(view, ad)
        val t = object : Runnable { override fun run() { if (w.visible) { MexaclicAds.track(ad, "impression"); listener?.onAdImpression(); w.start() } else if (view.isAttachedToWindow) view.postDelayed(this, 250) } }
        view.post(t)
        view.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {}
            override fun onViewDetachedFromWindow(v: View) { w.stop(); view.removeCallbacks(t) }
        })
        clickable.setOnClickListener { if ("impression" in ad.sent && it.context.openAd(Uri.parse(ad.clickUrl))) listener?.onAdClicked() }
    }

    companion object {
        const val LABEL = "Anuncio"
        fun load(unitId: String, done: (MexaclicNativeAd?, String?) -> Unit) = MexaclicAds.request(unitId, 320, 0) { a, e ->
            if (a?.native != null) done(MexaclicNativeAd(a), null) else done(null, e ?: "La respuesta no trae un anuncio nativo")
        }
    }
}
