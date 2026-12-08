package com.jde.backend;

import com.jde.wayland.WaylandServer;

/**
 * wlroots-backed outputs and input. This is the real compositor backend and the
 * next milestone in {@code docs/ROADMAP.md}.
 *
 * <p>It is deliberately not implemented yet: binding wlroots correctly means
 * generating FFM stubs from the exact headers installed on the target (ABI and
 * struct offsets change between wlroots releases). Rather than hard-code
 * offsets that would silently corrupt memory, this class fails fast with the
 * setup instructions.
 *
 * <p>When the bindings exist, {@link #start(WaylandServer)} will:
 * <ol>
 *   <li>{@code wlr_backend_autocreate(server.eventLoop())};</li>
 *   <li>{@code wlr_renderer_autocreate(backend)};</li>
 *   <li>{@code wlr_output_layout_create()};</li>
 *   <li>{@code wlr_scene_create()} + attach the output layout;</li>
 *   <li>{@code wlr_xdg_shell_create(display, 3)} and forward new toplevels to
 *       the {@code WindowManager};</li>
 *   <li>{@code wlr_seat_create(display, "seat0")} and
 *       {@code wlr_cursor_create()} for input;</li>
 *   <li>{@code wlr_backend_start(backend)}.</li>
 * </ol>
 */
public final class WlrootsBackend implements Backend {

    public enum Kind {
        NESTED,
        DRM
    }

    private final Kind kind;

    public WlrootsBackend(Kind kind) {
        this.kind = kind;
    }

    @Override
    public String name() {
        return "wlroots-" + kind.name().toLowerCase(java.util.Locale.ROOT);
    }

    @Override
    public void start(WaylandServer server) {
        throw new UnsupportedOperationException("""
            The wlroots backend is not bound yet.

            This build can run the headless lifecycle only:
                scripts/run.sh --backend=headless

            To build the real backend:
              1. sudo apt install libwlroots-0.19-dev libwayland-dev \\
                                libxkbcommon-dev libinput-dev libdrm-dev libgbm-dev \\
                                libegl-dev libseat-dev
                 (the wlroots package name is versioned; check with
                  apt-cache search wlroots)
              2. Generate FFM bindings from the installed wlroots headers:
                     scripts/generate-bindings.sh
              3. Implement WlrootsBackend against the generated bindings.
            """);
    }
}
