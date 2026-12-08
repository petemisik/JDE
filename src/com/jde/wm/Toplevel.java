package com.jde.wm;

/**
 * A single managed window.
 *
 * <p>Policy state (geometry, focus, z-order) lives in {@link WindowManager}. This
 * object carries the per-window data plus the backend {@link SurfaceHandle} used
 * to apply decisions to the real surface.
 */
public final class Toplevel {

    private final long id;
    private final SurfaceHandle surface;

    private Rect geometry;
    private String title = "";
    private String appId = "";

    private boolean mapped;
    private boolean maximized;
    private boolean fullscreen;

    Toplevel(long id, SurfaceHandle surface, Rect geometry) {
        this.id = id;
        this.surface = surface;
        this.geometry = geometry;
    }

    public long id() {
        return id;
    }

    public SurfaceHandle surface() {
        return surface;
    }

    public Rect geometry() {
        return geometry;
    }

    public String title() {
        return title;
    }

    public String appId() {
        return appId;
    }

    public boolean isMapped() {
        return mapped;
    }

    public boolean isMaximized() {
        return maximized;
    }

    public boolean isFullscreen() {
        return fullscreen;
    }

    /** Metadata setters are public so a backend can populate them on map. */
    public void setTitle(String title) {
        this.title = title == null ? "" : title;
    }

    public void setAppId(String appId) {
        this.appId = appId == null ? "" : appId;
    }

    public void setMaximized(boolean maximized) {
        this.maximized = maximized;
    }

    public void setFullscreen(boolean fullscreen) {
        this.fullscreen = fullscreen;
    }

    // ---- used by WindowManager (same package) ----

    void geometry(Rect geometry) {
        this.geometry = geometry;
    }

    void mapped(boolean mapped) {
        this.mapped = mapped;
    }

    @Override
    public String toString() {
        String label = !title.isEmpty() ? title : !appId.isEmpty() ? appId : "window#" + id;
        return label + " [" + geometry + "]";
    }
}
