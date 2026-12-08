package com.jde.wayland;

import java.lang.foreign.MemorySegment;
import java.util.Objects;

/**
 * Owns a {@code wl_display}: creates the server socket, runs the event loop, and
 * tears the display down. This is the foundation every backend builds on.
 *
 * <p>The display currently advertises no globals (no {@code wl_compositor},
 * {@code wl_seat}, {@code xdg_wm_base}, ...) - those arrive with the wlroots
 * backend. What works today is the lifecycle: a real Wayland socket is created,
 * clients can connect, and the loop can be terminated cleanly.
 */
public final class WaylandServer implements AutoCloseable {

    private final WaylandNative nativeLibrary;
    private final MemorySegment display;
    private final String socketName;

    private boolean closed;

    /** Create a display and let Wayland pick the next free socket name (wayland-0, -1, ...). */
    public WaylandServer() {
        this(null);
    }

    /**
     * @param requestedSocket socket name such as {@code jde-wayland-0}, or
     *                        {@code null}/blank to auto-select one
     */
    public WaylandServer(String requestedSocket) {
        this.nativeLibrary = new WaylandNative();

        MemorySegment created = nativeLibrary.createDisplay();
        if (created.equals(MemorySegment.NULL)) {
            throw new WaylandException("wl_display_create returned NULL");
        }

        String resolved;
        try {
            if (requestedSocket == null || requestedSocket.isBlank()) {
                resolved = nativeLibrary.addSocketAuto(created);
                if (resolved == null) {
                    throw new WaylandException(
                        "Could not create a Wayland socket. Is XDG_RUNTIME_DIR set "
                        + "and owned by you? (currently: " + System.getenv("XDG_RUNTIME_DIR") + ")");
                }
            } else {
                nativeLibrary.addSocket(created, requestedSocket);
                resolved = requestedSocket;
            }
        } catch (RuntimeException e) {
            nativeLibrary.destroyDisplay(created);
            throw e;
        }

        this.display = created;
        this.socketName = resolved;
    }

    /** The raw {@code struct wl_display *}. Backends pass this to native code. */
    public MemorySegment handle() {
        return display;
    }

    /** The raw {@code struct wl_event_loop *} owned by the display. */
    public MemorySegment eventLoop() {
        return nativeLibrary.eventLoop(display);
    }

    /** File descriptor for the Wayland event loop; useful for integrating a backend loop. */
    public int eventLoopFd() {
        return nativeLibrary.eventLoopFd(eventLoop());
    }

    /** Socket name clients use in {@code WAYLAND_DISPLAY} (e.g. {@code wayland-0}). */
    public String socketName() {
        return socketName;
    }

    /** Block and serve clients until {@link #terminate()} is called. */
    public void run() {
        nativeLibrary.run(display);
    }

    /** Ask a running {@link #run()} to return. Safe to call from another thread. */
    public void terminate() {
        nativeLibrary.terminate(display);
    }

    public void flushClients() {
        nativeLibrary.flushClients(display);
    }

    @Override
    public synchronized void close() {
        if (closed) {
            return;
        }
        closed = true;
        Objects.requireNonNull(display, "display");
        nativeLibrary.destroyClients(display);
        nativeLibrary.destroyDisplay(display);
    }
}
