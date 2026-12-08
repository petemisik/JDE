# JDE

A desktop environment written in Java — **JDE runs as the Wayland compositor**,
so it owns the display and can manage application windows itself.

Status: early foundation. The Wayland display/event-loop core and the window
manager model are in place; the wlroots backend that gives it real outputs and
input is the next milestone.

## Build and run

Requires JDK 22+ (developed on JDK 25). No Maven/Gradle, no external Java
dependencies: the native layer uses the Foreign Function & Memory API.

```bash
scripts/build.sh            # compile -> out/jde-compositor.jar
scripts/run.sh --doctor     # report Java + native library status
scripts/run.sh --self-test  # window-manager model tests (no native deps)
scripts/smoke-test.sh       # start headless + wl_display.sync round-trip
scripts/run.sh --backend=headless --size=1280x720
```

For the headless lifecycle you need `libwayland-server` at runtime:

```bash
sudo apt install libwayland-server0
```

`--backend=nested` and `--backend=drm` are scaffolded but need the wlroots
bindings described in `docs/ROADMAP.md`. Generate them with `jextract`:

```bash
sudo apt install libwlroots-0.19-dev libwayland-dev libxkbcommon-dev \
                 libinput-dev libdrm-dev libgbm-dev libegl-dev libseat-dev
# jextract: https://jdk.java.net/jextract/ (not bundled with the JDK)
scripts/generate-bindings.sh
scripts/build.sh
```

### Options

```
--backend=headless|nested|drm   output backend (default: headless)
--socket=NAME                   Wayland socket name (default: auto)
--size=WxH                      logical work area (default: 1920x1080)
--doctor                        environment report
--self-test                     window-manager tests
-h, --help
```

## Layout

```
src/com/jde/compositor/   startup, lifecycle, CLI, doctor
src/com/jde/wayland/      wl_display + event loop (FFM bindings)
src/com/jde/backend/      outputs/input backends (headless now, wlroots next)
src/com/jde/wm/           window model, focus, z-order, move/resize, layout
src/com/jde/shell/        desktop chrome (wallpaper, panel, launcher)
docs/ARCHITECTURE.md      design and the backend seam
docs/ROADMAP.md           phased plan to a usable compositor
```

The window manager is intentionally Wayland-free. A `SurfaceHandle` adapts
policy decisions (`move`, `raise`, `setActivated`) to the real backend surface,
which keeps `com.jde.wm` testable before any native code exists.

## Legacy

`src/com/jde/session` and `src/com/jde/winman` are the original X11 prototype and
are not part of the compositor build. The X11 approach cannot manage windows
under Wayland.
