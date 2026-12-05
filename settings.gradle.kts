pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
    // Los dos plugins de Android salen del mismo artefacto: una sola versión de AGP para todo el proyecto.
    resolutionStrategy { eachPlugin { if (requested.id.namespace == "com.android") useModule("com.android.tools.build:gradle:9.3.2") } }
}
dependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { google(); mavenCentral() } }
rootProject.name = "Mexaclic-SDK"
include(":mexaclic-ads", ":sample")
