#!/usr/bin/env bash
set -euo pipefail

# Synology 비대화형 SSH에서도 docker 바이너리를 찾을 수 있도록 PATH 명시
export PATH="/usr/local/bin:/usr/bin:/bin:/usr/sbin:/sbin:${PATH}"

# NewVintly DEV 배포 스크립트 (단순 재기동 방식)
# 사용법:
#   일반 실행: sudo /volume1/docker/scripts/deploy-dev.sh <IMAGE_TAG>
#   비공개 GHCR pull 포함: printf '%s\n' "$GHCR_TOKEN" | sudo /volume1/docker/scripts/deploy-dev.sh <IMAGE_TAG> <GHCR_USER>

DEV_DIR="/volume1/docker/vintly-dev"

if [ $# -ge 1 ] && [ -n "$1" ]; then
  export APP_IMAGE="$1"
fi

if [ $# -ge 2 ] && [ -n "$2" ]; then
  GHCR_USER="$2"
  IFS= read -r GHCR_TOKEN || true
  if [ -n "${GHCR_TOKEN}" ]; then
    echo "==> Logging in to ghcr.io as ${GHCR_USER}..."
    printf '%s\n' "${GHCR_TOKEN}" | docker login ghcr.io -u "${GHCR_USER}" --password-stdin >/dev/null
  fi
fi

cd "${DEV_DIR}"

echo "==> Deploying NewVintly DEV (${APP_IMAGE:-from .env})..."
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
