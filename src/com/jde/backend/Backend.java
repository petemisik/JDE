package com.jde.backend;

import com.jde.wayland.WaylandServer;

/**
 * A backend gives the compositor its outputs, input devices and renderer.
 *
 * <p>It is attached to an already-created {@link WaylandServer}, because the
 * {@code wl_display}/event loop is shared by every backend.
 */
public interface Backend extends AutoCloseable {

    String name();

    /** Attach to the display and start producing output/input. */
    void start(WaylandServer server);

    @Override
    default void close() {
    }
}
