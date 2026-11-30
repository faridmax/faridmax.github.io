# Déploie l'arbitre (3 Cloud Functions gen2 + tâche Cloud Scheduler) sur le projet Firebase.
# Prérequis : gcloud connecté (gcloud auth login), forfait Blaze, puis :
#   .\gradlew.bat :referee:deployJar
#   .\firebase\deploy-referee.ps1 [-Only actions|presence|sweep|scheduler]
param(
    [string]$Project = "coinche-en-ligne",
    [string]$Region = "europe-west1",
    [string]$Only = ""
)
# « Continue » : gcloud écrit sa progression sur stderr, que PowerShell 5.1 prendrait pour une erreur fatale.
# Les échecs sont détectés par le code de sortie ($LASTEXITCODE).
$ErrorActionPreference = "Continue"
$gcloud = "C:\Program Files (x86)\Google\Cloud SDK\google-cloud-sdk\bin\gcloud.cmd"
$root = Split-Path -Parent $PSScriptRoot
$source = Join-Path $root "referee\build\deploy"
$dbUrl = "https://$Project-default-rtdb.$Region.firebasedatabase.app"
$instance = "$Project-default-rtdb"
if (-not (Test-Path (Join-Path $source "referee.jar"))) { throw "referee.jar absent : lancez d'abord .\gradlew.bat :referee:deployJar" }

function Invoke-Gcloud([string[]]$arguments) {
    & $gcloud @arguments
    if ($LASTEXITCODE -ne 0) { throw "gcloud a échoué (code $LASTEXITCODE)" }
}

if ($Only -eq "" -or $Only -eq "iam") {
    # Les déclencheurs Realtime Database (Eventarc) livrent les événements via le compte de service par défaut.
    $number = & $gcloud projects describe $Project --format="value(projectNumber)"
    Invoke-Gcloud @("projects", "add-iam-policy-binding", $Project,
        "--member=serviceAccount:$number-compute@developer.gserviceaccount.com",
        "--role=roles/eventarc.eventReceiver", "--condition=None", "--quiet")
}

$common = @("--gen2", "--runtime=java17", "--region=$Region", "--source=$source",
    "--set-env-vars=DATABASE_URL=$dbUrl", "--memory=512Mi", "--project=$Project", "--quiet")

if ($Only -eq "" -or $Only -eq "actions") {
    Write-Host "== coinche-referee-actions =="
    Invoke-Gcloud (@("functions", "deploy", "coinche-referee-actions") + $common + @(
        "--entry-point=com.coinche.referee.firebase.ActionTriggerFunction",
        "--trigger-event-filters=type=google.firebase.database.ref.v1.created",
        "--trigger-event-filters=instance=$instance",
        "--trigger-event-filters-path-pattern=ref=/rooms/{code}/actions/{actionId}",
        "--trigger-location=$Region", "--timeout=540s", "--max-instances=20"))
}
if ($Only -eq "" -or $Only -eq "presence") {
    Write-Host "== coinche-referee-presence =="
    Invoke-Gcloud (@("functions", "deploy", "coinche-referee-presence") + $common + @(
        "--entry-point=com.coinche.referee.firebase.PresenceTriggerFunction",
        "--trigger-event-filters=type=google.firebase.database.ref.v1.written",
        "--trigger-event-filters=instance=$instance",
        "--trigger-event-filters-path-pattern=ref=/presence/{code}/{uid}",
        "--trigger-location=$Region", "--timeout=540s", "--max-instances=20"))
}
if ($Only -eq "" -or $Only -eq "sweep") {
    Write-Host "== coinche-referee-sweep =="
    Invoke-Gcloud (@("functions", "deploy", "coinche-referee-sweep") + $common + @(
        "--entry-point=com.coinche.referee.firebase.SweepFunction",
        "--trigger-http", "--no-allow-unauthenticated", "--timeout=300s"))
}
if ($Only -eq "" -or $Only -eq "scheduler") {
    Write-Host "== tâche Cloud Scheduler coinche-sweep =="
    $number = & $gcloud projects describe $Project --format="value(projectNumber)"
    $serviceAccount = "$number-compute@developer.gserviceaccount.com"
    $uri = & $gcloud functions describe coinche-referee-sweep --gen2 --region=$Region --project=$Project --format="value(serviceConfig.uri)"
    # Le planificateur appelle la fonction privée avec un jeton OIDC du compte de service par défaut.
    Invoke-Gcloud @("functions", "add-invoker-policy-binding", "coinche-referee-sweep", "--region=$Region",
        "--member=serviceAccount:$serviceAccount", "--project=$Project")
    & $gcloud scheduler jobs describe coinche-sweep --location=$Region --project=$Project *> $null
    $verb = if ($LASTEXITCODE -eq 0) { "update" } else { "create" }
    Invoke-Gcloud @("scheduler", "jobs", $verb, "http", "coinche-sweep", "--location=$Region", "--schedule=* * * * *",
        "--uri=$uri", "--http-method=POST", "--oidc-service-account-email=$serviceAccount",
        "--oidc-token-audience=$uri", "--project=$Project", "--quiet")
}
Write-Host "Arbitre déployé."
