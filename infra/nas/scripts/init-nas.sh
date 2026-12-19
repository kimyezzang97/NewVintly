#!/usr/bin/env bash
set -euo pipefail

# Synology NAS 초기 디렉터리 및 Docker 네트워크 생성 스크립트
# 사용법: NAS SSH에서 `bash init-nas.sh` 실행

BASE_DIR="/volume1/docker"

echo "[1/3] Creating directories under ${BASE_DIR}..."
mkdir -p \
  "${BASE_DIR}/infra/nginx/conf.d" \
  "${BASE_DIR}/infra/nginx/upstream" \
  "${BASE_DIR}/infra/nginx/certbot/conf" \
  "${BASE_DIR}/infra/nginx/certbot/www" \
  "${BASE_DIR}/infra/monitoring/prometheus/data" \
  "${BASE_DIR}/infra/monitoring/grafana/data" \
  "${BASE_DIR}/vintly-prd/mariadb" \
  "${BASE_DIR}/vintly-prd/redis" \
  "${BASE_DIR}/vintly-prd/uploads/images" \
  "${BASE_DIR}/vintly-prd/logs" \
  "${BASE_DIR}/vintly-dev/mariadb" \
  "${BASE_DIR}/vintly-dev/redis" \
  "${BASE_DIR}/vintly-dev/uploads/images" \
  "${BASE_DIR}/vintly-dev/logs" \
  "${BASE_DIR}/backups/mariadb-prd" \
  "${BASE_DIR}/backups/mariadb-dev" \
  "${BASE_DIR}/backups/config-snapshots" \
  "${BASE_DIR}/scripts"

echo "[2/3] Setting permissions for Prometheus/Grafana data directories..."
# Prometheus(nobody:65534), Grafana(472:472) 컨테이너 쓰기 권한 보장
chmod 777 "${BASE_DIR}/infra/monitoring/prometheus/data"
chmod 777 "${BASE_DIR}/infra/monitoring/grafana/data"

echo "[3/3] Creating isolated Docker bridge networks..."
for net in proxy-net vintly-prd-net vintly-dev-net monitoring-net; do
  if ! docker network inspect "${net}" >/dev/null 2>&1; then
    docker network create --driver bridge "${net}"
    echo "  Created network: ${net}"
  else
    echo "  Network already exists: ${net}"
  fi
done

echo "Done! Next: copy infra/nas/* files to ${BASE_DIR} and create .env files."
