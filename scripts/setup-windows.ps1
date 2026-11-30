# ------------------------------------------------------------------
# Installation complète du TP sous Windows (à lancer UNE fois).
#   1. vérifie Java 21, Maven et MySQL (XAMPP, Laragon, WampServer ou MySQL 8)
#   2. crée le compte MySQL tp_api et les bases tp_rest / tp_rest_test
#   3. crée le fichier .env (mot de passe saisi, clé JWT générée)
#   4. compile le projet
#   5. démarre l'application une fois (création des tables), l'arrête,
#      puis applique sql\02-complements-schema.sql
#
# Utilisation, depuis le dossier du projet (Terminal d'IntelliJ) :
#   powershell -ExecutionPolicy Bypass -File scripts\setup-windows.ps1
# ------------------------------------------------------------------
# Les erreurs des commandes externes sont contrôlées via $LASTEXITCODE.
$ErrorActionPreference = "Continue"
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

function Step($text) { Write-Host "`n=== $text" -ForegroundColor Cyan }
function Fail($text) { Write-Host "ERREUR : $text" -ForegroundColor Red; exit 1 }

# ---------------------------------------------------------------- 1. outils
Step "1/5 Vérification des outils (Java, Maven, MySQL)"

$javaVersion = (cmd /c "java -version 2>&1" | Select-Object -First 1) -as [string]
if (-not $javaVersion) { Fail "Java introuvable. Installez le JDK 21 et ajoutez-le au PATH." }
Write-Host "Java : $javaVersion"
if ($javaVersion -notmatch '"(2[1-9]|[3-9][0-9])') {
    Fail "Le JDK 21 (ou plus) est requis. Corrigez JAVA_HOME et le PATH."
}

$mvn = Get-Command mvn -ErrorAction SilentlyContinue
if (-not $mvn) {
    $ideaMaven = Get-ChildItem "C:\Program Files\JetBrains\*\plugins\maven\lib\maven3\bin\mvn.cmd" -ErrorAction SilentlyContinue |
            Select-Object -First 1
    if ($ideaMaven) {
        $env:PATH = "$($ideaMaven.DirectoryName);$env:PATH"
        Write-Host "Maven : utilisation du Maven intégré à IntelliJ ($($ideaMaven.DirectoryName))"
    } else {
        Fail "Maven introuvable. Installez Maven 3.9 (https://maven.apache.org) ou ouvrez le projet dans IntelliJ."
    }
}
& mvn -version | Select-Object -First 3

$mysqlCmd = Get-Command mysql -ErrorAction SilentlyContinue
if ($mysqlCmd) {
    $mysqlPath = $mysqlCmd.Source
} else {
    $candidates = @(
        "C:\laragon\bin\mysql\*\bin\mysql.exe",
        "C:\xampp\mysql\bin\mysql.exe",
        "C:\wamp64\bin\mysql\*\bin\mysql.exe",
        "C:\wamp64\bin\mariadb\*\bin\mysql.exe",
        "C:\wamp\bin\mysql\*\bin\mysql.exe",
        "C:\Program Files\MySQL\MySQL Server *\bin\mysql.exe",
        "C:\Program Files\MariaDB *\bin\mysql.exe"
    )
    $found = $null
    foreach ($pattern in $candidates) {
        $found = Get-ChildItem $pattern -ErrorAction SilentlyContinue | Sort-Object FullName -Descending | Select-Object -First 1
        if ($found) { break }
    }
    if (-not $found) { Fail "Client mysql introuvable. Démarrez XAMPP, Laragon ou WampServer, ou installez MySQL 8." }
    $mysqlPath = $found.FullName
}
Write-Host "mysql : $mysqlPath"

# UTF-8 pour tout ce qui est envoyé à mysql.exe par l'entrée standard
$OutputEncoding = New-Object System.Text.UTF8Encoding($false)

function Read-Secret($prompt) {
    $s = Read-Host $prompt -AsSecureString
    $b = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($s)
    try { return [Runtime.InteropServices.Marshal]::PtrToStringAuto($b) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($b) }
}

# ---------------------------------------------------------------- 2. base
Step "2/5 Création du compte tp_api et des bases (compte d'administration root)"
Write-Host "Vérifiez que MySQL est démarré (XAMPP / Laragon / WampServer : bouton Start MySQL)."
$rootPassword = Read-Secret "Mot de passe de root MySQL (laissez vide et appuyez sur Entrée s'il n'y en a pas, cas de XAMPP et Laragon)"
$tpPassword = Read-Secret "Choisissez le mot de passe de tp_api (8 caractères ou plus)"
if ($tpPassword.Length -lt 8) { Fail "Mot de passe trop court." }
if ($tpPassword -match '[\r\n\\]') { Fail "Le mot de passe ne doit contenir ni retour à la ligne ni barre oblique inverse (\)." }

