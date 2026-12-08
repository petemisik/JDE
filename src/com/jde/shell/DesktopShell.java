package com.jde.shell;

import com.jde.wm.Toplevel;
import com.jde.wm.WindowManager;
import com.jde.wm.WindowManagerListener;

/**
 * The visible desktop layer: wallpaper, panels, launcher, window list.
 *
 * <p>Right now it is a thin observer that logs window-manager activity so the
 * lifecycle is easy to follow while the backend is being built. Later it will
 * paint into a {@code wl_shm} buffer (or a scene tree) and own the panel /
 * launcher UI.
 */
public final class DesktopShell {

    private final WindowManager windowManager;

    private final WindowManagerListener listener = new WindowManagerListener() {
        @Override
        public void onToplevelAdded(Toplevel toplevel) {
            System.out.println("[shell] window opened: " + toplevel);
        }

        @Override
        public void onToplevelRemoved(Toplevel toplevel) {
            System.out.println("[shell] window closed: " + toplevel);
        }

        @Override
        public void onFocusChanged(Toplevel focused) {
            System.out.println("[shell] focus: " + (focused == null ? "(none)" : focused.title()));
        }
    };

    public DesktopShell(WindowManager windowManager) {
        this.windowManager = windowManager;
    }

    public void start() {
        windowManager.addListener(listener);
        System.out.println("[shell] desktop shell attached (work area " + windowManager.workarea() + ")");
    }

    public void stop() {
        windowManager.removeListener(listener);
    }
}
