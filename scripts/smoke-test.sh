#!/usr/bin/env bash
# End-to-end smoke test: start the headless compositor, connect a client to the
# real Wayland socket, and complete a wl_display.sync round-trip.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

if ! command -v python3 >/dev/null 2>&1; then
  echo "smoke: python3 is required for the raw Wayland probe" >&2
  exit 1
fi

"$ROOT/scripts/build.sh" >/dev/null

RUNTIME_DIR="${XDG_RUNTIME_DIR:-/tmp}"
SOCKET="jde-smoke-$$"
LOG="$(mktemp)"
PID=""

cleanup() {
  if [[ -n "$PID" ]] && kill -0 "$PID" 2>/dev/null; then
    kill "$PID" 2>/dev/null || true
    wait "$PID" 2>/dev/null || true
  fi
  rm -f "$LOG"
}
trap cleanup EXIT

java --enable-native-access=ALL-UNNAMED -jar out/jde-compositor.jar \
  --backend=headless --socket="$SOCKET" >"$LOG" 2>&1 &
PID=$!

SOCKET_PATH="$RUNTIME_DIR/$SOCKET"
for _ in $(seq 1 50); do
  [[ -S "$SOCKET_PATH" ]] && break
  if ! kill -0 "$PID" 2>/dev/null; then
    echo "smoke: compositor exited during startup" >&2
    cat "$LOG" >&2
    exit 1
  fi
  sleep 0.1
done

if [[ ! -S "$SOCKET_PATH" ]]; then
  echo "smoke: socket $SOCKET_PATH was not created" >&2
  cat "$LOG" >&2
  exit 1
fi

echo "smoke: compositor listening on $SOCKET_PATH"

python3 - "$SOCKET_PATH" <<'PY'
import socket
import struct
import sys

path = sys.argv[1]
sock = socket.socket(socket.AF_UNIX, socket.SOCK_STREAM)
sock.settimeout(3.0)
sock.connect(path)

# wl_display.sync(new_id=2): object 1, opcode 0, 12-byte message.
sock.sendall(struct.pack("<III", 1, (12 << 16) | 0, 2))

def read_exact(n):
    buf = b""
    while len(buf) < n:
        chunk = sock.recv(n - len(buf))
        if not chunk:
            raise SystemExit("connection closed after %d/%d bytes" % (len(buf), n))
        buf += chunk
    return buf

obj, word = struct.unpack("<II", read_exact(8))
size = word >> 16
opcode = word & 0xFFFF
payload = read_exact(size - 8)

if obj != 2 or opcode != 0 or size != 12:
    raise SystemExit("unexpected reply: object=%d opcode=%d size=%d" % (obj, opcode, size))

(serial,) = struct.unpack("<I", payload)
print("smoke: wl_display.sync -> wl_callback.done (serial %d)" % serial)
PY

echo "smoke: PASS"
