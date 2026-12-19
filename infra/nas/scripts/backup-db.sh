#!/usr/bin/env bash
set -euo pipefail

export PATH="/usr/local/bin:/usr/bin:/bin:/usr/sbin:/sbin:${PATH}"

# MariaDB 일일 자동 백업 스크립트 (PRD / DEV)
# DSM 제어판 > 작업 스케줄러에 매일 새벽 03:00 등록 권장

DATE_STR="$(date +%Y%m%d_%H%M%S)"
RETENTION_DAYS=14

backup_env() {
  local ENV_NAME="$1"
  local ENV_DIR="/volume1/docker/vintly-${ENV_NAME}"
  local BACKUP_DIR="/volume1/docker/backups/mariadb-${ENV_NAME}"
  local CONTAINER="vintly-${ENV_NAME}-mariadb"

  if ! docker ps --format '{{.Names}}' | grep -q "^${CONTAINER}$"; then
    echo "[SKIP] ${CONTAINER} is not running."
    return 0
  fi

  # .env에서 DB 자격증명 로드
  set -a
  # shellcheck disable=SC1090
  source "${ENV_DIR}/.env"
  set +a

  mkdir -p "${BACKUP_DIR}"
  local OUT_FILE="${BACKUP_DIR}/vintly_${ENV_NAME}_${DATE_STR}.sql.gz"

  echo "[BACKUP] ${CONTAINER} -> ${OUT_FILE}"
  docker exec "${CONTAINER}" mariadb-dump \
    -u root -p"${DB_ROOT_PASSWORD}" \
    --single-transaction --routines --triggers --default-character-set=utf8mb4 \
    "${DB_NAME:-vintly}" | gzip > "${OUT_FILE}"

  # 보관 기간 초과 파일 삭제
  find "${BACKUP_DIR}" -type f -name "*.sql.gz" -mtime +${RETENTION_DAYS} -delete
}

backup_env "prd"
backup_env "dev"

echo "[DONE] MariaDB backup finished at $(date)"
