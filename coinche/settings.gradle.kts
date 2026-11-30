pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Coinche"

include(":domain") // Kotlin pur : règles, moteur, IA
include(":data")   // Android library : DataStore (réglages, statistiques)
include(":app")    // Android : Compose, ViewModel, Koin
