package com.mexaclic.sample

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.mexaclic.ads.AdListener
import com.mexaclic.ads.MexaclicAds
import com.mexaclic.ads.MexaclicFullscreenAd

/**
 * Ejemplo 1: inicializar el SDK una sola vez, al arrancar la app.
 * Ejemplo 2: anuncio App open al volver a la app (nunca en el primer arranque ni justo después de un clic en un anuncio).
 */
class SampleApp : Application() {
    /** Usa los IDs de TEST mientras desarrollas. Cámbialos por los tuyos (App-Ads-…) al publicar. */
    val appOpen by lazy { MexaclicFullscreenAd(MexaclicAds.TestIds.APP_OPEN) }

    private var started = 0
    private var firstStart = true
    private var showingAd = false

    override fun onCreate() {
        super.onCreate()
        // Por omisión usa https://ads.mexaclic.com. Para tu servidor local desde el emulador:
        // MexaclicAds.initialize(this, "http://10.0.2.2/mexaclic")
        MexaclicAds.initialize(this)

        // Sin consentimiento no se envía ningún identificador del dispositivo. Pide el consentimiento con tu propio aviso
        // y guarda la respuesta: MexaclicAds.personalizedAds = true
        appOpen.listener = object : AdListener {
            override fun onAdClosed() { showingAd = false; appOpen.load() } // deja el siguiente listo
            override fun onAdFailed(message: String) { showingAd = false }
        }
        appOpen.load()

        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityStarted(a: Activity) {
                // Al pasar de 0 a 1 actividades visibles la app volvió al frente.
                if (started++ == 0 && !firstStart && !showingAd && a !is com.mexaclic.ads.MexaclicAdActivity) showingAd = appOpen.show(a)
                firstStart = false
            }
            override fun onActivityStopped(a: Activity) { started-- }
            override fun onActivityCreated(a: Activity, b: Bundle?) {}
            override fun onActivityResumed(a: Activity) {}
            override fun onActivityPaused(a: Activity) {}
            override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
            override fun onActivityDestroyed(a: Activity) {}
        })
    }
}
