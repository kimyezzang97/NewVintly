#!/usr/bin/env bash
set -euo pipefail

# NewVintly DEV 배포 스크립트 (단순 재기동 방식)
# 사용법: bash /volume1/docker/scripts/deploy-dev.sh [IMAGE_TAG]

DEV_DIR="/volume1/docker/vintly-dev"

if [ $# -ge 1 ]; then
  export APP_IMAGE="$1"
fi

cd "${DEV_DIR}"

echo "==> Deploying NewVintly DEV..."
docker compose up -d mariadb redis
docker compose pull app
docker compose up -d --no-deps --force-recreate app

echo "==> Waiting for vintly-dev-app health check..."
for i in $(seq 1 30); do
  if docker exec infra-nginx wget -qO- "http://vintly-dev-app:8080/actuator/health" 2>/dev/null | grep -q '"status":"UP"'; then
    echo "==> vintly-dev-app is UP! (attempt ${i}/30)"
    docker image prune -f >/dev/null 2>&1 || true
    exit 0
  fi
  sleep 2
done

echo "ERROR: vintly-dev-app failed health check." >&2
docker logs --tail 50 vintly-dev-app || true
exit 1
