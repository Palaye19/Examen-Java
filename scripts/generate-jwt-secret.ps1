# Génère une clé JWT de 32 octets aléatoires encodée en Base64 et vérifie sa taille.
# La clé s'affiche une seule fois : copiez-la dans JWT_SECRET_BASE64 du fichier .env.
$bytes = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($bytes)
$rng.Dispose()
$key = [Convert]::ToBase64String($bytes)
$size = [Convert]::FromBase64String($key).Length
if ($size -lt 32) { Write-Error "La clé ne fait que $size octets."; exit 1 }
Write-Output "Taille après décodage : $size octets (minimum 32)"
Write-Output "JWT_SECRET_BASE64=$key"
