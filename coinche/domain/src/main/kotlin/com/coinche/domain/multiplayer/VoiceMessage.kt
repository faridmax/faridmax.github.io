package com.coinche.domain.multiplayer

/**
 * Message vocal court (≤ [MAX_DURATION_MS]) envoyé à la table pendant une partie en ligne.
 * [audio] est le fichier compressé tel quel (AAC dans un conteneur MPEG-4 côté Android).
 */
class VoiceMessage(
    val from: PlayerId,
    val name: String,
    val audio: ByteArray,
    val sentAt: Long,
) {
    companion object {
        const val MAX_DURATION_MS = 3_000L

        /** Délai minimal entre deux messages d'un même joueur (aussi imposé par les règles de la base). */
        const val MIN_INTERVAL_MS = 3_000L

        /** Taille maximale du fichier audio (≈ 3 s à 24 kbit/s, avec marge). */
        const val MAX_AUDIO_BYTES = 16_000
    }
}
