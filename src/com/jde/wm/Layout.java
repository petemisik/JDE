package com.jde.wm;

/**
 * Placement policy. The default is {@link FloatingLayout}; a tiling layout can be
 * added later without touching {@link WindowManager}.
 */
public interface Layout {

    String name();

    /**
     * Called after a new toplevel has been inserted but before it is announced to
     * listeners. The layout may call {@link WindowManager#applyGeometry} to place
     * it, or leave it where the client asked to be.
     *
     * @param index insertion index (0-based) in the window list
     */
    void onToplevelAdded(WindowManager manager, Toplevel toplevel, int index);

    /** Recompute the geometry of every managed toplevel. */
    void arrange(WindowManager manager);
}
