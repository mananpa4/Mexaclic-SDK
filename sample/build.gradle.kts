plugins { id("com.android.application") }

android {
    namespace = "com.mexaclic.sample"
    compileSdk = 37
    buildToolsVersion = "37.0.0"
    defaultConfig { applicationId = "com.mexaclic.sample"; minSdk = 26; targetSdk = 37; versionCode = 1; versionName = "1.0.0" }
    buildTypes { release { isMinifyEnabled = true; proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt")) } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}

dependencies {
    // En tu app, con JitPack: implementation("com.github.mananpa4:Mexaclic-SDK:1.0.0")
    implementation(project(":mexaclic-ads"))
}
