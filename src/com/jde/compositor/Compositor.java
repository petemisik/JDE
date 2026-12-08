package com.jde.compositor;

import com.jde.backend.Backend;
import com.jde.backend.HeadlessBackend;
import com.jde.backend.WlrootsBackend;
import com.jde.shell.DesktopShell;
import com.jde.wayland.WaylandServer;
import com.jde.wm.Rect;
import com.jde.wm.WindowManager;

/**
 * Wires the pieces together: a {@link WaylandServer} (display + event loop), a
 * {@link Backend} (outputs/input), a {@link WindowManager} (policy) and the
 * {@link DesktopShell} (chrome).
 *
 * <p>JDE is the compositor here: it owns the display, rather than attaching to
 * someone else's.
 */
public final class Compositor implements AutoCloseable {

    private final WaylandServer server;
    private final Backend backend;
    private final WindowManager windowManager;
    private final DesktopShell shell;

    private boolean closed;

    public Compositor(CompositorConfig config) {
        this.server = new WaylandServer(config.socketName());
        this.backend = switch (config.backend()) {
            case HEADLESS -> new HeadlessBackend();
            case NESTED -> new WlrootsBackend(WlrootsBackend.Kind.NESTED);
            case DRM -> new WlrootsBackend(WlrootsBackend.Kind.DRM);
        };

        this.windowManager = new WindowManager();
        this.windowManager.setWorkarea(new Rect(0, 0, config.width(), config.height()));
        this.shell = new DesktopShell(windowManager);
    }

    public WindowManager windowManager() {
        return windowManager;
    }

    public WaylandServer server() {
        return server;
    }

    /** Start the backend and serve clients until stopped (Ctrl+C / SIGTERM). */
    public void run() {
        Thread shutdownHook = new Thread(this::safeTerminate, "jde-terminate");
        Runtime.getRuntime().addShutdownHook(shutdownHook);

        try {
            backend.start(server);
            shell.start();

            System.out.println("[compositor] backend   : " + backend.name());
            System.out.println("[compositor] workspace : " + windowManager.workarea());
            System.out.println("[compositor] ready     : WAYLAND_DISPLAY=" + server.socketName());
            System.out.println("[compositor] stop with Ctrl+C");

            server.run();
        } finally {
            shell.stop();
            try {
                Runtime.getRuntime().removeShutdownHook(shutdownHook);
            } catch (IllegalStateException ignored) {
                // JVM is already shutting down
            }
            System.out.println("[compositor] event loop stopped");
        }
    }

    private void safeTerminate() {
        try {
            server.terminate();
        } catch (RuntimeException e) {
            System.err.println("[compositor] terminate during shutdown failed: " + e.getMessage());
        }
    }

    @Override
    public synchronized void close() {
        if (closed) {
            return;
        }
        closed = true;
        backend.close();
        server.close();
    }
}
