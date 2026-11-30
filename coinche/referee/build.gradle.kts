// Arbitre du mode en ligne : Cloud Functions 2ᵉ génération (runtime Java 17) déclenchées par la Realtime Database.
// Réutilise le moteur du jeu (:domain) et le protocole (:protocol) : les règles sont les mêmes que hors ligne.
plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":protocol"))
    implementation(libs.firebase.admin)
    implementation(libs.cloudevents.api)
    compileOnly(libs.functions.framework.api)

    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
}

// JAR autonome (code + dépendances) à déployer : ./gradlew :referee:deployJar → build/deploy/referee.jar
tasks.register<Jar>("deployJar") {
    group = "build"
    description = "Construit le JAR autonome de l'arbitre pour Cloud Functions"
    archiveFileName.set("referee.jar")
    destinationDirectory.set(layout.buildDirectory.dir("deploy"))
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    from(sourceSets.main.get().output)
    dependsOn(configurations.runtimeClasspath)
    from({ configurations.runtimeClasspath.get().filter { it.name.endsWith(".jar") }.map { zipTree(it) } }) {
        exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA", "META-INF/versions/**/module-info.class", "module-info.class")
    }
}
