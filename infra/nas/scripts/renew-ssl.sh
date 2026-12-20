#!/usr/bin/env bash
set -euo pipefail

export PATH="/usr/local/bin:/usr/bin:/bin:/usr/sbin:/sbin:${PATH}"

# Let's Encrypt 인증서 자동 갱신 + Nginx 무중단 리로드
# DSM 제어판 > 작업 스케줄러에 주 1회(예: 매주 일요일 04:30) 등록 권장

INFRA_DIR="/volume1/docker/infra"

cd "${INFRA_DIR}"
docker compose --profile tools run --rm certbot renew --webroot -w /var/www/certbot --quiet
docker exec infra-nginx nginx -s reload
