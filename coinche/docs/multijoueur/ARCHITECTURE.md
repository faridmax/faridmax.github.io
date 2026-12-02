# Multijoueur en ligne — architecture (étape 1)

Mode 4 joueurs humains (Nord-Sud contre Est-Ouest), salons privés à code, remplacement par un bot en cas de
déconnexion. Cette étape définit **le schéma de base**, **les règles de sécurité**, **les DTO réseau + mappers**
et **l'interface `MultiplayerRepository`**. L'implémentation Firebase (client) et l'arbitre (serveur) suivront.

---

## 1. Realtime Database plutôt que Firestore

| Critère | Realtime Database | Firestore |
|---|---|---|
| Latence d'une écriture vue par les 3 autres | ~50-150 ms (WebSocket persistant, synchronisation d'arbre) | ~150-500 ms (écouteurs de documents) |
| Présence / déconnexion | **`onDisconnect()` natif** + `.info/connected` | Inexistant (il faut RTDB ou un heartbeat) |
| Coût d'une partie (≈ 300 petites écritures, 4 écouteurs) | Facturé au volume (Ko) : quasi nul | Facturé **par lecture** : 4 lecteurs × chaque mise à jour |
| Règles de sécurité croisées (« est-ce son tour ? ») | `root.child(...)` gratuit et instantané | `get()` = lecture facturée, limitée à 10 par requête |
| Requêtes complexes, gros volumes | Faible | Fort — **inutile ici** (on lit toujours un salon par son code) |

**Choix : Firebase Realtime Database** + **Firebase Anonymous Auth** (un `uid` stable par installation,
sans inscription). La présence native suffit à elle seule à trancher.

---

## 2. Principe anti-triche : un arbitre serveur, les clients n'envoient que des intentions

```
  Téléphone (Sud)                     Realtime Database                         Arbitre (Cloud Function)
  ───────────────                     ─────────────────                         ────────────────────────
  joue V♥ ──── écrit ────▶  rooms/{code}/actions/v42_SOUTH  ──── déclencheur ────▶  charge public + mains
                           (règles : c'est bien son siège,                          GameReducer (module :domain)
                            son tour, stateVersion = 42)                            ├─ coup illégal → rejet
                                                                                    └─ OK : bots éventuels, puis
  écouteurs ◀──────────────  rooms/{code}/public (v43)  ◀──── écriture atomique ────┤  public v43
  ma main   ◀──────────────  hands/{code}/SOUTH         ◀───────────────────────────┘  + hands/{code}/*
```

- **Personne ne distribue côté client** : la donne est mélangée par l'arbitre, qui écrit chaque main dans
  `hands/{code}/{siège}`, nœud lisible **uniquement** par l'`uid` propriétaire du siège.
- L'arbitre réutilise **tel quel** le module `:domain` (Kotlin/JVM) : `GameReducer`, `PlayRules`, `CoincheBot`.
  Il tourne en **Cloud Functions 2ᵉ génération, runtime Java 17** (déclencheur RTDB via Eventarc) avec
  l'Admin SDK, qui contourne les règles. Le moteur reste donc l'unique source de vérité, côté client comme serveur.
- Les clients n'ont **aucun droit d'écriture** sur `public`, `hands` et `meta.status`.
- Le client garde une vue « masquée » : sa main réelle + des dos de cartes pour les autres (voir §5).

