#!/bin/sh
# Daily cron: 15 2 * * * /opt/safar/scripts/backup-db.sh >> /var/log/safar-backup.log 2>&1
set -eu
cd /opt/safar
mkdir -p backups
STAMP=$(date -u +%Y%m%dT%H%M%SZ)

docker compose -f docker-compose.prod.yml --env-file .env.prod exec -T postgres \
  pg_dump -U "${POSTGRES_USER:-safar}" -d "${POSTGRES_DB:-safar}" -Fc > "backups/safar-$STAMP.dump"

docker compose -f docker-compose.prod.yml --env-file .env.prod cp anvil:/data/anvil-state.json "backups/anvil-$STAMP.json" || true

docker compose -f docker-compose.prod.yml --env-file .env.prod exec -T backend \
  tar -czf - -C /data uploads > "backups/uploads-$STAMP.tar.gz"

find backups -type f -mtime +14 -delete
echo "backup ok $STAMP"
