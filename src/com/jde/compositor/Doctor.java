package com.jde.compositor;

import java.lang.foreign.Arena;
import java.lang.foreign.SymbolLookup;
import java.util.List;

/**
 * Prints an environment / native-dependency report. This is the first thing to
 * run on a new machine:
 *
 * <pre>  scripts/run.sh --doctor</pre>
 */
final class Doctor {

    private record Library(String soname, String purpose, boolean requiredForHeadless) {
    }

    private static final List<Library> LIBRARIES = List.of(
        new Library("libwayland-server.so.0", "Wayland display server", true),
        new Library("libwlroots.so.0", "compositor backend (nested/DRM)", false),
        new Library("libxkbcommon.so.0", "keyboard keymaps", false),
        new Library("libinput.so.10", "input devices", false),
        new Library("libdrm.so.2", "KMS/DRM output", false),
        new Library("libgbm.so.1", "GPU buffers", false),
        new Library("libEGL.so.1", "GL/GLES rendering", false),
        new Library("libseat.so.1", "logind seat / DRM master", false)
    );

    private Doctor() {
    }

    static void printReport() {
        System.out.println("JDE compositor doctor");
        System.out.println("=====================");
        System.out.println("os              : " + System.getProperty("os.name") + " "
            + System.getProperty("os.arch"));
        System.out.println("java            : " + System.getProperty("java.version")
            + " (" + System.getProperty("java.vendor") + ")");
        System.out.println("java feature    : " + Runtime.version().feature());
        System.out.println();

        System.out.println("Environment");
        printEnv("XDG_SESSION_TYPE");
        printEnv("WAYLAND_DISPLAY");
        printEnv("DISPLAY");
        printEnv("XDG_RUNTIME_DIR");
        System.out.println();

        System.out.println("Native libraries");
        boolean headlessReady = true;
        for (Library library : LIBRARIES) {
            boolean found = canLoad(library.soname());
            String tag = found ? "ok     " : "missing";
            System.out.printf("  [%s] %-26s %s%n", tag, library.soname(), library.purpose());
            if (!found && library.requiredForHeadless()) {
                headlessReady = false;
            }
        }
        System.out.println();

        System.out.println("Recommended backend : " + recommendedBackend());
        System.out.println("Headless lifecycle  : " + (headlessReady ? "ready" : "not ready"));
        if (!headlessReady) {
            System.out.println();
            System.out.println("Install the minimum runtime with:");
            System.out.println("  sudo apt install libwayland-server0");
        }
        System.out.println();
        System.out.println("Note: libwayland-server is a runtime library. Development headers");
        System.out.println("are only needed if you generate FFM bindings yourself.");
    }

    private static String recommendedBackend() {
        if (System.getenv("WAYLAND_DISPLAY") != null && !System.getenv("WAYLAND_DISPLAY").isBlank()) {
            return "nested (already inside a Wayland session) - backend not implemented yet";
        }
        if (System.getenv("DISPLAY") != null && !System.getenv("DISPLAY").isBlank()) {
            return "nested (inside X11/XWayland) - backend not implemented yet";
        }
        if (canLoad("libwlroots.so.0")) {
            return "drm (wlroots available) - backend not implemented yet";
        }
        return "headless (default)";
    }

    private static void printEnv(String name) {
        String value = System.getenv(name);
        System.out.printf("  %-16s: %s%n", name, value == null || value.isBlank() ? "(unset)" : value);
    }

    private static boolean canLoad(String soname) {
        try (Arena arena = Arena.ofConfined()) {
            SymbolLookup.libraryLookup(soname, arena);
            return true;
        } catch (RuntimeException | Error e) {
            return false;
        }
    }
}
