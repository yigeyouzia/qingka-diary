#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
url="http://127.0.0.1:${PORT:-8080}"
ready() {
  curl --noproxy '*' -fsS "$url/api/v1/health" 2>/dev/null | grep -q '"photoRecognition"'
}
if ready; then
  open "$url/"
  exit 0
fi
if [[ ! -f server/target/kaluli.jar ]]; then
  ./scripts/build
fi
./scripts/run &
pid=$!
trap 'kill "$pid" 2>/dev/null || true' EXIT
for i in {1..80}; do
  if ! kill -0 "$pid" 2>/dev/null; then
    echo '启动失败，请查看上面的错误信息。'
    exit 1
  fi
  if ready; then
    open "$url/"
    echo '服务已启动。按 Control+C 停止服务。'
    break
  fi
  sleep 0.5
done
wait "$pid"
