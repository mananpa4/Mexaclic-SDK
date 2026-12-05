// AGP 9 trae Kotlin integrado; aquí solo se fija su versión.
buildscript {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
    dependencies { classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.10") }
}
plugins { id("com.android.application") apply false; id("com.android.library") apply false }

// JitPack pasa -Pgroup y -Pversion; en local se usan estos valores.
allprojects {
    group = findProperty("group")?.toString()?.takeIf { it.isNotBlank() && it != "unspecified" } ?: "com.github.mananpa4"
    version = findProperty("version")?.toString()?.takeIf { it.isNotBlank() && it != "unspecified" } ?: "1.0.0"
}
