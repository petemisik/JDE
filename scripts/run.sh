#!/usr/bin/env bash
# Build and run the JDE compositor.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

"$ROOT/scripts/build.sh"

exec java --enable-native-access=ALL-UNNAMED -jar "$ROOT/out/jde-compositor.jar" "$@"
