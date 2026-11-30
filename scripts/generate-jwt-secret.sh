#!/usr/bin/env bash
# Génère une clé JWT de 32 octets aléatoires encodée en Base64 et vérifie sa taille.
# La clé s'affiche une seule fois : copiez-la dans JWT_SECRET_BASE64 du fichier .env.
set -euo pipefail

KEY="$(openssl rand -base64 32)"
SIZE="$(printf '%s' "$KEY" | openssl base64 -d -A | wc -c | tr -d ' ')"

if [ "$SIZE" -lt 32 ]; then
  echo "Erreur : la clé ne fait que $SIZE octets." >&2
  exit 1
fi
echo "Taille après décodage : $SIZE octets (minimum 32)"
echo "JWT_SECRET_BASE64=$KEY"
