#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SPEC="$ROOT/api/openapi/zoneminder.openapi.json"
OUT="$ROOT/api/generated/kotlin"

if ! command -v openapi-generator-cli >/dev/null 2>&1; then
  echo "openapi-generator-cli is required. Install it, then rerun this script." >&2
  exit 1
fi

rm -rf "$OUT"
openapi-generator-cli generate \
  -g kotlin \
  -i "$SPEC" \
  -o "$OUT" \
  --library jvm-okhttp4 \
  --additional-properties=packageName=com.zoneminder.mobile.generated,serializationLibrary=gson,dateLibrary=java8
echo "Generated Kotlin client into $OUT"
