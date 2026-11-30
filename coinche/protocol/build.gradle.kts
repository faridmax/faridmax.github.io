// Protocole réseau du mode en ligne : DTO (forme exacte des nœuds Realtime Database), codecs et mappers
// vers le domaine. Kotlin/JVM pur, SANS dépendance Firebase : partagé par l'appli Android (:network)
// et par l'arbitre serveur (Cloud Function JVM), qui utilisent tous deux le même `GameStateMapper`.
plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    api(project(":domain"))

    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
}
