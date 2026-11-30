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
include(":protocol") // Kotlin pur : DTO réseau + mappers du mode en ligne (client et arbitre)
include(":network")  // Android library : FirebaseMultiplayerRepository (Auth anonyme + Realtime Database)
include(":referee")  // JVM : arbitre serveur (Cloud Functions), réutilise :domain
include(":data")   // Android library : DataStore (réglages, statistiques)
include(":app")    // Android : Compose, ViewModel, Koin
