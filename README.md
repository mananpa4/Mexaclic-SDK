# MEXACLIC Ads SDK para Android

[![JitPack](https://jitpack.io/v/mananpa4/Mexaclic-SDK.svg)](https://jitpack.io/#mananpa4/Mexaclic-SDK)

Muestra anuncios de la red [MEXACLIC](https://mexaclic.com) en tu app: banners, nativos, intersticiales, recompensados y App open.

- Sin dependencias: solo usa el framework de Android. No necesita AndroidX ni Google Play Services.
- Requisitos: Android 8.0 o superior (minSdk 26), Java 17 y que tu app compile con `compileSdk = 37` o superior.

## Instalación con JitPack

**1. Agrega el repositorio** en `settings.gradle.kts`:

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
    }
}
```

**2. Agrega la dependencia** en el `build.gradle.kts` de tu app:

```kotlin
dependencies {
    implementation("com.github.mananpa4:Mexaclic-SDK:1.0.0")
}
```

<details><summary>Con Groovy (<code>settings.gradle</code> y <code>build.gradle</code>)</summary>

```groovy
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven { url 'https://jitpack.io' }
    }
}

dependencies {
    implementation 'com.github.mananpa4:Mexaclic-SDK:1.0.0'
}
```
</details>

No hace falta configurar nada más:

- El SDK declara el permiso `INTERNET` y su actividad de pantalla completa.
- Trae sus propias reglas de R8/ProGuard.

## Uso

### 1. Inicializa una vez

Llama a `initialize` en tu `Application`:

```kotlin
class MiApp : Application() {
    override fun onCreate() {
        super.onCreate()
        MexaclicAds.initialize(this)
    }
}
```

### 2. Usa los IDs de TEST mientras desarrollas

Los IDs de `MexaclicAds.TestIds` funcionan en cualquier app y nunca generan ingresos ni cargos. Al publicar, cámbialos por los IDs de tus unidades. Los encuentras en el panel, en **Unidades**, con el formato `App-Ads-{PROPIEDAD}/{UNIDAD}`.

| Formato | ID de TEST |
|---|---|
| Banner 300×250 | `TestIds.BANNER` |
| Banner adaptable | `TestIds.ADAPTIVE_BANNER` |
| Nativo | `TestIds.NATIVE` |
| In-feed / In-article | `TestIds.IN_FEED` / `TestIds.IN_ARTICLE` |
| Anclado | `TestIds.ANCHOR` |
| Intersticial | `TestIds.INTERSTITIAL` |
| Recompensado | `TestIds.REWARDED` |
| Video | `TestIds.VIDEO` |
| App open | `TestIds.APP_OPEN` |
| Carrusel / Catálogo | `TestIds.CAROUSEL` / `TestIds.CATALOG` |

### Banner

```kotlin
val banner = MexaclicBannerView(this).apply {
    adUnitId = MexaclicAds.TestIds.BANNER
    listener = object : AdListener {
        override fun onAdLoaded() { /* listo */ }
        override fun onAdFailed(message: String) { /* sin anuncio: oculta el espacio */ }
    }
}
contenedor.addView(banner)
banner.loadAd()

// Al salir de la pantalla
override fun onDestroy() { banner.destroy(); super.onDestroy() }
```

El banner hace lo siguiente por su cuenta:

- Mide la visibilidad real: la mitad de los píxeles durante un segundo.
- Se refresca solo si la unidad tiene refresco y solo mientras se ve.
- Abre el destino del clic en el navegador.

### Intersticial

Carga con antelación y muestra el anuncio en una pausa natural, por ejemplo al terminar un nivel. `show()` devuelve `false` si aún no hay anuncio; en ese caso tu app sigue su flujo normal.

```kotlin
val intersticial = MexaclicFullscreenAd(MexaclicAds.TestIds.INTERSTITIAL)
intersticial.listener = object : AdListener {
    override fun onAdClosed() { intersticial.load() } // deja el siguiente listo
}
intersticial.load()

// Más tarde
if (!intersticial.show(this)) continuar()
```

### Recompensado

```kotlin
val recompensado = MexaclicFullscreenAd(MexaclicAds.TestIds.REWARDED)
recompensado.listener = object : AdListener {
    override fun onReward(amount: Int, name: String) { darMonedas(amount) }
    override fun onAdClosed() { recompensado.load() }
}
recompensado.load()

