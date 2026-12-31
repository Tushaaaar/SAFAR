#!/bin/sh
# Usage: sh scripts/restore-db.sh backups/safar-YYYYmmddTHHMMSSZ.dump [backups/uploads-YYYYmmddTHHMMSSZ.tar.gz]
set -eu
cd /opt/safar
test -f "$1"

docker compose -f docker-compose.prod.yml --env-file .env.prod stop backend
docker compose -f docker-compose.prod.yml --env-file .env.prod exec -T postgres \
  pg_restore -U "${POSTGRES_USER:-safar}" -d "${POSTGRES_DB:-safar}" --clean --if-exists < "$1"
docker compose -f docker-compose.prod.yml --env-file .env.prod start backend

if [ -n "${2:-}" ] && [ -f "$2" ]; then
  docker compose -f docker-compose.prod.yml --env-file .env.prod exec -T backend \
    tar -xzf - -C /data < "$2"
fi

echo "restore ok"
