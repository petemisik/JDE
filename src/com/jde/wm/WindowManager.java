package com.jde.wm;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Backend-agnostic window management policy.
 *
 * <p>This is the part of JDE that is independent of X11 and Wayland. It owns:
 * <ul>
 *   <li>the set of mapped toplevels;</li>
 *   <li>z-order (index 0 is bottom, last is top);</li>
 *   <li>focus;</li>
 *   <li>geometry, applied through each window's {@link SurfaceHandle};</li>
 *   <li>a pluggable {@link Layout}.</li>
 * </ul>
 *
 * <p>Once the wlroots backend exists it becomes very thin: {@code new_toplevel}
 * calls {@link #addToplevel}, pointer drags on a window call {@link #move}, and
 * focus/key events call {@link #focus}. Nothing here needs to know about
 * {@code wl_surface} or {@code xdg_toplevel}.
 */
public final class WindowManager {

    private final Map<Long, Toplevel> byId = new LinkedHashMap<>();
    private final List<Toplevel> zOrder = new ArrayList<>();
    private final List<WindowManagerListener> listeners = new CopyOnWriteArrayList<>();
    private final AtomicLong nextId = new AtomicLong(1);

    private Rect workarea = new Rect(0, 0, 1920, 1080);
    private Layout layout = new FloatingLayout();
    private long focusedId = -1;

    // ------------------------------------------------------------------
    // Lifecycle
    // ------------------------------------------------------------------

    /**
     * Register a new, already-mapped window. It is inserted at the top of the
     * z-order, placed by the current layout, and given focus.
     *
     * @param surface  backend adapter for the real surface
     * @param geometry client-requested geometry; a width/height of 0 means
     *                 "let the layout decide"
     */
    public Toplevel addToplevel(SurfaceHandle surface, Rect geometry) {
        return addToplevel(surface, geometry, "", "");
    }

    public Toplevel addToplevel(SurfaceHandle surface, Rect geometry, String title, String appId) {
        Objects.requireNonNull(surface, "surface");
        Objects.requireNonNull(geometry, "geometry");

        long id = nextId.getAndIncrement();
        Toplevel toplevel = new Toplevel(id, surface, geometry);
        toplevel.setTitle(title);
        toplevel.setAppId(appId);
        toplevel.mapped(true);

        byId.put(id, toplevel);
        zOrder.add(toplevel);

        layout.onToplevelAdded(this, toplevel, byId.size() - 1);
        fireAdded(toplevel);
        focus(id);
        return toplevel;
    }

    /** Unmap and forget a window. Focus falls to the topmost remaining window. */
    public void removeToplevel(long id) {
        Toplevel removed = byId.remove(id);
        if (removed == null) {
            return;
        }
        removed.mapped(false);
        zOrder.remove(removed);

        if (focusedId == id) {
            focusedId = -1;
            focusTopmost();
        }
        fireRemoved(removed);
    }

    public void clear() {
        for (Toplevel toplevel : List.copyOf(zOrder)) {
            removeToplevel(toplevel.id());
        }
    }

    // ------------------------------------------------------------------
    // Focus and z-order
    // ------------------------------------------------------------------

    public void focus(long id) {
        Toplevel toplevel = byId.get(id);
        if (toplevel == null || focusedId == id) {
            return;
        }
        focusedId = id;
        updateActivation();
        fireFocus(toplevel);
    }

    public void focusNext() {
        cycle(+1);
    }

    public void focusPrev() {
        cycle(-1);
    }

    private void cycle(int direction) {
        if (zOrder.isEmpty()) {
            return;
        }
        int index = -1;
        for (int i = 0; i < zOrder.size(); i++) {
            if (zOrder.get(i).id() == focusedId) {
                index = i;
                break;
            }
        }
        int next = (index + direction + zOrder.size()) % zOrder.size();
        focus(zOrder.get(next).id());
    }

    private void focusTopmost() {
        if (zOrder.isEmpty()) {
            fireFocus(null);
            return;
        }
        focus(zOrder.get(zOrder.size() - 1).id());
    }

    /** Bring a window to the top without changing focus. */
    public void raise(long id) {
        Toplevel toplevel = byId.get(id);
        if (toplevel == null || !zOrder.isEmpty() && zOrder.get(zOrder.size() - 1) == toplevel) {
            return;
        }
        zOrder.remove(toplevel);
        zOrder.add(toplevel);
        toplevel.surface().raise();
        fireZOrder();
    }

    /** Focus and raise together - the usual result of clicking a window. */
    public void activate(long id) {
        focus(id);
        raise(id);
    }

    // ------------------------------------------------------------------
    // Geometry
    // ------------------------------------------------------------------

    public void move(long id, int x, int y) {
        Toplevel toplevel = byId.get(id);
        if (toplevel == null) {
            return;
        }
        applyGeometry(toplevel, toplevel.geometry().withPosition(x, y));
    }

    public void resize(long id, int width, int height) {
        Toplevel toplevel = byId.get(id);
        if (toplevel == null) {
            return;
        }
        applyGeometry(toplevel, toplevel.geometry().withSize(width, height));
    }

    public void configure(long id, Rect geometry) {
        Toplevel toplevel = byId.get(id);
        if (toplevel != null) {
            applyGeometry(toplevel, geometry);
        }
    }

    /**
     * Low-level geometry setter used by layouts. It intentionally does not call
     * back into the layout (no recursion); it just records and applies.
     */
    public void applyGeometry(Toplevel toplevel, Rect geometry) {
        Objects.requireNonNull(toplevel, "toplevel");
        Objects.requireNonNull(geometry, "geometry");
        toplevel.geometry(geometry);
        toplevel.surface().setGeometry(geometry.x(), geometry.y(), geometry.width(), geometry.height());
        fireGeometry(toplevel);
    }

    // ------------------------------------------------------------------
    // Configuration and queries
    // ------------------------------------------------------------------

    public Rect workarea() {
        return workarea;
    }

    /** Set the usable area (output minus panels/docks), then re-arrange. */
    public void setWorkarea(Rect workarea) {
        Objects.requireNonNull(workarea, "workarea");
        this.workarea = workarea;
        arrange();
    }

    public Layout layout() {
        return layout;
    }

    public void setLayout(Layout layout) {
        this.layout = Objects.requireNonNull(layout, "layout");
        arrange();
    }

    public void arrange() {
        layout.arrange(this);
    }

    /** Snapshot, bottom-to-top. */
    public List<Toplevel> toplevels() {
        return List.copyOf(zOrder);
    }

    public Optional<Toplevel> get(long id) {
        return Optional.ofNullable(byId.get(id));
    }

    public Optional<Toplevel> focused() {
        return Optional.ofNullable(byId.get(focusedId));
    }

    public int size() {
        return zOrder.size();
    }

    // ------------------------------------------------------------------
    // Listeners
    // ------------------------------------------------------------------

    public void addListener(WindowManagerListener listener) {
        listeners.add(Objects.requireNonNull(listener, "listener"));
    }

    public void removeListener(WindowManagerListener listener) {
        listeners.remove(listener);
    }

    private void updateActivation() {
        for (Toplevel toplevel : zOrder) {
            toplevel.surface().setActivated(toplevel.id() == focusedId);
        }
    }

    private void fireAdded(Toplevel t) {
        listeners.forEach(l -> l.onToplevelAdded(t));
    }

    private void fireRemoved(Toplevel t) {
        listeners.forEach(l -> l.onToplevelRemoved(t));
    }

    private void fireGeometry(Toplevel t) {
        listeners.forEach(l -> l.onGeometryChanged(t));
    }

    private void fireFocus(Toplevel t) {
        listeners.forEach(l -> l.onFocusChanged(t));
    }

    private void fireZOrder() {
        listeners.forEach(l -> l.onZOrderChanged());
    }
}