boton.setOnClickListener { recompensado.show(this) }
```

`onReward` llega una sola vez por anuncio, cuando el video termina o pasan 15 segundos. Si la persona cierra antes, no hay recompensa. Si la recompensa tiene valor en tu economía, confírmala en tu servidor antes de entregarla.

### App open

Se muestra cuando la persona vuelve a tu app. Sigue estas reglas:

- No lo muestres en el primer arranque.
- No lo muestres justo después de que alguien tocó un anuncio.

En [`SampleApp.kt`](sample/src/main/kotlin/com/mexaclic/sample/SampleApp.kt) hay un ejemplo completo con `ActivityLifecycleCallbacks`.

```kotlin
val appOpen = MexaclicFullscreenAd(MexaclicAds.TestIds.APP_OPEN).apply { load() }
// al volver a primer plano:
appOpen.show(activity)
```

### Nativo

Tú dibujas el anuncio con tus propias vistas. La vista debe mostrar el texto `MexaclicNativeAd.LABEL` («Anuncio») y el nombre del anunciante.

```kotlin
MexaclicNativeAd.load(MexaclicAds.TestIds.NATIVE) { ad, error ->
    if (ad == null) return@load
    titulo.text = ad.headline
    texto.text = ad.body
    marca.text = ad.advertiser
    boton.text = ad.callToAction
    // La impresión cuenta cuando se ve al menos la mitad; el clic abre el destino.
    ad.register(tarjeta, boton)
}
```

### Consentimiento

Sin consentimiento, el SDK no envía ningún identificador del dispositivo. Muestra tu propio aviso de privacidad y guarda la respuesta:

```kotlin
MexaclicAds.personalizedAds = true   // o false; al retirarlo se borra el identificador
```

### Vista de prueba sin red

`MexaclicTestAdView` dibuja un anuncio de muestra sin conexión. Sirve para maquetar el espacio del anuncio.

```kotlin
contenedor.addView(MexaclicTestAdView(this, MexaclicTestAdView.Variant.BANNER))
```

### Desde Java

```java
MexaclicFullscreenAd ad = new MexaclicFullscreenAd(MexaclicAds.TestIds.REWARDED);
ad.setListener(new AdListener() {
    @Override public void onReward(int amount, String name) { darMonedas(amount); }
});
ad.load();
```

El ejemplo completo está en [`JavaExampleActivity.java`](sample/src/main/java/com/mexaclic/sample/JavaExampleActivity.java).

### Probar contra tu servidor local

Desde el emulador, `10.0.2.2` es tu computadora:

```kotlin
MexaclicAds.initialize(this, "http://10.0.2.2/mexaclic")
```

Para usar HTTP sin cifrar en desarrollo, habilítalo solo para ese dominio con un `network_security_config`, como en [la app de ejemplo](sample/src/main/res/xml/net.xml).

## App de ejemplo

El módulo [`sample`](sample) reúne todos los formatos, el consentimiento, App open y el ejemplo en Java. Ábrelo en Android Studio y ejecuta la configuración **sample**.

Para compilar la APK sin Gradle (con el Android SDK, JDK 17+ y Kotlin en la caché de Gradle):

```bash
python tools/build_offline.py
```

## Seguridad y privacidad

- Las creatividades corren en un WebView aislado con estas restricciones:
  - sin acceso a archivos ni almacenamiento;
  - sin cookies de terceros;
  - sin ventanas emergentes.
- Un clic solo cuenta si viene de un toque real.
- Los enlaces solo se abren con `http`, `https` o `market`.
- El destino de cada clic lo decide el servidor a partir de la campaña aprobada.
- Cada anuncio muestra el icono de información y la X para cerrarlo.

## Publicar una versión nueva (mantenedores)

1. Sube `MexaclicAds.VERSION` y la versión del README.
2. Haz commit y crea una etiqueta con la versión, por ejemplo `git tag 1.0.1 && git push --tags`.
3. JitPack compila la etiqueta la primera vez que alguien la pide. También puedes forzarlo en [jitpack.io](https://jitpack.io/#mananpa4/Mexaclic-SDK) con **Get it**.

JitPack usa [`jitpack.yml`](jitpack.yml): JDK 21 y solo el módulo `mexaclic-ads`.

El código de la biblioteca es el mismo que `android/sdk` del repositorio de la plataforma MEXACLIC. Si cambias uno, copia el cambio al otro.
