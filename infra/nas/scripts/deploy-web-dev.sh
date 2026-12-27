#!/usr/bin/env bash
set -euo pipefail

export PATH="/usr/local/bin:/usr/bin:/bin:/usr/sbin:/sbin:${PATH}"

# Vintly Web DEV 배포 스크립트
# 사용법:
#   printf '%s\n' "$GHCR_TOKEN" | sudo /volume1/docker/scripts/deploy-web-dev.sh <WEB_IMAGE_TAG> <GHCR_USER>

DEV_DIR="/volume1/docker/vintly-dev"

if [ $# -ge 1 ] && [ -n "$1" ]; then
  export WEB_IMAGE="$1"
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

echo "==> Deploying vintly-web DEV (${WEB_IMAGE:-from .env})..."
docker compose pull web
docker compose up -d --no-deps --force-recreate web

echo "==> Waiting for vintly-dev-web health check..."
for i in $(seq 1 20); do
  if docker exec infra-nginx wget -qO- "http://vintly-dev-web:3000/healthz" 2>/dev/null | grep -q '"status":"UP"'; then
    echo "==> vintly-dev-web is UP! (attempt ${i}/20)"
    docker image prune -f >/dev/null 2>&1 || true
    exit 0
  fi
  sleep 2
done

echo "ERROR: vintly-dev-web failed health check." >&2
docker logs --tail 50 vintly-dev-web || true
exit 1
