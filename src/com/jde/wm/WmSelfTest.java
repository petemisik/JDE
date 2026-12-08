package com.jde.wm;

import java.util.ArrayList;
import java.util.List;

/**
 * Dependency-free self-test for the window manager model. Run with:
 *
 * <pre>  java --enable-native-access=ALL-UNNAMED -cp out/classes com.jde.wm.WmSelfTest</pre>
 *
 * or via {@code scripts/run.sh --self-test}. It exercises focus, move, resize,
 * raise and work-area clamping without needing a compositor or native libraries.
 */
public final class WmSelfTest {

    private static int checks;
    private static final List<String> failures = new ArrayList<>();

    private WmSelfTest() {
    }

    public static void main(String[] args) {
        boolean ok = run();
        System.exit(ok ? 0 : 1);
    }

    public static boolean run() {
        checks = 0;
        failures.clear();

        addsFocusesAndOrdersWindows();
        movesAndResizes();
        raiseChangesZOrder();
        focusCycles();
        removeRefocuses();
        workareaClamps();

        System.out.println();
        if (failures.isEmpty()) {
            System.out.println("WM self-test: PASS (" + checks + " checks)");
            return true;
        }
        System.out.println("WM self-test: FAIL (" + failures.size() + " of " + checks + " checks)");
        failures.forEach(f -> System.out.println("  - " + f));
        return false;
    }

    private static void addsFocusesAndOrdersWindows() {
        WindowManager wm = new WindowManager();
        FakeSurface a = new FakeSurface();
        FakeSurface b = new FakeSurface();

        Toplevel wa = wm.addToplevel(a, new Rect(0, 0, 400, 300), "A", "app.a");
        Toplevel wb = wm.addToplevel(b, new Rect(0, 0, 400, 300), "B", "app.b");

        check(wm.size() == 2, "two windows are managed");
        check(wm.toplevels().get(0) == wa && wm.toplevels().get(1) == wb, "insertion order is preserved");
        check(wm.focused().orElse(null) == wb, "newest window is focused");
        check(wb.isMapped(), "new window is mapped");
        check("A".equals(wa.title()) && "app.b".equals(wb.appId()), "title/appId recorded");
        check(a.activated == 0 && b.activated == 1, "only the focused surface is activated");
    }

    private static void movesAndResizes() {
        WindowManager wm = new WindowManager();
        FakeSurface surface = new FakeSurface();
        Toplevel t = wm.addToplevel(surface, new Rect(0, 0, 640, 480));

        wm.move(t.id(), 120, 90);
        check(t.geometry().equals(new Rect(120, 90, 640, 480)), "move updates model geometry");
        check(surface.hasGeometry(120, 90, 640, 480), "move reaches the surface handle");

        wm.resize(t.id(), 1024, 768);
        check(t.geometry().equals(new Rect(120, 90, 1024, 768)), "resize updates model geometry");
        check(surface.hasGeometry(120, 90, 1024, 768), "resize reaches the surface handle");
    }

    private static void raiseChangesZOrder() {
        WindowManager wm = new WindowManager();
        FakeSurface a = new FakeSurface();
        FakeSurface b = new FakeSurface();
        Toplevel wa = wm.addToplevel(a, new Rect(0, 0, 200, 200));
        Toplevel wb = wm.addToplevel(b, new Rect(0, 0, 200, 200));

        check(wm.toplevels().get(1) == wb, "last added sits on top");
        wm.raise(wa.id());
        check(wm.toplevels().get(1) == wa, "raise moves window to top");
        check(a.raises == 1, "raise reaches the surface handle");
    }

    private static void focusCycles() {
        WindowManager wm = new WindowManager();
        Toplevel a = wm.addToplevel(new FakeSurface(), new Rect(0, 0, 200, 200));
        Toplevel b = wm.addToplevel(new FakeSurface(), new Rect(0, 0, 200, 200));
        Toplevel c = wm.addToplevel(new FakeSurface(), new Rect(0, 0, 200, 200));

        check(wm.focused().orElseThrow().id() == c.id(), "focus starts on top of stack");
        wm.focusPrev();
        check(wm.focused().orElseThrow().id() == b.id(), "focusPrev moves down one");
        wm.focusPrev();
        check(wm.focused().orElseThrow().id() == a.id(), "focusPrev moves down again");
        wm.focusPrev();
        check(wm.focused().orElseThrow().id() == c.id(), "focusPrev wraps to top");
        wm.focusNext();
        check(wm.focused().orElseThrow().id() == a.id(), "focusNext wraps to bottom");
    }

    private static void removeRefocuses() {
        WindowManager wm = new WindowManager();
        Toplevel a = wm.addToplevel(new FakeSurface(), new Rect(0, 0, 200, 200));
        Toplevel b = wm.addToplevel(new FakeSurface(), new Rect(0, 0, 200, 200));

        wm.removeToplevel(b.id());
        check(wm.size() == 1, "remove drops the window");
        check(wm.focused().orElseThrow().id() == a.id(), "focus falls to remaining window");
        check(!b.isMapped(), "removed window is unmapped");

        wm.removeToplevel(a.id());
        check(wm.size() == 0, "all windows removed");
        check(wm.focused().isEmpty(), "no focus when empty");
    }

    private static void workareaClamps() {
        WindowManager wm = new WindowManager();
        FakeSurface surface = new FakeSurface();
        Toplevel t = wm.addToplevel(surface, new Rect(0, 0, 400, 300));

        wm.setWorkarea(new Rect(0, 0, 1280, 720));
        wm.move(t.id(), 5000, 5000);
        wm.arrange();
        check(t.geometry().equals(new Rect(880, 420, 400, 300)), "arrange clamps stray window into work area");
    }

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) {
            failures.add(message);
        }
    }

    /** Records what the manager asked the backend to do. */
    private static final class FakeSurface implements SurfaceHandle {
        int lastX = Integer.MIN_VALUE;
        int lastY = Integer.MIN_VALUE;
        int lastWidth = -1;
        int lastHeight = -1;
        int raises;
        int activated;

        boolean hasGeometry(int x, int y, int width, int height) {
            return lastX == x && lastY == y && lastWidth == width && lastHeight == height;
        }

        @Override
        public void setGeometry(int x, int y, int width, int height) {
            lastX = x;
            lastY = y;
            lastWidth = width;
            lastHeight = height;
        }

        @Override
        public void raise() {
            raises++;
        }

        @Override
        public void setActivated(boolean isActivated) {
            activated = isActivated ? 1 : 0;
        }
    }
}