> ⚠️ Les Cloud Functions exigent le forfait Blaze (paiement à l'usage, quota gratuit large pour un jeu entre amis).
> Sans arbitre serveur, un appareil « hôte » devrait distribuer et verrait toutes les mains : c'est incompatible
> avec l'exigence « jamais lire les cartes des autres ».

---

## 3. Schéma de la base

Les **mains sont hors de `rooms/`** : en RTDB, un droit de lecture accordé sur un nœud vaut pour tous ses
descendants et ne peut pas être retiré plus bas. Placer `hands` sous `rooms/{code}` les rendrait lisibles
par tous les membres.

```jsonc
{
  "rooms": {
    "COIN42": {                                   // code à 6 caractères [A-Z0-9]
      "meta": {
        "code": "COIN42",
        "hostUid": "uidA",
        "status": "LOBBY",                        // LOBBY → PLAYING → FINISHED | ABANDONED (arbitre)
        "createdAt": 1764500000000,               // ServerValue.TIMESTAMP
        "rules": { "targetScore": 2000, "scoringMode": "POINTS_PLUS_CONTRACT", "...": "..." }
      },
      "members": {                                // qui est dans le salon (lobby, spectateurs)
        "uidA": { "name": "Farid", "joinedAt": 1764500000000 },
        "uidB": { "name": "Julie", "joinedAt": 1764500004000 }
      },
      "seats": {                                  // choix des places = composition des équipes
        "SOUTH": { "uid": "uidA", "name": "Farid", "botControlled": false, "connected": true,  "claimedAt": 1764500000100 },
        "NORTH": { "uid": "uidB", "name": "Julie", "botControlled": false, "connected": true,  "claimedAt": 1764500004100 },
        "EAST":  { "uid": "uidC", "name": "Ber",   "botControlled": true,  "connected": false, "claimedAt": 1764500009000 },
        "WEST":  { "uid": null,   "name": "Bot Ouest", "botControlled": true, "connected": true, "claimedAt": 0 }
      },
      "public": {                                 // écrit UNIQUEMENT par l'arbitre
        "stateVersion": 43,                       // +1 à chaque coup : anti-rejeu, anti-double-clic
        "updatedAt": 1764500123456,
        "turnStartedAt": 1764500123456,           // pour le délai de jeu (bot si dépassé)
        "phase": "PLAYING",                       // NOT_STARTED | BIDDING | REDEAL | PLAYING | TRICK_COMPLETED | ROUND_OVER | GAME_OVER
        "trickWinner": null, "gameWinner": null,
        "dealer": "EAST", "currentSeat": "WEST", "roundNumber": 3,
        "handCounts": { "SOUTH": 6, "WEST": 7, "NORTH": 7, "EAST": 7 },
        "bidding": { "opener": "SOUTH", "bids": [ { "seat": "SOUTH", "type": "TAKE", "level": "L80", "mode": "H" } ] },
        "contract": { "taker": "SOUTH", "level": "L100", "mode": "H", "coinche": "NONE" },
        "currentTrick": { "leader": "SOUTH", "plays": [ { "seat": "SOUTH", "card": "JH" } ] },
        "completedTricks": [ { "leader": "EAST", "plays": [ "..." ], "winner": "SOUTH", "points": 31, "lastTrick": false } ],
        "announcements": [ { "seat": "NORTH", "type": "TIERCE", "cards": ["QS","KS","AS"], "declared": true, "order": 4 } ],
        "scores": { "ns": 820, "ew": 610 },
        "lastResult": null, "history": [ "..." ],
        "rules": { "...": "..." },
        "lastEvents": [ { "type": "CARD_PLAYED", "seat": "SOUTH", "card": "JH" } ]   // pour les animations
      },
      "actions": {                                // file d'intentions des clients, consommée par l'arbitre
        "v43_WEST": { "uid": "uidD", "seat": "WEST", "type": "PLAY", "card": "9H", "stateVersion": 43, "createdAt": 1764500124000 },
        "start":    { "uid": "uidA", "type": "START", "fillWithBots": true, "createdAt": 1764500100000 }
      }
    }
  },

  "hands": {                                      // NŒUD PRIVÉ : un siège = un lecteur
    "COIN42": {
      "SOUTH": {
        "cards": ["JH", "9H", "AS", "7C", "TD", "8D"],
        "announcements": [ { "seat": "SOUTH", "type": "BELOTE", "cards": ["KH","QH"], "declared": false, "order": 0 } ]
      },
      "NORTH": { "cards": ["..."], "announcements": [] }
    }
  },

  "presence": {                                   // écrit par chaque client + onDisconnect()
    "COIN42": { "uidA": { "online": true, "lastChanged": 1764500123000 } }
  },

  "userRooms": { "uidA": { "code": "COIN42", "joinedAt": 1764500000000 } }   // pour « Reprendre la partie »
}
```

**Codes des cartes** : hauteur `7 8 9 T J Q K A` + couleur `H D S C` (`TH` = 10♥, `JS` = Valet ♠).
**Modes** : `H D S C` (atout), `SA` (Sans Atout), `TA` (Tout Atout).

**Clés d'action** `v{stateVersion}_{siège}` : une seule intention possible par siège et par état. Un double-clic
ou un rejeu réseau tombe sur une clé existante et est refusé par les règles.

---

## 4. Règles de sécurité (`firebase/database.rules.json`)

| Nœud | Lecture | Écriture client |
|---|---|---|
| `rooms/{code}` (tout) | membres du salon | — |
| `meta` | (membres) | création seulement, par l'hôte, `status = LOBBY` |
| `members/{uid}` | (membres) | soi-même, si salon en `LOBBY` ou déjà membre (reconnexion) |
| `seats/{siège}` | (membres) | prendre un siège **libre** ou libérer **le sien**, en `LOBBY` uniquement |
| `public` | (membres) | **jamais** (arbitre) |
| `actions/{id}` | (membres) | création unique ; `START` par l'hôte en lobby ; `BID`/`PLAY` seulement **si `public.currentSeat` = son siège** et `stateVersion` à jour ; `DECLARE` sur son siège |
| `hands/{code}/{siège}` | **seul l'`uid` propriétaire du siège** | **jamais** (arbitre) |
| `presence/{code}/{uid}` | membres | soi-même |
| `userRooms/{uid}` | soi-même | soi-même |

Le tour par tour est donc verrouillé **deux fois** : par les règles (on ne peut même pas écrire hors de son
tour) puis par l'arbitre, qui rejoue le coup dans `GameReducer` (cartes légales, enchères légales).

---

## 5. Vue client : un `GameState` masqué

Le client reconstruit un `GameState` à partir de `public` + **sa** main (`GameStateMapper.fromClient`) :

- sa main réelle et ses annonces encore non déclarées (lues dans `hands/{code}/{sonSiège}`) ;
- pour les 3 autres : `handCounts` cartes **masquées** (`GameStateMapper.MASKED_CARD`, l'interface n'affiche
  que des dos) et le type `PlayerType.REMOTE` (humain distant) ou `BOT` ;
- les annonces des autres seulement une fois déclarées.

Ce `GameState` alimente l'interface existante (`toUiState`, `viewFor(monSiège)` pour les cartes jouables).
**Il ne doit jamais passer dans `GameReducer`** : seul l'arbitre fait avancer la partie.
(L'interface devra faire pivoter la table pour que le joueur local soit toujours en bas : étape UI.)

---

## 6. Déconnexions et bots

1. Chaque client écrit `presence/{code}/{uid} = { online: true }` et programme
   `onDisconnect().setValue({ online: false, lastChanged: TIMESTAMP })`.
2. L'arbitre écoute `presence/*` : passage hors ligne pendant une partie → délai de grâce de **15 s**
   (Cloud Tasks), puis `seats/{siège}.botControlled = true` (**l'`uid` reste réservé** : le joueur pourra relire sa main).
3. À chaque fois que `currentSeat` désigne un siège `botControlled`, l'arbitre joue lui-même avec `CoincheBot`
   (même IA que hors ligne, sur `viewFor(siège)` : le bot ne triche pas non plus).
4. Retour en ligne : l'arbitre remet `botControlled = false` ; le joueur reprend la main au prochain tour.
5. Joueur inactif (en ligne mais ne joue pas) : `turnStartedAt` + 45 s dépassé → l'arbitre joue pour lui.

---

## 6 bis. Messages vocaux

Bouton micro « appuyer pour parler » en partie : 3 secondes maximum, AAC mono 16 kHz à 24 kbit/s (≈ 9 Ko).
Le fichier est stocké en Base64 dans `voice/{code}/{uid}` : **un seul emplacement par joueur**, écrasé à chaque
envoi, donc rien ne s'accumule et Firebase Storage n'est pas nécessaire. Les règles imposent : membre du salon,
écriture sur son propre `uid`, `sentAt === now`, audio ≤ 22 000 caractères et au moins 2,5 s entre deux messages.
Chaque client écoute `voice/{code}` et ne joue que les messages des autres, envoyés après son arrivée.

## 6 ter. Profils, jetons et amis

- `wallets/{uid}/tokens` : créé à 1000 par le client (valeur imposée par les règles), puis écrit par l'arbitre seul : mise au lancement (`meta/pot` = 4), gains dans la même écriture atomique que le statut `FINISHED`.
- `profiles/{uid}` : nom, portrait, étoiles, code ami ; `friendCodes/{code}` → uid.
- `friendRequests/{destinataire}/{expéditeur}` puis `friends/{a}/{b}` et `friends/{b}/{a}` : l'amitié n'est possible qu'après une demande de l'autre.
- `invites/{destinataire}/{expéditeur}` : réservé aux amis, membre du salon concerné. Pas de notification push : lu quand l'appli est ouverte.
- Limites : les étoiles sont déclarées par le client ; réinstaller l'appli crée un nouveau compte anonyme.

## 7. Découpage en modules

```
:domain     (Kotlin pur)   + multiplayer/ : RoomCode, Room, RoomState, MultiplayerError, MultiplayerRepository
:protocol   (Kotlin pur)   DTO réseau (compatibles Firebase), CardCodec, GameStateMapper, RoomMapper, DbPaths
                           → partagé par l'appli ET par l'arbitre serveur
:network    (Android, à venir)  FirebaseMultiplayerRepository (Auth anonyme, callbackFlow, onDisconnect)
:referee    (JVM, à venir)      Cloud Function : déclencheur actions/*, GameReducer, bots, écriture atomique
:app        (à venir)           écrans Lobby / Rejoindre / Table en ligne
```

Le domaine ne connaît pas Firebase ; Firebase ne connaît pas le domaine en dehors de `:protocol`.
