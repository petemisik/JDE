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

    private record Library(
        String label,
        List<String> candidates,
        String purpose,
        boolean requiredForHeadless
    ) {
    }

    private static final List<Library> LIBRARIES = List.of(
        new Library("libwayland-server",
            List.of("libwayland-server.so.0", "libwayland-server.so"),
            "Wayland display server", true),
        new Library("libwlroots",
            List.of("libwlroots.so", "libwlroots-0.21.so", "libwlroots-0.20.so",
                "libwlroots-0.19.so", "libwlroots-0.18.so", "libwlroots.so.0"),
            "compositor backend (nested/DRM)", false),
        new Library("libxkbcommon",
            List.of("libxkbcommon.so.0", "libxkbcommon.so"),
            "keyboard keymaps", false),
        new Library("libinput",
            List.of("libinput.so.10", "libinput.so"),
            "input devices", false),
        new Library("libdrm",
            List.of("libdrm.so.2", "libdrm.so"),
            "KMS/DRM output", false),
        new Library("libgbm",
            List.of("libgbm.so.1", "libgbm.so"),
            "GPU buffers", false),
        new Library("libEGL",
            List.of("libEGL.so.1", "libEGL.so"),
            "GL/GLES rendering", false),
        new Library("libseat",
            List.of("libseat.so.1", "libseat.so"),
            "logind seat / DRM master", false)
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
        boolean wlrootsReady = false;
        for (Library library : LIBRARIES) {
            String resolved = firstLoadable(library.candidates());
            boolean found = resolved != null;
            String tag = found ? "ok     " : "missing";
            String shown = found && !resolved.equals(library.candidates().get(0))
                ? library.label() + " (" + resolved + ")"
                : library.label();
            System.out.printf("  [%s] %-38s %s%n", tag, shown, library.purpose());
            if (!found && library.requiredForHeadless()) {
                headlessReady = false;
            }
            if (library.label().equals("libwlroots")) {
                wlrootsReady = found;
            }
        }
        System.out.println();

        System.out.println("Recommended backend : " + recommendedBackend(wlrootsReady));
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

    private static String recommendedBackend(boolean wlrootsReady) {
        if (System.getenv("WAYLAND_DISPLAY") != null && !System.getenv("WAYLAND_DISPLAY").isBlank()) {
            return "nested (inside an existing Wayland session) - backend not implemented yet";
        }
        if (System.getenv("DISPLAY") != null && !System.getenv("DISPLAY").isBlank()) {
            return "nested (inside X11/XWayland) - backend not implemented yet";
        }
        if (wlrootsReady) {
            return "drm (wlroots available) - backend not implemented yet";
        }
        return "headless (default)";
    }

    private static void printEnv(String name) {
        String value = System.getenv(name);
        System.out.printf("  %-16s: %s%n", name, value == null || value.isBlank() ? "(unset)" : value);
    }

    private static String firstLoadable(List<String> candidates) {
        for (String candidate : candidates) {
            if (canLoad(candidate)) {
                return candidate;
            }
        }
        return null;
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
