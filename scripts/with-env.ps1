# ------------------------------------------------------------------
# Charge le fichier .env dans l'environnement du processus puis exécute la commande donnée.
# Spring Boot ne lit pas .env lui-même : c'est ce script qui définit les variables.
# Une variable déjà définie dans la session n'est PAS écrasée par .env.
#
# Exemples (Windows PowerShell) :
#   .\scripts\with-env.ps1 mvn spring-boot:run
#   .\scripts\with-env.ps1 mvn test
# Si l'exécution de scripts est bloquée :
#   Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass
# ------------------------------------------------------------------
param(
    [Parameter(Mandatory = $true, ValueFromRemainingArguments = $true)]
    [string[]] $Command
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$envFile = if ($env:ENV_FILE) { $env:ENV_FILE } else { Join-Path $root ".env" }

if (-not (Test-Path $envFile)) {
    Write-Error "Fichier $envFile introuvable : copiez .env.example en .env et complétez-le."
    exit 1
}

foreach ($rawLine in Get-Content -Path $envFile -Encoding UTF8) {
    $line = $rawLine.TrimStart()
    if ($line -eq "" -or $line.StartsWith("#")) { continue }
    $index = $line.IndexOf("=")
    if ($index -lt 1) { continue }
    $key = $line.Substring(0, $index).Trim()
    $value = $line.Substring($index + 1)
    if ($key -notmatch '^[A-Za-z_][A-Za-z0-9_]*$') { continue }
    if (-not (Test-Path "Env:$key")) {
        Set-Item -Path "Env:$key" -Value $value
    }
}

Set-Location $root
$exe = $Command[0]
$arguments = @()
if ($Command.Length -gt 1) { $arguments = $Command[1..($Command.Length - 1)] }
& $exe @arguments
exit $LASTEXITCODE
