# Roadmap

Phases are ordered so each one is runnable before the next starts.

## Phase 0 - foundation (done)

- [x] Repo layout, plain-`javac` build, executable jar, `--enable-native-access`
- [x] `WaylandServer`: `wl_display` create, socket, event loop, terminate, destroy
- [x] `Backend` seam + headless backend
- [x] Backend-agnostic `WindowManager` (focus, z-order, move, resize, raise)
- [x] `FloatingLayout` and work-area clamping
- [x] `--doctor` environment report
- [x] `--self-test` model tests (no native deps)

Verify:

```bash
scripts/run.sh --doctor
scripts/run.sh --self-test
```

## Phase 1 - bind wlroots

The real compositor backend. Bind a **pinned** wlroots version; struct layouts
and signal offsets change between releases, so do not hard-code them.

**Chosen approach: `jextract`** (pure Java FFM, no C shim).

- Install dev packages (the wlroots package is versioned on newer distros):
  `libwlroots-0.19-dev libwayland-dev libxkbcommon-dev
  libinput-dev libdrm-dev libgbm-dev libegl-dev libseat-dev`. Check the exact
  name with `apt-cache search wlroots`.
- Download the `jextract` build that matches your JDK from
  <https://jdk.java.net/jextract/> (it is not bundled with the JDK).
- Run:

  ```bash
  scripts/generate-bindings.sh
  scripts/build.sh
  ```

  The script finds `wlr/backend.h`, generates stubs into
  `src/generated/java/com/jde/wlroots`, and `scripts/build.sh` picks them up.
  Generated sources are gitignored and pinned to the installed wlroots version.

To reduce raw-memory exposure, wrap generated access in hand-written Java
(scene, seat, xdg-shell) so the rest of JDE never touches struct offsets.

A tiny C shim with a flat ABI remains a fallback if jextract's output for a
given wlroots release is problematic.

Minimum functions to bind first:

```
wlr_backend_autocreate(wl_event_loop)          // picks nested/DRM/headless
wlr_backend_start(backend)
wlr_renderer_autocreate(backend)
wlr_output_layout_create()
wlr_scene_create()
wlr_scene_attach_output_layout(scene, layout)
wlr_xdg_shell_create(display, version)
wlr_seat_create(display, "seat0")
wlr_cursor_create()
wlr_cursor_attach_output_layout(cursor, layout)
```

Signals to observe (`wl_signal_add` + `wl_listener`):

```
backend.events.new_output      -> configure + scene output
backend.events.new_input       -> keyboard/pointer
xdg_shell.events.new_toplevel  -> WindowManager.addToplevel
xdg_shell.events.new_popup     -> popup handling
```

Acceptance: `--backend=nested` opens a window inside the current session and
shows a client (e.g. `foot`).

## Phase 2 - xdg-shell bridge

- [ ] Implement `SurfaceHandle` over a `wlr_scene_xdg_surface`.
- [ ] On `new_toplevel`: create scene node, add to `WindowManager`.
- [ ] Forward `title` / `app_id` changes to `Toplevel.setTitle/setAppId`.
- [ ] Handle `request_move`, `request_resize`, `request_maximize`,
      `request_fullscreen`, `request_close`.
- [ ] On `destroy`: `WindowManager.removeToplevel`.

## Phase 3 - input, focus, keyboard

- [ ] Seat capabilities (pointer/keyboard) with `wlr_seat_set_capabilities`.
- [ ] Focus follows `WindowManager.focused()`; activate on click.
- [ ] Keyboard: `xkbcommon` keymap, modifiers, `wl_keyboard.keymap` for clients.
- [ ] Global bindings (e.g. `Super+Q` close, `Alt+Tab` focus cycle, `Esc` quit
      from the bare session).
- [ ] Cursor theme and pointer focus.

## Phase 4 - moving and resizing windows

This is the first visible "window manager" behaviour.

- [ ] Hit-test pointer against toplevels (scene graph hit test).
- [ ] Button press on a toplevel: `activate(id)`, begin interactive move.
- [ ] Motion: `WindowManager.move(id, cursorX - grabX, cursorY - grabY)`.
- [ ] Resize grab on edges/corners, with min/max size from xdg-shell.
- [ ] Keep windows usable: clamp titlebar into the work area on release.
- [ ] Optional: `Super`+drag anywhere to move.

Acceptance: overlapping windows can be dragged and stacked with the mouse.

## Phase 5 - decorations

- [ ] Choose server-side (`xdg-decoration`) or client-side (`libdecor`).
- [ ] Shadow/rounding in the scene tree (rounded corners, border, focus ring).
- [ ] Snap/tile hints and maximize animation (later).

## Phase 6 - shell rendering

- [ ] Java2D -> `BufferedImage` -> `wl_shm` buffer via FFM `mmap`.
- [ ] Wallpaper surface.
- [ ] Panel/launcher surface (top or bottom layer).
- [ ] Window list driven by `WindowManagerListener`.

## Phase 7 - DRM / session

- [ ] `libseat`/logind: DRM master and VT switching (wlroots handles this).
- [ ] Multi-output layout and hotplug.
- [ ] Fractional scaling (`wp_fractional_scale_v1`, `wp_viewporter`).
- [ ] Session `.desktop` file under `/usr/share/wayland-sessions/`.
- [ ] Launcher script exporting `XDG_SESSION_TYPE=wayland`, `WAYLAND_DISPLAY`,
      and Wayland hints for clients.

## Phase 8 - the long tail

Clipboard / drag-and-drop (`wl_data_device`), primary selection, idle inhibit,
session lock, screenshots (`wlr-screencopy` / `ext-image-copy-capture`),
presentation-time, text-input/IME, XWayland for legacy apps.

## Testing matrix

| Backend | How |
|---|---|
| headless | `WLR_BACKENDS=headless WLR_LIBINPUT_NO_DEVICES=1` + `wayvnc` |
| nested | run inside Sway/Weston/GNOME Wayland session |
| DRM | bare TTY, own the seat; test VT switch and multi-monitor |

Debugging tools: `WAYLAND_DEBUG=1`, `wayland-info`, `wev` (input), `wlr-randr`,
`weston-simple-shm`, `foot`, `gtk4-demo`, `mpv --vo=wayland`.
