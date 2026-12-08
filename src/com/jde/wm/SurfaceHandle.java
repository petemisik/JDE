package com.jde.wm;

/**
 * Backend adapter for a single window surface.
 *
 * <p>The {@link WindowManager} owns policy (where a window goes, what is
 * focused, z-order). A {@code SurfaceHandle} is the small, backend-specific
 * object that actually applies those decisions. Keeping this as an interface
 * means the window manager can be built and tested long before the compositor
 * backend exists.
 *
 * <p>When the wlroots backend lands, its implementation will:
 * <ul>
 *   <li>{@link #setGeometry} - move/resize the window's {@code wlr_scene_node};</li>
 *   <li>{@link #raise} - re-order the scene node within its parent;</li>
 *   <li>{@link #setActivated} - tell the client via {@code xdg_toplevel.set_activated}.</li>
 * </ul>
 */
public interface SurfaceHandle {

    /** Apply a new position and size. {@code width}/{@code height} are client-area size. */
    void setGeometry(int x, int y, int width, int height);

    /** Bring the surface to the top of the z-order. */
    void raise();

    /** Mark the surface as focused (or not) so the client can repaint its decorations. */
    void setActivated(boolean activated);

    /** Ask the client to close itself (xdg_toplevel.close). Optional. */
    default void requestClose() {
        // no-op by default
    }
}
