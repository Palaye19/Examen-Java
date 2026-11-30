#!/usr/bin/env bash
# ------------------------------------------------------------------
# Charge le fichier .env dans l'environnement puis exécute la commande donnée.
# Spring Boot ne lit pas .env lui-même : c'est ce script qui exporte les variables.
# Une variable déjà définie dans le terminal n'est PAS écrasée par .env
# (pratique pour SPRING_PROFILES_ACTIVE=tp,bootstrap le temps de l'initialisation).
#
# Exemples (macOS / Linux) :
#   ./scripts/with-env.sh mvn spring-boot:run
#   ./scripts/with-env.sh mvn test
#   ENV_FILE=.env.autre ./scripts/with-env.sh mvn spring-boot:run
# ------------------------------------------------------------------
set -euo pipefail

cd "$(dirname "$0")/.."
ENV_FILE="${ENV_FILE:-.env}"

if [ ! -f "$ENV_FILE" ]; then
  echo "Fichier $ENV_FILE introuvable : copiez .env.example en .env et complétez-le." >&2
  exit 1
fi
if [ "$#" -eq 0 ]; then
  echo "Usage : ./scripts/with-env.sh <commande> [arguments...]" >&2
  exit 1
fi

while IFS= read -r line || [ -n "$line" ]; do
  line="${line%$'\r'}"                       # fichiers créés sous Windows
  [[ -z "${line// }" || "${line#"${line%%[![:space:]]*}"}" == \#* ]] && continue
  [[ "$line" != *=* ]] && continue
  key="${line%%=*}"
  key="${key//[[:space:]]/}"
  value="${line#*=}"
  if [[ ! "$key" =~ ^[A-Za-z_][A-Za-z0-9_]*$ ]]; then
    echo "Ligne ignorée dans $ENV_FILE (nom de variable invalide)" >&2
    continue
  fi
  if [ -z "${!key+x}" ]; then
    export "$key=$value"
  fi
done < "$ENV_FILE"

exec "$@"
