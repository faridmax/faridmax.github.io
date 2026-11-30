# Mise en service du mode en ligne

Ce qui se fait **dans votre compte Firebase / Google Cloud** (je ne peux pas le faire à votre place).
Comptez 20 à 30 minutes la première fois.

## 1. Projet Firebase

1. <https://console.firebase.google.com> → **Ajouter un projet** (ex. `coinche-en-ligne`). Google Analytics : facultatif.
2. **Ajouter une appli Android** : nom de package `com.coinche.app`.
3. Télécharger **`google-services.json`** et le placer dans `app/` (il sera branché à l'étape 3, avec les écrans).
   Ce fichier n'est pas secret, mais inutile de le publier : il est dans `.gitignore`.

## 2. Authentification anonyme

Console → **Authentication** → *Commencer* → onglet **Méthode de connexion** → **Anonyme** → *Activer*.

## 3. Realtime Database + règles de sécurité

1. Console → **Realtime Database** → *Créer une base de données* → emplacement **europe-west1 (Belgique)**
   → démarrer en **mode verrouillé**.
2. Notez l'URL affichée, ex. `https://coinche-en-ligne-default-rtdb.europe-west1.firebasedatabase.app`.
3. Publier les règles du projet, au choix :
   - **Console** : onglet *Règles* → coller le contenu de `firebase/database.rules.json` → *Publier* ;
   - **Firebase CLI** (Node.js requis) :
     ```bash
     npm install -g firebase-tools
     firebase login
     firebase use --add            # choisir le projet
     firebase deploy --only database
     ```
4. (Recommandé) Tester les règles dans le **Simulateur de règles** de la console : par exemple, une lecture de
   `/hands/COIN42/NORTH` par un `uid` qui n'est pas assis au Nord doit être **refusée**.

## 4. Forfait Blaze

Console → ⚙️ → *Utilisation et facturation* → **Passer au forfait Blaze**. Obligatoire pour l'arbitre
(Cloud Functions). Le quota gratuit couvre largement des parties entre amis ; fixez une **alerte de budget**
(ex. 5 €) dans Google Cloud → Facturation → Budgets.

## 5. Déployer l'arbitre (Cloud Functions 2ᵉ génération, Java 17)

Prérequis : [Google Cloud CLI](https://cloud.google.com/sdk/docs/install) (`gcloud`), connecté au projet :

```bash
gcloud auth login
gcloud config set project coinche-en-ligne
gcloud services enable cloudfunctions.googleapis.com cloudbuild.googleapis.com run.googleapis.com eventarc.googleapis.com artifactregistry.googleapis.com cloudscheduler.googleapis.com
```

Construire le JAR autonome :

```bash
./gradlew :referee:deployJar          # → referee/build/deploy/referee.jar
```

**Sous Windows, le plus simple** : le script fait tout (rôle Eventarc, 3 fonctions, tâche planifiée) :

```powershell
.\firebase\deploy-referee.ps1                    # projet coinche-en-ligne, région europe-west1
.\firebase\deploy-referee.ps1 -Only actions      # redéployer une seule partie (iam|actions|presence|sweep|scheduler)
```

> Premier déploiement : si gcloud répond « Permission denied while using the Eventarc Service Agent »,
> attendez 2–3 minutes (propagation des droits) et relancez.

Équivalent manuel — remplacez `PROJET` et `DB_URL` ci-dessous, puis déployez les trois fonctions :

```bash
# 1) Intentions des joueurs (enchère, carte, annonce, lancement)
gcloud functions deploy coinche-referee-actions --gen2 --runtime=java17 --region=europe-west1 \
  --source=referee/build/deploy --entry-point=com.coinche.referee.firebase.ActionTriggerFunction \
  --trigger-event-filters="type=google.firebase.database.ref.v1.created" \
  --trigger-event-filters="instance=PROJET-default-rtdb" \
  --trigger-event-filters-path-pattern="ref=/rooms/{code}/actions/{actionId}" \
  --trigger-location=europe-west1 --set-env-vars=DATABASE_URL=DB_URL \
  --timeout=540s --memory=512Mi --max-instances=20

# 2) Connexions / déconnexions (un bot remplace un joueur parti, il lui rend la main à son retour)
gcloud functions deploy coinche-referee-presence --gen2 --runtime=java17 --region=europe-west1 \
  --source=referee/build/deploy --entry-point=com.coinche.referee.firebase.PresenceTriggerFunction \
  --trigger-event-filters="type=google.firebase.database.ref.v1.written" \
  --trigger-event-filters="instance=PROJET-default-rtdb" \
  --trigger-event-filters-path-pattern="ref=/presence/{code}/{uid}" \
  --trigger-location=europe-west1 --set-env-vars=DATABASE_URL=DB_URL \
  --timeout=540s --memory=512Mi --max-instances=20

# 3) Balayage chaque minute (joueurs inactifs) — HTTP privé appelé par Cloud Scheduler
gcloud functions deploy coinche-referee-sweep --gen2 --runtime=java17 --region=europe-west1 \
  --source=referee/build/deploy --entry-point=com.coinche.referee.firebase.SweepFunction \
  --trigger-http --no-allow-unauthenticated --set-env-vars=DATABASE_URL=DB_URL --timeout=300s --memory=512Mi

gcloud scheduler jobs create http coinche-sweep --location=europe-west1 --schedule="* * * * *" \
  --uri="$(gcloud functions describe coinche-referee-sweep --gen2 --region=europe-west1 --format='value(serviceConfig.uri)')" \
  --oidc-service-account-email="NUMERO_PROJET-compute@developer.gserviceaccount.com"
```

Les fonctions utilisent le compte de service par défaut du projet, qui a accès à la Realtime Database :
aucune clé à télécharger.

## 6. Vérifier

- Console → **Cloud Functions** → journaux de `coinche-referee-actions` : chaque coup y apparaît
  (« [COIN42] SOUTH : V♥ », « auto : Passe », « refus NORTH : Ce n'est pas à Nord de jouer »…).
- Realtime Database → *Données* : `rooms/{code}/public/stateVersion` augmente à chaque coup ;
  `refereeLocks/{code}` n'existe que pendant le traitement.

## Coûts indicatifs

Une partie ≈ 300 coups ≈ 300 invocations de quelques centaines de ms et quelques centaines de Ko échangés :
bien en dessous des quotas gratuits mensuels (2 millions d'invocations, 10 Go de transfert RTDB).
