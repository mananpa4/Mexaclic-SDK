package com.mexaclic.ads

import android.content.Context
import android.graphics.Typeface
import android.graphics.fonts.Font
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.FontRequest
import android.provider.FontsContract
import android.util.Log
import android.webkit.WebSettings
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import java.util.concurrent.Executors

/** Punto de entrada del SDK. Sin dependencias: solo el framework de Android. */
object MexaclicAds {
    const val VERSION = "1.0.0"

    /** IDs universales de TEST. Nunca generan ingresos ni cargos. */
    object TestIds {
        private const val P = "Web-Test-Ads-MEXACLICTEST/00000000"
        const val BANNER = P + "01"
        const val ADAPTIVE_BANNER = P + "02"
        const val NATIVE = P + "03"
        const val IN_FEED = P + "04"
        const val IN_ARTICLE = P + "05"
        const val ANCHOR = P + "06"
        const val INTERSTITIAL = P + "07"
        const val REWARDED = P + "08"
        const val VIDEO = P + "09"
        const val APP_OPEN = P + "11"
        const val CAROUSEL = P + "12"
        const val CATALOG = P + "13"
    }

    internal lateinit var app: Context
    private var base = "https://ads.mexaclic.com"
    private val io = Executors.newFixedThreadPool(3) { r -> Thread(r, "mexaclic").apply { isDaemon = true } }
    private val main = Handler(Looper.getMainLooper())
    internal val ua by lazy { runCatching { WebSettings.getDefaultUserAgent(app) }.getOrDefault("Android ${Build.VERSION.RELEASE} Mobile") + " MexaclicSDK/$VERSION" }

    /** Guarda la decisión de consentimiento del usuario. Sin consentimiento no se envía ningún identificador. */
    var personalizedAds: Boolean
        get() = ready && prefs().getBoolean("consent", false)
        set(v) { check(ready) { "Llama antes a MexaclicAds.initialize()" }; prefs().edit().putBoolean("consent", v).apply { if (!v) remove("vid") }.apply() }

    private val ready get() = ::app.isInitialized
    private fun prefs() = app.getSharedPreferences("mexaclic_ads", Context.MODE_PRIVATE)

    /** [serverUrl] solo se cambia para probar contra un servidor propio, por ejemplo http://localhost:8080/mexaclic. */
    @JvmStatic @JvmOverloads
    fun initialize(context: Context, serverUrl: String = "https://ads.mexaclic.com") {
        app = context.applicationContext
        base = serverUrl.trimEnd('/')
        Brand.load()
    }

    internal fun vid(): String = prefs().let { p -> p.getString("vid", null) ?: UUID.randomUUID().toString().replace("-", "").also { p.edit().putString("vid", it).apply() } }

    internal fun request(unit: String, w: Int, h: Int, done: (Ad?, String?) -> Unit) {
        if (!ready) return done(null, "Llama antes a MexaclicAds.initialize()")
        io.execute {
            val r = runCatching {
                val b = JSONObject().put("unit", unit).put("w", w).put("h", h).put("bundle", app.packageName).put("sdk", "android/$VERSION")
                    .put("lang", app.resources.configuration.locales[0].language).put("consent", if (personalizedAds) 1 else 0)
                if (personalizedAds) b.put("vid", vid())
                Ad(post("$base/v1/ad/request", b))
            }
            main.post {
                val ad = r.getOrNull()
                if (ad != null && ad.filled) done(ad, null) else done(null, r.exceptionOrNull()?.let { it.message ?: "Error de red" } ?: "Sin anuncio disponible")
            }
        }
    }

    internal fun track(ad: Ad, type: String) {
        if (!ad.sent.add(type)) return
        io.execute { runCatching { post(ad.eventUrl, JSONObject().put("token", ad.eventToken).put("type", type)) }.onFailure { Log.w("MexaclicAds", "Evento $type no enviado: ${it.message}") } }
    }

    private fun post(url: String, body: JSONObject): JSONObject {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"; c.connectTimeout = 8000; c.readTimeout = 8000; c.doOutput = true; c.instanceFollowRedirects = false
            c.setRequestProperty("Content-Type", "application/json"); c.setRequestProperty("User-Agent", ua)
            c.outputStream.use { it.write(body.toString().toByteArray()) }
            val ok = c.responseCode in 200..299
            val j = runCatching { JSONObject((if (ok) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()) }.getOrDefault(JSONObject())
            if (!ok) throw IllegalStateException(j.optString("error", "HTTP ${c.responseCode}"))
            return j
        } finally { c.disconnect() }
    }
}

/** Eventos comunes a todos los formatos. Todos llegan en el hilo principal. */
interface AdListener {
    fun onAdLoaded() {}
    fun onAdFailed(message: String) {}
    fun onAdImpression() {}
    fun onAdClicked() {}
    fun onAdClosed() {}
    /** Solo en recompensados, una vez por anuncio. Confirma la recompensa en tu servidor. */
    fun onReward(amount: Int, name: String) {}
}

/** Respuesta del servidor. */
internal class Ad(j: JSONObject) {
    val filled = j.optBoolean("filled")
    val test = j.optString("env") == "test"
    val format: String = j.optString("format")
    val kind: String = j.optString("kind")
    val width = j.optInt("width")
    val height = j.optInt("height")
    val renderUrl: String = j.optString("render_url")
    val clickUrl: String = j.optString("click_url")
    val eventUrl: String = j.optString("event_url")
    val eventToken: String = j.optString("event_token")
    val refresh = j.optInt("refresh")
    val expiresAt = System.currentTimeMillis() + j.optInt("expires_in", 3600) * 1000L
    val native: JSONObject? = j.optJSONObject("native")
    val reward: JSONObject? = j.optJSONObject("reward")
    val sent: MutableSet<String> = java.util.Collections.synchronizedSet(HashSet())
}

/** Tipografía y colores de la marca. Google Sans se pide al proveedor del sistema, sin empaquetar archivos. */
object Brand {
    const val BLUE = 0xFF0070F3.toInt()
    const val GREEN = 0xFF10B981.toInt()
    const val ORANGE = 0xFFF59E0B.toInt()

    @Volatile var regular: Typeface = Typeface.create("google-sans", Typeface.NORMAL); private set
    @Volatile var bold: Typeface = Typeface.create("google-sans", Typeface.BOLD); private set
    private val waiting = ArrayList<() -> Unit>()
    private var asked = false

    /** Avisa cuando la fuente está lista, para repintar los textos. */
    fun onReady(f: () -> Unit) { synchronized(waiting) { waiting.add(f) } }

    @Suppress("DEPRECATION")
    internal fun load() {
        if (asked) return
        asked = true
        Thread({
            // El constructor sin certificados solo acepta un proveedor preinstalado en el sistema (Google Play Services).
            fun get(weight: Int): Typeface? = runCatching {
                val q = FontRequest("com.google.android.gms.fonts", "com.google.android.gms", "name=Google Sans&weight=$weight&besteffort=true")
                val r = FontsContract.fetchFonts(MexaclicAds.app, null, q)
                if (r.statusCode == FontsContract.FontFamilyResult.STATUS_OK) FontsContract.buildTypeface(MexaclicAds.app, null, r.fonts) else null
            }.getOrNull()
            get(400)?.let { regular = it }
            get(700)?.let { bold = it }
            Handler(Looper.getMainLooper()).post { synchronized(waiting) { waiting.forEach { it() }; waiting.clear() } }
        }, "mexaclic-font").apply { isDaemon = true }.start()
    }
}
