#!/usr/bin/env bash
set -euo pipefail

# Synology 비대화형 SSH에서도 docker 바이너리를 찾을 수 있도록 PATH 명시
export PATH="/usr/local/bin:/usr/bin:/bin:/usr/sbin:/sbin:${PATH}"

# NewVintly PRD 무중단 Blue/Green 배포 스크립트
# 사용법:
#   일반 실행: sudo /volume1/docker/scripts/deploy-prd-blue-green.sh <IMAGE_TAG>
#   비공개 GHCR pull 포함: printf '%s\n' "$GHCR_TOKEN" | sudo /volume1/docker/scripts/deploy-prd-blue-green.sh <IMAGE_TAG> <GHCR_USER>

PRD_DIR="/volume1/docker/vintly-prd"
UPSTREAM_FILE="/volume1/docker/infra/nginx/upstream/vintly-prd.inc"
NGINX_CONTAINER="infra-nginx"
MAX_RETRIES=30
SLEEP_SEC=2

if [ $# -ge 1 ] && [ -n "$1" ]; then
  export APP_IMAGE="$1"
fi

# GHCR 로그인 (2번째 인자로 GHCR_USER 전달 시 stdin에서 토큰 읽기 — ps aux 노출 방지)
if [ $# -ge 2 ] && [ -n "$2" ]; then
  GHCR_USER="$2"
  IFS= read -r GHCR_TOKEN || true
  if [ -n "${GHCR_TOKEN}" ]; then
    echo "==> Logging in to ghcr.io as ${GHCR_USER}..."
    printf '%s\n' "${GHCR_TOKEN}" | docker login ghcr.io -u "${GHCR_USER}" --password-stdin >/dev/null
  fi
fi

# 1. 현재 활성 슬롯(blue 또는 green) 판별
if grep -q "vintly-prd-blue" "${UPSTREAM_FILE}"; then
  CURRENT="blue"
  NEXT="green"
else
  CURRENT="green"
  NEXT="blue"
fi

NEXT_SERVICE="app-${NEXT}"
NEXT_CONTAINER="vintly-prd-${NEXT}"
CURRENT_SERVICE="app-${CURRENT}"
CURRENT_CONTAINER="vintly-prd-${CURRENT}"

echo "==> Current active slot: ${CURRENT} | Deploying to: ${NEXT}"

cd "${PRD_DIR}"

# 2. 신규 이미지 pull 및 대기 슬롯 기동 (DB/Redis가 내려가 있으면 함께 보장)
docker compose up -d mariadb redis
docker compose --profile "${NEXT}" pull "${NEXT_SERVICE}"
docker compose --profile "${NEXT}" up -d --no-deps --force-recreate "${NEXT_SERVICE}"

# 3. Nginx 컨테이너 내부에서 proxy-net 경유 /actuator/health 검증
echo "==> Waiting for ${NEXT_CONTAINER} health check..."
HEALTHY=false
for i in $(seq 1 "${MAX_RETRIES}"); do
  if docker exec "${NGINX_CONTAINER}" wget -qO- "http://${NEXT_CONTAINER}:8080/actuator/health" 2>/dev/null | grep -q '"status":"UP"'; then
    HEALTHY=true
    echo "==> ${NEXT_CONTAINER} is UP! (attempt ${i}/${MAX_RETRIES})"
    break
  fi
  sleep "${SLEEP_SEC}"
done

if [ "${HEALTHY}" != "true" ]; then
  echo "ERROR: ${NEXT_CONTAINER} failed health check. Rolling back (keeping ${CURRENT} active)." >&2
  docker logs --tail 50 "${NEXT_CONTAINER}" || true
  docker compose --profile "${NEXT}" stop "${NEXT_SERVICE}" || true
  exit 1
fi

# 4. Nginx upstream 스위칭 + 설정 검증 + 무중단 reload
echo "set \$vintly_prd_upstream http://${NEXT_CONTAINER}:8080;" > "${UPSTREAM_FILE}"
docker exec "${NGINX_CONTAINER}" nginx -t
docker exec "${NGINX_CONTAINER}" nginx -s reload
echo "==> Nginx switched traffic to ${NEXT_CONTAINER}"

# 5. 진행 중 요청 드레인 대기 후 구 컨테이너 중지
sleep 5
if docker ps --format '{{.Names}}' | grep -q "^${CURRENT_CONTAINER}$"; then
  echo "==> Stopping old container: ${CURRENT_CONTAINER}"
  docker compose --profile "${CURRENT}" stop "${CURRENT_SERVICE}"
fi

# 6. 미사용 구 이미지 정리
docker image prune -f >/dev/null 2>&1 || true

echo "==> PRD Blue/Green deploy complete! Active slot: ${NEXT}"
