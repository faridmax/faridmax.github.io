// Module domaine : Kotlin/JVM pur, AUCUNE dépendance Android.
// Il contient les règles de la Coinche, le moteur de jeu et l'IA, testables sur JVM.
// kotlinx-serialization-core (annotations, multiplateforme) permet de sauvegarder une partie en cours.
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(libs.kotlinx.coroutines.core)
    api(libs.kotlinx.serialization.core)

    testImplementation(kotlin("test"))
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.kotlinx.serialization.json)
}

tasks.test {
    useJUnitPlatform()
}
