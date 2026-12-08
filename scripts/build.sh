#!/usr/bin/env bash
# Build the compositor with plain javac (no external dependencies; FFM is in the JDK).
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

OUT="out"
CLASSES="$OUT/classes"

# New compositor tree only. The legacy X11 prototype under
# src/com/jde/session and src/com/jde/winman is intentionally excluded.
SOURCE_DIRS=(
  src/com/jde/compositor
  src/com/jde/backend
  src/com/jde/wayland
  src/com/jde/wm
  src/com/jde/shell
)

# jextract-generated wlroots bindings, if present (see scripts/generate-bindings.sh).
if [[ -d src/generated/java ]]; then
  SOURCE_DIRS+=(src/generated/java)
fi

mapfile -t SOURCES < <(find "${SOURCE_DIRS[@]}" -name '*.java' -print 2>/dev/null | sort)
if [[ ${#SOURCES[@]} -eq 0 ]]; then
  echo "build: no sources found" >&2
  exit 1
fi

rm -rf "$CLASSES"
mkdir -p "$CLASSES"

javac -d "$CLASSES" "${SOURCES[@]}"

mkdir -p "$OUT"
cat > "$OUT/MANIFEST.MF" <<'EOF'
Manifest-Version: 1.0
Main-Class: com.jde.compositor.JdeCompositor
Enable-Native-Access: ALL-UNNAMED

EOF

jar --create --file "$OUT/jde-compositor.jar" --manifest "$OUT/MANIFEST.MF" -C "$CLASSES" .

echo "build: ${#SOURCES[@]} source files -> $OUT/jde-compositor.jar"
