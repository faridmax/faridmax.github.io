package com.coinche.referee.firebase

import com.coinche.domain.multiplayer.RoomCode
import com.coinche.referee.Referee
import com.google.auth.oauth2.GoogleCredentials
import com.google.cloud.functions.CloudEventsFunction
import com.google.cloud.functions.HttpFunction
import com.google.cloud.functions.HttpRequest
import com.google.cloud.functions.HttpResponse
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.database.FirebaseDatabase
import io.cloudevents.CloudEvent

/*
 * Points d'entrée Cloud Functions (2ᵉ génération, runtime Java 17). Voir docs/multijoueur/MISE_EN_SERVICE.md.
 * Variable d'environnement requise : DATABASE_URL (ex. https://<projet>-default-rtdb.europe-west1.firebasedatabase.app).
 */

/** Instance unique par conteneur (réutilisée entre invocations). */
internal object RefereeApp {
    val referee: Referee by lazy {
        val url = System.getenv("DATABASE_URL") ?: error("Variable d'environnement DATABASE_URL manquante")
        val app = FirebaseApp.getApps().firstOrNull() ?: FirebaseApp.initializeApp(
            FirebaseOptions.builder()
                .setCredentials(GoogleCredentials.getApplicationDefault())
                .setDatabaseUrl(url)
                .build(),
        )
        Referee(FirebaseRefereeStore(FirebaseDatabase.getInstance(app)))
    }

    /** Sujet d'un événement RTDB : « refs/rooms/COIN42/actions/v43_WEST » → segments après « refs ». */
    fun pathSegments(event: CloudEvent): List<String> =
        event.subject.orEmpty().removePrefix("refs/").split('/').filter { it.isNotEmpty() }
}

/** Déclencheur : création d'une intention `rooms/{code}/actions/{actionId}`. */
class ActionTriggerFunction : CloudEventsFunction {
    override fun accept(event: CloudEvent) {
        val segments = RefereeApp.pathSegments(event)
        val code = segments.getOrNull(1)?.let(RoomCode::parse) ?: return
        RefereeApp.referee.drain(code)
    }
}

/** Déclencheur : écriture de `presence/{code}/{uid}` (connexion / déconnexion d'un joueur). */
class PresenceTriggerFunction : CloudEventsFunction {
    override fun accept(event: CloudEvent) {
        val segments = RefereeApp.pathSegments(event)
        val code = segments.getOrNull(1)?.let(RoomCode::parse) ?: return
        val uid = segments.getOrNull(2) ?: return
        RefereeApp.referee.onPresenceChanged(code, uid)
    }
}

/** Appelée chaque minute par Cloud Scheduler : joueurs inactifs, salons bloqués. */
class SweepFunction : HttpFunction {
    override fun service(request: HttpRequest, response: HttpResponse) {
        RefereeApp.referee.sweep()
        response.writer.write("ok")
    }
}
