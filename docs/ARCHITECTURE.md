# JDE architecture

JDE is a **Wayland compositor**. It owns the display instead of attaching to an
existing one. That is the only way for JDE to manage other applications'
windows: under Wayland there is no separate window-manager process and no global
window list, so window-management policy has to live inside the compositor.

## Layers

```
+---------------------------------------------------------------+
|                         JDE (this repo)                        |
|                                                               |
|  com.jde.compositor   lifecycle / CLI / wiring                 |
|  com.jde.wm           policy: focus, z-order, move/resize      |
|  com.jde.shell        wallpaper, panel, launcher (later)       |
|  com.jde.backend      outputs + input (headless, wlroots)      |
|  com.jde.wayland      wl_display + event loop (FFM)            |
+------------------------------+--------------------------------+
                               | FFM (java.lang.foreign)
                               v
+---------------------------------------------------------------+
| libwayland-server + wlroots (nested or DRM/KMS) + libinput     |
+---------------------------------------------------------------+
                               |
                               v
+---------------------------------------------------------------+
| clients: foot, gtk4-demo, mpv, ... (Wayland), XWayland (later) |
+---------------------------------------------------------------+
```

## Modules

| Package | Responsibility | Knows about Wayland? |
|---|---|---|
| `com.jde.compositor` | startup, CLI, doctor, lifecycle | only `WaylandServer` |
| `com.jde.wm` | window model, focus, z-order, geometry, layout | no |
| `com.jde.shell` | desktop chrome / wallpaper | no (for now) |
| `com.jde.backend` | outputs, input, renderer | through the backend |
| `com.jde.wayland` | `wl_display`, socket, event loop | yes |

The important boundary is **`com.jde.wm`**: it has no Wayland types in it at all.
That is what lets the window manager be built and tested today, and lets a
wlroots-backed or even X11-backed implementation drive the same policy later.

## The backend seam

The window manager never touches a `wl_surface`. It applies decisions through
`SurfaceHandle`:

```java
public interface SurfaceHandle {
    void setGeometry(int x, int y, int width, int height);
    void raise();
    void setActivated(boolean activated);
    default void requestClose() {}
}
```

Once the wlroots backend exists, the flow is:

```
wlr_xdg_shell.events.new_toplevel
        |
        v
  create wlr_scene_xdg_surface
        |
        v
  SurfaceHandle impl  <---- scene node / scene tree
        ^
        |  setGeometry / raise / setActivated
        |
  WindowManager.addToplevel(...)
  WindowManager.move(id, x, y)
  WindowManager.focus(id)
```

Pointer drag becomes: on button press over a toplevel, record cursor offset; on
motion call `wm.move(id, x, y)`; on release end the implicit grab. The scene node
follows because the `SurfaceHandle` applies it.

## Lifecycle

1. `JdeCompositor` parses options.
2. `Compositor` creates a `WaylandServer` (a real `wl_display` + socket + event
   loop).
3. A `Backend` attaches to that display and produces outputs/input.
4. `DesktopShell` observes the `WindowManager`.
5. `server.run()` blocks, serving clients, until Ctrl+C / SIGTERM calls
   `wl_display_terminate`.

## Why the shell is not Swing

Mainline JDK (the installed 25 here) still renders Java2D/Swing through X11
(`libawt_xawt.so` only). There is no Wayland AWT backend in this runtime. So the
JDE shell cannot be a normal `JFrame` on native Wayland. The plan is:

- draw shell chrome with Java2D into an off-screen `BufferedImage`;
- copy the pixels into a `wl_shm` buffer (FFM `mmap`);
- attach it as a `wl_buffer` on the layer surface.

That keeps the UI in Java while speaking native Wayland. See
`docs/ROADMAP.md`, phase 6.

## Legacy code

`src/com/jde/session` and `src/com/jde/winman` are the original X11 prototype.
They are **not part of the compositor build**. `JWinMan` in particular cannot
work under Wayland: clients cannot enumerate each other's windows.
