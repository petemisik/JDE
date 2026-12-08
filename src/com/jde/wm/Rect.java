package com.jde.wm;

/**
 * Integer rectangle in compositor (logical) coordinates.
 *
 * <p>This is the unit the window manager thinks in. Backends translate it to
 * whatever their surfaces expect (wlr_scene node position, output pixels, a
 * test fake, ...).
 */
public record Rect(int x, int y, int width, int height) {

    public Rect {
        if (width < 0 || height < 0) {
            throw new IllegalArgumentException(
                "width/height must be >= 0, got " + width + "x" + height);
        }
    }

    public int right() {
        return x + width;
    }

    public int bottom() {
        return y + height;
    }

    public boolean contains(int px, int py) {
        return px >= x && py >= y && px < right() && py < bottom();
    }

    public Rect withPosition(int newX, int newY) {
        return new Rect(newX, newY, width, height);
    }

    public Rect withSize(int newWidth, int newHeight) {
        return new Rect(x, y, newWidth, newHeight);
    }

    /**
     * Move this rectangle so it sits inside {@code bounds}, keeping its size.
     * If it is larger than the bounds it is pinned to the top-left corner rather
     * than being resized.
     */
    public Rect clampInside(Rect bounds) {
        int maxX = bounds.right() - width;
        int maxY = bounds.bottom() - height;
        int newX = Math.max(bounds.x(), Math.min(x, maxX));
        int newY = Math.max(bounds.y(), Math.min(y, maxY));
        return new Rect(newX, newY, width, height);
    }

    @Override
    public String toString() {
        return width + "x" + height + "+" + x + "+" + y;
    }
}
