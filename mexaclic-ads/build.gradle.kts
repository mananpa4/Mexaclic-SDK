plugins { id("com.android.library"); id("maven-publish") }

android {
    namespace = "com.mexaclic.ads.sdk"
    compileSdk = 37
    buildToolsVersion = "37.0.0"
    defaultConfig { minSdk = 26; consumerProguardFiles("consumer-rules.pro") }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    publishing { singleVariant("release") { withSourcesJar() } }
}

// Biblioteca sin dependencias: solo el framework de Android (sin AndroidX ni Play Services).
publishing {
    publications {
        register<MavenPublication>("release") {
            groupId = project.group.toString()
            artifactId = "Mexaclic-SDK"
            version = project.version.toString()
            afterEvaluate { from(components["release"]) }
            pom {
                name.set("MEXACLIC Ads SDK para Android")
                description.set("Banners, nativos, intersticiales, recompensados y app open de la red publicitaria MEXACLIC.")
                url.set("https://mexaclic.com")
            }
        }
    }
}
