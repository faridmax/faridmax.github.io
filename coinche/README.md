# 🂡 Coinche — Belote coinchée pour Android

Jeu de **Belote coinchée** (coinche) complet pour Android : vous jouez avec votre partenaire Nord contre deux adversaires (Est et Ouest), tous trois pilotés par une IA. Règles françaises complètes : enchères de 80 à Générale, Sans Atout / Tout Atout, coinche et surcoinche, annonces, Belote-Rebelote, capot.

## 📲 Télécharger

**➡️ [Télécharger l'APK (Coinche.apk)](https://faridmax.github.io/coinche/Coinche.apk)** — page de présentation : <https://faridmax.github.io/coinche/>

- Android 8.0 (API 26) ou plus récent, ~9,5 Mo.
- Installation : ouvrez le fichier téléchargé, puis autorisez « Installer des applications inconnues » pour votre navigateur ou gestionnaire de fichiers quand Android le demande.
- L'application est signée avec une clé de développement : Play Protect peut afficher un avertissement, choisissez « Installer quand même ».

## 📸 Captures

| Menu | Enchères |
|---|---|
| ![Menu](screenshots/menu.jpg) | ![Enchères](screenshots/encheres.jpg) |
| **Partie (atout qui brille)** | **Bilan de la donne** |
| ![Partie](screenshots/partie.jpg) | ![Bilan](screenshots/bilan.jpg) |

## ✨ Fonctionnalités

- **Table en paysage** : avatars, plaques de nom, mains adverses de dos, tapis central, main en éventail, panneau de score et dernier pli.
- **Animations** : distribution 3-2-3 depuis le donneur, cartes qui glissent sur le tapis, ramassage du pli vers le gagnant, brillance des atouts, confettis de fin de donne (animation dorée pour un capot ou une victoire, animation « dedans » pour une défaite).
- **Enchères** : paliers 80 → 180, Capot (250), Générale (500) ; ♥ ♦ ♠ ♣, Sans Atout, Tout Atout ; Passer, Coincher (×2), Surcoincher (×4).
- **Annonces au premier pli** avec bouton « Annoncer » : Tierce 20, Cinquante 50, Cent 100, Carrés (Valets 200, 9 : 150, As/Rois/Dames/10 : 100) ; comparaison automatique, seule la meilleure équipe marque. Belote-Rebelote 20 points imprenables.
- **IA** à 3 niveaux (Débutant, Confirmé, Expert) : évaluation des mains, soutien du partenaire, coinche, mémoire des cartes jouées et des coupes, défausses et prises économiques.
- **Jeu en ligne à 4** : salon avec un code à 6 caractères à partager, choix des places, bots sur les places libres ; un arbitre côté serveur (Firebase + Cloud Functions) distribue, valide chaque coup et remplace par un bot un joueur déconnecté. Messages vocaux de 3 secondes (bouton micro maintenu). Voir [`docs/multijoueur`](docs/multijoueur).
- **Accueil sur la table** : trois cadres d'entraînement contre l'IA (1000, 2000, 3000 points) et un cadre « En ligne entre amis ».
- **Bots** aux prénoms arabes ou français tirés au sort à chaque partie.
- **Profil** : 8 portraits originaux, une étoile au départ puis une toutes les 10 parties gagnées.
- **Amis** : ajout par code ami (avec acceptation), invitation dans un salon, reçue dans l'appli ouverte.
- **Jetons fictifs** : 1000 au départ, mise de 1 par partie en ligne ; les gagnants partagent le pot de 4, ou le prennent en entier avec un bot partenaire. Achat : en développement.
- **Sauvegarde automatique** de la partie en cours, reprise au lancement.
- **Nouvelle partie** : choix du score à atteindre (1000, 2000 ou 3000) ; les donnes s'enchaînent automatiquement.
- **Réglages** : nom, niveau, vitesse, mode de comptage, variantes de règles, musique, sons et vibrations (ces trois derniers aussi depuis la table, bouton en bas à droite).
- **Statistiques** : parties, contrats réussis, coinches, capots, meilleure donne.
- Musique d'ambiance en boucle (désactivable), effets sonores doux synthétisés, retours haptiques.

## 📏 Règles implémentées

| Hauteur | Atout | Hors atout | Tout Atout | Sans Atout |
|---|---|---|---|---|
| Valet | 20 | 2 | 14 | 2 |
| 9 | 14 | 0 | 9 | 0 |
| As | 11 | 11 | 6 | 19 |
| 10 | 10 | 10 | 5 | 10 |
| Roi | 4 | 4 | 3 | 4 |
| Dame | 3 | 3 | 1 | 3 |
| 8, 7 | 0 | 0 | 0 | 0 |

162 points par donne dans chaque mode (dix de der compris).

- **Sens du jeu** : Sud → Ouest → Nord → Est (distribution, enchères et cartes).
- **Pose** : fournir la couleur demandée ; sinon couper (sauf si le partenaire est maître, réglable) en surcoupant si possible, sinon sous-couper ; à l'atout, toujours monter si possible ; en Tout Atout, monter dans la couleur demandée.
- **Enchères** : trois « Passe » après une prise terminent les enchères ; quatre « Passe » d'emblée → redistribution ; la surcoinche clôt les enchères.
- **Marque** (« points faits + contrat », par défaut) : contrat réussi si l'équipe preneuse fait au moins 82 points de plis (hors annonces, dix de der compris) et cartes + annonces + Belote ≥ contrat. Réussi non coinché : chaque équipe marque ses points, le preneur ajoute le contrat. Coinché réussi ou chuté : l'équipe gagnante marque 160 + contrat × multiplicateur + annonces. Capot : 250 points de cartes. Variante « contrat seul » disponible.

## 🏗️ Architecture

Kotlin 100 %, **MVVM + Clean Architecture**, trois modules Gradle :

```
coinche/
├── domain/   Kotlin/JVM pur (aucune dépendance Android) — testable sur PC
│   ├── model/    Card, Suit, Rank, TrumpMode, Bid, Contract, Player/Seat/Team, Trick, Announcement, GameState
│   ├── rules/    CardValues (points & force), PlayRules (cartes jouables), BiddingRules,
│   │             AnnouncementDetector, ScoreCalculator, GameRules (variantes)
│   ├── engine/   GameReducer (machine à états pure), GameEngine (coroutines + StateFlow), Dealer, PlayerView
│   ├── ai/       HandEvaluator, BiddingBot, PlayingBot, CardMemory, CoincheBot (niveaux)
│   ├── settings/ stats/ repository/   réglages, statistiques, interfaces de persistance
├── data/     Android library — DataStore (réglages, stats) + sauvegarde JSON de la partie
└── app/      Jetpack Compose (Material 3), ViewModels, Koin, sons synthétisés, haptique
```

- **Machine à états** (`GameReducer`) : fonction pure `(état, action) → nouvel état + événements`, sans hasard ni horloge.
  `NotStarted → Bidding → (Redeal | Playing ⇄ TrickCompleted) → RoundOver | GameOver`
- **`GameEngine`** expose un `StateFlow<GameState>` et un `SharedFlow<GameEvent>` ; une coroutine fait jouer les bots et les temporisations (`collectLatest`), en pause quand l'écran n'est pas visible.
- **Les bots ne voient que leur `PlayerView`** (leur main + les informations publiques) : aucune triche possible.
- **Injection** : Koin. **Persistance** : DataStore Preferences + kotlinx.serialization.

## 🛠️ Compiler depuis les sources

Prérequis : JDK 17, Android SDK (plateforme 35, build-tools 35).

```bash
./gradlew :domain:test          # 76 tests du moteur, des règles et de l'IA (JVM, sans Android)
./gradlew :app:assembleDebug    # APK de debug : app/build/outputs/apk/debug/
./gradlew :app:assembleRelease  # APK optimisé (R8) : app/build/outputs/apk/release/
```

Sous Windows, `installer-sur-telephone.ps1` compile et installe l'application sur un téléphone branché en USB (débogage USB activé).

> Si Gradle échoue avec « Unable to establish loopback connection » sous Windows, définissez
> `JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=C:\gtmp` (dossier court existant).

**Signature** : la version release est signée avec la clé de debug (voir `app/build.gradle.kts`). Pour une publication sur le Play Store, créez votre propre keystore et une `signingConfig` dédiée (hors du dépôt).

## 🧪 Tests

76 tests JVM dans `domain/src/test` (plus 16 dans `protocol` et 8 dans `referee`) : barème des cartes (162 points dans chaque mode), cartes jouables (fournir, couper, surcouper, sous-couper, partenaire maître, Tout Atout), enchères et coinche, détection et comparaison des annonces, calcul des scores, machine à états, sauvegarde JSON, IA (enchères, jeu, mémoire) et tournois de 300 donnes (l'IA bat nettement le hasard, aucun coup illégal).

## 🎴 Crédits

- Code, moteur de jeu, IA et interface : Farid ([faridmax](https://github.com/faridmax)).
- Images des faces de cartes : découpées dans une planche de cartes fournie par l'auteur (`design/cartes/`). Avant toute diffusion commerciale, vérifiez les droits d'utilisation de cette image.
- Les dos de cartes, avatars, tapis, sons et l'icône sont générés par le code de l'application.
