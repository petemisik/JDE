package com.jde.wm;

/**
 * Observes changes made by the {@link WindowManager}. The compositor uses these
 * hooks to push state onto the native backend and to repaint shell chrome
 * (taskbar, window list, ...).
 */
public interface WindowManagerListener {

    default void onToplevelAdded(Toplevel toplevel) {
    }

    default void onToplevelRemoved(Toplevel toplevel) {
    }

    default void onGeometryChanged(Toplevel toplevel) {
    }

    /** @param focused the newly focused window, or {@code null} if none. */
    default void onFocusChanged(Toplevel focused) {
    }

    default void onZOrderChanged() {
    }
}
