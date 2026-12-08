package com.jde.wm;

/**
 * Classic overlapping-window placement: new windows cascade from the top-left of
 * the work area, existing windows keep their position, and {@link #arrange}
 * pulls stray windows back on screen.
 */
public final class FloatingLayout implements Layout {

    private static final int CASCADE_STEP = 32;
    private static final int CASCADE_WRAP = 8;
    private static final int DEFAULT_WIDTH = 800;
    private static final int DEFAULT_HEIGHT = 600;
    private static final int MIN_WIDTH = 320;
    private static final int MIN_HEIGHT = 240;

    @Override
    public String name() {
        return "floating";
    }

    @Override
    public void onToplevelAdded(WindowManager manager, Toplevel toplevel, int index) {
        Rect workarea = manager.workarea();
        Rect requested = toplevel.geometry();

        int width = requested.width() > 0
            ? requested.width()
            : Math.max(MIN_WIDTH, Math.min(DEFAULT_WIDTH, workarea.width() / 2));
        int height = requested.height() > 0
            ? requested.height()
            : Math.max(MIN_HEIGHT, Math.min(DEFAULT_HEIGHT, workarea.height() / 2));

        int offset = (index % CASCADE_WRAP) * CASCADE_STEP;
        int x = workarea.x() + Math.min(offset, Math.max(0, workarea.width() - width));
        int y = workarea.y() + Math.min(offset, Math.max(0, workarea.height() - height));

        manager.applyGeometry(toplevel, new Rect(x, y, width, height));
    }

    @Override
    public void arrange(WindowManager manager) {
        Rect workarea = manager.workarea();
        for (Toplevel toplevel : manager.toplevels()) {
            manager.applyGeometry(toplevel, toplevel.geometry().clampInside(workarea));
        }
    }
}
