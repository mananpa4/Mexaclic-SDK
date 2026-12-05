package com.mexaclic.sample

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.WindowInsets
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.mexaclic.ads.AdListener
import com.mexaclic.ads.Brand
import com.mexaclic.ads.MexaclicAds
import com.mexaclic.ads.MexaclicAds.TestIds
import com.mexaclic.ads.MexaclicBannerView
import com.mexaclic.ads.MexaclicFullscreenAd
import com.mexaclic.ads.MexaclicNativeAd
import com.mexaclic.ads.MexaclicTestAdView

/**
 * Catálogo de ejemplos. Cada sección es independiente y se puede copiar tal cual:
 *  - Banner fijo, adaptable y anclado (MexaclicBannerView)
 *  - Intersticial y recompensado (MexaclicFullscreenAd)
 *  - Nativo con tu propio diseño (MexaclicNativeAd)
 *  - Vista de prueba sin red (MexaclicTestAdView)
 *  - Consentimiento
 * Todo usa IDs de TEST: no cobra ni paga.
 */
class MainActivity : Activity() {
    private lateinit var col: LinearLayout
    private lateinit var log: TextView
    private val banners = ArrayList<MexaclicBannerView>()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(12), dp(16), dp(32)) }
        val scroll = ScrollView(this).apply { addView(col); setBackgroundColor(0xFFF4F7FC.toInt()) }
        scroll.setOnApplyWindowInsetsListener { v, i ->
            @Suppress("DEPRECATION")
            if (Build.VERSION.SDK_INT >= 30) i.getInsets(WindowInsets.Type.systemBars()).let { v.setPadding(it.left, it.top, it.right, it.bottom) } else v.setPadding(0, i.systemWindowInsetTop, 0, i.systemWindowInsetBottom)
            i
        }
        setContentView(scroll)

        col.addView(text("Ejemplos del SDK MEXACLIC ${MexaclicAds.VERSION}", 22f, true))
        col.addView(text("Todos los IDs son de TEST: los anuncios no generan ingresos ni cargos.", 14f))
        log = text("Eventos", 13f).apply { background = round(Color.WHITE); setPadding(dp(12), dp(10), dp(12), dp(10)); minLines = 4; maxLines = 8 }
        col.addView(log, lp(10))

        consentExample()
        bannerExamples()
        fullscreenExamples()
        nativeExample()
        offlineExample()
        col.addView(button("Ver el ejemplo en Java") { startActivity(Intent(this, JavaExampleActivity::class.java)) }, lp(24))
    }

    // ---------- Consentimiento ----------
    private fun consentExample() {
        section("Consentimiento", "Sin consentimiento no se envía ningún identificador. Guarda la respuesta de tu propio aviso de privacidad.")
        col.addView(CheckBox(this).apply {
            text = "Acepto anuncios personalizados"; isChecked = MexaclicAds.personalizedAds
            setOnCheckedChangeListener { _, on -> MexaclicAds.personalizedAds = on; say("Consentimiento: $on") }
        }, lp(4))
    }

    // ---------- Banners ----------
    private fun bannerExamples() {
        section("Banners", "MexaclicBannerView pide el anuncio, lo mide y lo refresca solo mientras se ve.")
        for ((name, id) in listOf("Banner 300×250" to TestIds.BANNER, "Banner adaptable" to TestIds.ADAPTIVE_BANNER, "In-feed" to TestIds.IN_FEED)) {
            val banner = MexaclicBannerView(this).apply {
                adUnitId = id
                listener = events(name)
            }
            col.addView(text(name, 13f, true), lp(12))
            col.addView(banner, lp(4))
            banner.loadAd()
            banners += banner
        }
    }

    // ---------- Pantalla completa ----------
    private fun fullscreenExamples() {
        section("Pantalla completa", "Carga con antelación y muestra en una pausa natural. show() devuelve false si aún no está listo: tu app sigue su flujo.")

        val interstitial = MexaclicFullscreenAd(TestIds.INTERSTITIAL)
        interstitial.listener = events("Intersticial") { interstitial.load() } // al cerrar, carga el siguiente
        interstitial.load()
        col.addView(button("Mostrar intersticial") { if (!interstitial.show(this)) say("Intersticial: todavía no está listo") }, lp(8))

        val rewarded = MexaclicFullscreenAd(TestIds.REWARDED)
        rewarded.listener = object : AdListener by events("Recompensado") {
            // Entrega algo de valor solo después de confirmarlo en tu servidor.
            override fun onReward(amount: Int, name: String) { say("Recompensa: $amount $name"); grant(amount) }
            override fun onAdClosed() { say("Recompensado: cerrado"); rewarded.load() }
        }
        rewarded.load()
        col.addView(button("Ver anuncio y ganar monedas") { if (!rewarded.show(this)) say("Recompensado: todavía no está listo") }, lp(8))

        col.addView(button("Mostrar App open ahora") { if (!(application as SampleApp).appOpen.show(this)) say("App open: todavía no está listo") }, lp(8))
    }

    private var coins = 0
    private fun grant(n: Int) { coins += n; say("Monedas: $coins") }

    // ---------- Nativo ----------
    private fun nativeExample() {
        section("Nativo", "Tú dibujas el anuncio con tus vistas. Debe decir «Anuncio» y el nombre del anunciante.")
        val card = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = round(Color.WHITE); setPadding(dp(14), dp(12), dp(14), dp(14)) }
        val label = text(MexaclicNativeAd.LABEL, 11f, true, Brand.BLUE)
        val headline = text("Cargando…", 17f, true)
        val body = text("", 14f)
        val brand = text("", 12f)
        val cta = button("…") {}
        listOf(label, headline, body, brand).forEach { card.addView(it) }
        card.addView(cta, lp(10))
        col.addView(card, lp(8))
        MexaclicNativeAd.load(TestIds.NATIVE) { ad, error ->
            if (ad == null) { headline.text = "Sin anuncio"; body.text = error; return@load }
            headline.text = ad.headline; body.text = ad.body; brand.text = ad.advertiser; cta.text = ad.callToAction
            // La impresión se cuenta cuando al menos la mitad de la tarjeta se ve; el clic abre el destino.
            ad.register(card, cta, events("Nativo"))
        }
    }

    // ---------- Sin red ----------
    private fun offlineExample() {
        section("Vista de prueba", "MexaclicTestAdView no usa la red: sirve para maquetar el espacio del anuncio.")
        col.addView(MexaclicTestAdView(this, MexaclicTestAdView.Variant.BANNER).apply { onClose = { say("Vista de prueba: cerrada") } }, lp(8, -2))
    }

    override fun onDestroy() { banners.forEach { it.destroy() }; super.onDestroy() }

    // ---------- Utilidades de la pantalla de ejemplos ----------
    private fun events(name: String, onClosed: () -> Unit = {}) = object : AdListener {
        override fun onAdLoaded() = say("$name: cargado")
        override fun onAdFailed(message: String) = say("$name: error, $message")
        override fun onAdImpression() = say("$name: impresión")
        override fun onAdClicked() = say("$name: clic")
        override fun onAdClosed() { say("$name: cerrado"); onClosed() }
        override fun onReward(amount: Int, name: String) = say("Recompensa: $amount $name")
    }
    private fun say(s: String) { log.text = (s + "\n" + log.text).take(1200) }
    private fun dp(v: Int) = (v * resources.displayMetrics.density + .5f).toInt()
    private fun lp(top: Int = 8, w: Int = -1) = LinearLayout.LayoutParams(w, -2).apply { topMargin = dp(top) }
    private fun round(c: Int) = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(c) }
    private fun text(s: String, size: Float = 15f, bold: Boolean = false, color: Int = 0xFF0B1F3A.toInt()) = TextView(this).apply { text = s; textSize = size; setTextColor(color); typeface = if (bold) Brand.bold else Brand.regular }
    private fun button(s: String, f: () -> Unit) = text(s, 15f, true, Color.WHITE).apply { gravity = Gravity.CENTER; minHeight = dp(48); setPadding(dp(18), 0, dp(18), 0); background = GradientDrawable().apply { cornerRadius = dp(24).toFloat(); setColor(Brand.BLUE) }; setOnClickListener { f() } }
    private fun section(title: String, hint: String) { col.addView(text(title, 18f, true), lp(24)); col.addView(text(hint, 13f, false, 0xFF40506B.toInt())) }
}
