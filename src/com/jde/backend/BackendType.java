package com.jde.backend;

/** Selects how the compositor gets its outputs. */
public enum BackendType {

    /** No output; lifecycle/dev only. */
    HEADLESS,

    /** Run as a window inside an existing Wayland session (development). */
    NESTED,

    /** Take over DRM/KMS directly (production). */
    DRM;

    public static BackendType parse(String value) {
        return switch (value.toLowerCase(java.util.Locale.ROOT)) {
            case "headless" -> HEADLESS;
            case "nested" -> NESTED;
            case "drm" -> DRM;
            default -> throw new IllegalArgumentException(
                "Unknown backend '" + value + "' (expected headless, nested or drm)");
        };
    }
}
