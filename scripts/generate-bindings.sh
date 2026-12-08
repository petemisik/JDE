#!/usr/bin/env bash
# Generate Java FFM bindings for wlroots with jextract.
#
# Chosen binding strategy: jextract (pure Java, no C shim). Bindings are
# generated from the wlroots headers installed on *this* machine, because
# struct layouts and signal offsets change between wlroots releases. Do not
# commit the generated sources; regenerate them per target.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

OUT="src/generated/java"
PACKAGE="com.jde.wlroots"

JEXTRACT="${JEXTRACT:-}"
if [[ -z "$JEXTRACT" ]]; then
  if command -v jextract >/dev/null 2>&1; then
    JEXTRACT="$(command -v jextract)"
  elif [[ -n "${JEXTRACT_HOME:-}" && -x "$JEXTRACT_HOME/bin/jextract" ]]; then
    JEXTRACT="$JEXTRACT_HOME/bin/jextract"
  fi
fi

if [[ -z "$JEXTRACT" ]]; then
  cat >&2 <<'EOF'
error: jextract not found.

jextract is not bundled with the JDK. Download the build that matches your JDK
from https://jdk.java.net/jextract/ and either put it on PATH or set:

  export JEXTRACT_HOME=/path/to/jextract
EOF
  exit 1
fi

# Locate an include root that contains wlr/backend.h. Newer distros install a
# versioned tree such as /usr/include/wlroots-0.19; an override is also
# supported for unusual layouts.
INCLUDE="${WLROOTS_INCLUDE:-}"
if [[ -z "$INCLUDE" ]]; then
  for candidate in /usr/include /usr/include/wlroots-*; do
    if [[ -f "$candidate/wlr/backend.h" ]]; then
      INCLUDE="$candidate"
      break
    fi
  done
fi

if [[ -z "$INCLUDE" ]]; then
  cat >&2 <<'EOF'
error: wlroots headers not found (looked for wlr/backend.h).

Install the development packages first. The package name is versioned on
newer Ubuntu/Debian releases, for example:

  sudo apt install libwlroots-0.19-dev libwayland-dev libxkbcommon-dev \
                   libinput-dev libdrm-dev libgbm-dev libegl-dev libseat-dev

Check the available name with: apt-cache search wlroots
EOF
  exit 1
fi

# Detect the linker library name from the pkg-config file. Versioned packages
# expose libwlroots-0.19.so (not libwlroots.so), so a hard-coded -lwlroots
# would fail to link.
LIB_NAME="${WLROOTS_LIB:-}"
if [[ -z "$LIB_NAME" ]]; then
  for pc in /usr/lib/*/pkgconfig/wlroots*.pc /usr/share/pkgconfig/wlroots*.pc; do
    [[ -f "$pc" ]] || continue
    detected="$(sed -n 's/^Libs:.*-l\([^[:space:]]*\).*/\1/p' "$pc" | head -n1)"
    if [[ -n "$detected" ]]; then
      LIB_NAME="$detected"
      break
    fi
  done
fi
[[ -n "$LIB_NAME" ]] || LIB_NAME="wlroots"

# Headers needed for the first vertical slice (backend, scene, xdg-shell, input).
REQUESTED_HEADERS=(
  wlr/backend.h
  wlr/render/wlr_renderer.h
  wlr/types/wlr_output.h
  wlr/types/wlr_output_layout.h
  wlr/types/wlr_scene.h
  wlr/types/wlr_xdg_shell.h
  wlr/types/wlr_seat.h
  wlr/types/wlr_cursor.h
  wlr/types/wlr_input_device.h
  wlr/types/wlr_keyboard.h
  wlr/types/wlr_keyboard_group.h
  wlr/types/wlr_pointer.h
  wlr/xcursor.h
)

HEADERS=()
for header in "${REQUESTED_HEADERS[@]}"; do
  if [[ -f "$INCLUDE/$header" ]]; then
    HEADERS+=("$INCLUDE/$header")
  else
    echo "warn: missing header $INCLUDE/$header (wlroots version mismatch?)" >&2
  fi
done

if [[ ${#HEADERS[@]} -eq 0 ]]; then
  echo "error: no usable wlroots headers found under $INCLUDE" >&2
  exit 1
fi

mkdir -p "$OUT"

echo "jextract : $JEXTRACT"
echo "include  : $INCLUDE"
echo "library  : $LIB_NAME"
echo "output   : $OUT (package $PACKAGE)"
echo "headers  : ${#HEADERS[@]}"

"$JEXTRACT" \
  -o "$OUT" \
  -t "$PACKAGE" \
  -l "$LIB_NAME" \
  -I "$INCLUDE" \
  "${HEADERS[@]}"

echo
echo "Generated bindings in $OUT."
echo "Now run: scripts/build.sh"
echo
echo "Reminder: generated code is pinned to the installed wlroots version."
echo "Regenerate on every machine/upgrade; it is intentionally gitignored."