$escaped = $tpPassword.Replace("'", "''")
$sql01 = "SET @tp_password = '$escaped';`n" + (Get-Content "sql\01-create-user-and-databases.sql" -Raw -Encoding UTF8)
if ($rootPassword) { $env:MYSQL_PWD = $rootPassword }
$sql01 | & $mysqlPath -u root -h localhost --default-character-set=utf8mb4
$code = $LASTEXITCODE
Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
Remove-Variable sql01, escaped, rootPassword
if ($code -ne 0) { Fail "La création du compte ou des bases a échoué (MySQL démarré ? mot de passe root correct ?)." }
Write-Host "Compte tp_api et bases tp_rest / tp_rest_test prêts." -ForegroundColor Green

# ---------------------------------------------------------------- 3. .env
Step "3/5 Fichier .env"
$bytes = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($bytes); $rng.Dispose()
$jwtKey = [Convert]::ToBase64String($bytes)

if (Test-Path ".env") {
    Copy-Item ".env" ".env.backup" -Force
    Write-Host "Un .env existait : copie de sauvegarde dans .env.backup"
}
$envContent = @"
DB_URL=jdbc:mysql://127.0.0.1:3306/tp_rest?allowPublicKeyRetrieval=true&useSSL=false
DB_USERNAME=tp_api
DB_PASSWORD=$tpPassword
JWT_SECRET_BASE64=$jwtKey
JWT_TTL_SECONDS=900
SPRING_PROFILES_ACTIVE=tp
TEST_DB_URL=jdbc:mysql://127.0.0.1:3306/tp_rest_test?allowPublicKeyRetrieval=true&useSSL=false
"@
[System.IO.File]::WriteAllText((Join-Path $root ".env"), $envContent + "`n", (New-Object System.Text.UTF8Encoding($false)))
Write-Host ".env créé (ignoré par Git). Clé JWT : 32 octets aléatoires." -ForegroundColor Green

# Variables pour la suite de ce script
$env:DB_URL = "jdbc:mysql://127.0.0.1:3306/tp_rest?allowPublicKeyRetrieval=true&useSSL=false"
$env:DB_USERNAME = "tp_api"
$env:DB_PASSWORD = $tpPassword
$env:JWT_SECRET_BASE64 = $jwtKey
$env:JWT_TTL_SECONDS = "900"
$env:SPRING_PROFILES_ACTIVE = "tp"

# ---------------------------------------------------------------- 4. build
Step "4/5 Compilation (mvn -DskipTests package)"
& mvn -q -DskipTests package
if ($LASTEXITCODE -ne 0) { Fail "La compilation a échoué : copiez l'erreur ci-dessus." }
$jar = Get-ChildItem "target\tp-rest-api-*.jar" | Where-Object { $_.Name -notlike "*.original" } | Select-Object -First 1
Write-Host "Compilation réussie : $($jar.Name)" -ForegroundColor Green

# ---------------------------------------------------------------- 5. tables
Step "5/5 Premier démarrage (création des tables) puis compléments SQL"
$log = Join-Path $root "target\premier-demarrage.log"
$app = Start-Process -FilePath "java" -ArgumentList "-jar", "`"$($jar.FullName)`"" -PassThru -NoNewWindow `
        -RedirectStandardOutput $log -RedirectStandardError "$log.err"
$ready = $false
for ($i = 0; $i -lt 90; $i++) {
    Start-Sleep -Seconds 2
    if ($app.HasExited) { break }
    try {
        $r = Invoke-WebRequest -Uri "http://localhost:8080/v3/api-docs" -UseBasicParsing -TimeoutSec 2
        if ($r.StatusCode -eq 200) { $ready = $true; break }
    } catch { }
}
if (-not $app.HasExited) { Stop-Process -Id $app.Id -Force }
if (-not $ready) { Fail "L'application n'a pas démarré. Voir $log et $log.err" }
Write-Host "Application démarrée puis arrêtée : tables users et products créées." -ForegroundColor Green

$env:MYSQL_PWD = $tpPassword
Get-Content "sql\02-complements-schema.sql" -Raw -Encoding UTF8 | & $mysqlPath -u tp_api -h 127.0.0.1 tp_rest
$code = $LASTEXITCODE
& $mysqlPath -u tp_api -h 127.0.0.1 tp_rest -e "SHOW TABLES;"
Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
if ($code -ne 0) { Fail "Le script sql\02-complements-schema.sql a échoué." }

Write-Host "`nInstallation terminée." -ForegroundColor Green
Write-Host @"

Étapes suivantes (voir README, sections 5 à 7) :
  Dans IntelliJ, menu déroulant des configurations en haut à droite :
  1. Premier ADMIN : ajoutez TEMPORAIREMENT la ligne BOOTSTRAP_ADMIN_PASSWORD=<votre_mot_de_passe> dans .env,
     lancez « TpRestApi (premier ADMIN - bootstrap) », attendez « premier ADMIN créé »,
     arrêtez (carré rouge) puis SUPPRIMEZ la ligne BOOTSTRAP_ADMIN_PASSWORD de .env.
  2. Lancer l'API :   « TpRestApi (profil tp) »
  3. Swagger UI :     http://localhost:8080/swagger-ui/index.html
  4. Tests :          « Tests (mvn test) »
"@
