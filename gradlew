#!/usr/bin/env sh
set -eu

APP_HOME="$(CDPATH="" cd -- "$(dirname -- "$0")" && pwd -P)"
GRADLE_VERSION="8.7"
GRADLE_ZIP_URL="https://services.gradle.org/distributions/gradle-${GRADLE_VERSION}-bin.zip"
CACHE_DIR="${GRADLE_USER_HOME:-$HOME/.gradle}/wrapper/custom-bootstrap/${GRADLE_VERSION}"
DIST_DIR="${CACHE_DIR}/gradle-${GRADLE_VERSION}"
ZIP_FILE="${CACHE_DIR}/gradle-${GRADLE_VERSION}-bin.zip"

if [ ! -x "${DIST_DIR}/bin/gradle" ]; then
  mkdir -p "${CACHE_DIR}"
  if [ ! -f "${ZIP_FILE}" ]; then
    curl -fsSL "${GRADLE_ZIP_URL}" -o "${ZIP_FILE}"
  fi
  rm -rf "${DIST_DIR}"
  unzip -qo "${ZIP_FILE}" -d "${CACHE_DIR}"
  chmod +x "${DIST_DIR}/bin/gradle"
fi

exec "${DIST_DIR}/bin/gradle" "$@"
