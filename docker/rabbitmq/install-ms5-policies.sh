#!/bin/sh
# Installe les politiques RabbitMQ attendues par MS5 (profil Docker ms5).
# Idempotent : les PUT remplacent les politiques existantes.
set -eu

: "${RABBITMQ_DEFAULT_USER:?RABBITMQ_DEFAULT_USER manquant}"
: "${RABBITMQ_DEFAULT_PASS:?RABBITMQ_DEFAULT_PASS manquant}"

API="http://rabbitmq:15672/api"
AUTH="${RABBITMQ_DEFAULT_USER}:${RABBITMQ_DEFAULT_PASS}"

# Attendre que l'API de management reponde (le healthcheck du broker peut
# etre pret avant le plugin management).
attempt=0
until curl -fsS -u "$AUTH" "$API/overview" >/dev/null 2>&1; do
  attempt=$((attempt + 1))
  if [ "$attempt" -ge 30 ]; then
    echo "API management RabbitMQ indisponible" >&2
    exit 1
  fi
  sleep 2
done

curl -fsS -u "$AUTH" -X PUT \
  -H 'Content-Type: application/json' \
  --data-binary @- \
  "$API/policies/%2F/ms5-notifications-dlx" <<'JSON'
{"pattern":"^ms5\\.(favorite-added|air-quality-updated|previsions-actualisees|location-deleted|irrigation\\.reserve\\.low|irrigation\\.restriction|irrigation\\.bilan)\\.queue$","definition":{"dead-letter-exchange":"ms5.dead-letter.exchange","dead-letter-routing-key":"failed"},"priority":10,"apply-to":"queues"}
JSON

curl -fsS -u "$AUTH" -X PUT \
  -H 'Content-Type: application/json' \
  --data-binary @- \
  "$API/policies/%2F/ms5-dlq-retention" <<'JSON'
{"pattern":"^ms5\\.dead-letter\\.queue$","definition":{"message-ttl":604800000,"max-length-bytes":100000000,"overflow":"drop-head"},"priority":20,"apply-to":"queues"}
JSON

echo "Politiques RabbitMQ MS5 installees."
