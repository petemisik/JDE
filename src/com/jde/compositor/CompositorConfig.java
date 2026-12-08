package com.jde.compositor;

import com.jde.backend.BackendType;

/**
 * Immutable startup configuration.
 *
 * @param backend    output backend
 * @param socketName Wayland socket name, or {@code null} to auto-select
 * @param width      logical screen width used for the initial work area
 * @param height     logical screen height used for the initial work area
 */
public record CompositorConfig(BackendType backend, String socketName, int width, int height) {

    public CompositorConfig {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("screen size must be positive, got " + width + "x" + height);
        }
    }

    public static CompositorConfig defaults() {
        return new CompositorConfig(BackendType.HEADLESS, null, 1920, 1080);
    }
}
