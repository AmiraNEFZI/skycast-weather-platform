#!/bin/bash
# Genere docker-compose.killercoda.yml : meme contenu que docker-compose.yml, sans les blocs "build".
# KillerCoda telecharge les images depuis Docker Hub, il ne peut rien construire.
cd "$(dirname "$0")/.." || exit 1
awk '
  /^    build:/ { skip = 1; next }          # bloc build ou build sur une ligne
  skip && /^      / { next }                # lignes indentees du bloc build
  { skip = 0 }
  /^#   docker compose up -d --build/ { print "#   docker compose up -d   (fichier genere par docker/generer-killercoda.sh)"; next }
  { print }
' docker-compose.yml > docker-compose.killercoda.yml
docker compose -f docker-compose.killercoda.yml config -q && echo "docker-compose.killercoda.yml OK"
