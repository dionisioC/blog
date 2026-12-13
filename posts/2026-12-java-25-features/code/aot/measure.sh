#!/usr/bin/env bash
# Average wall-clock startup of app.jar over 20 runs, without and with the AOT cache.
set -euo pipefail
cd "$(dirname "$0")"

average() {
  local total=0
  for _ in $(seq 1 20); do
    local start end
    start=$(date +%s%N)
    java "$@" -jar app.jar >/dev/null
    end=$(date +%s%N)
    total=$((total + (end - start) / 1000000))
  done
  echo "$((total / 20)) ms"
}

echo "without cache: $(average)"
echo "with cache:    $(average -XX:AOTCache=app.aot)"
