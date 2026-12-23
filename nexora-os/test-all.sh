#!/bin/bash
# Teste tout NEXORA OS : le cloud, puis le launcher face à un vrai serveur cloud temporaire.
set -e; cd "$(dirname "$0")"; G=${GRADLE:-./gradlew}
[ -n "$SKIP_CLOUD" ] || (cd cloud && $G test installDist --console=plain)
export NEXORA_MASTER_KEY=$(openssl rand -base64 32) NEXORA_DATA=$(mktemp -d) PORT=8191
cloud/build/install/nexora-cloud/bin/nexora-cloud > "$NEXORA_DATA/log.txt" 2>&1 & P=$!
trap 'kill $P 2>/dev/null; rm -rf "$NEXORA_DATA"' EXIT
for i in $(seq 60); do curl -sf localhost:$PORT/health >/dev/null && break; sleep .5; done
cd android && NEXORA_TEST_SERVER=http://127.0.0.1:$PORT $G :launcher:testDebugUnitTest --console=plain "$@"
