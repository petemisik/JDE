package com.jde.wayland;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;

/**
 * Minimal Foreign Function &amp; Memory binding to {@code libwayland-server}.
 *
 * <p>Only the entry points needed to own a display and run its event loop are
 * bound here. Compositor globals and protocol objects will be added on top, most
 * likely via wlroots (see {@code docs/ROADMAP.md}).
 *
 * <p>This class is intentionally instance-based: if the native library is not
 * installed, construction fails with a {@link WaylandException} that the CLI can
 * report cleanly. Nothing else in the project initialises this class eagerly.
 */
final class WaylandNative {

    private static final Linker LINKER = Linker.nativeLinker();
    private static final String[] LIBRARY_NAMES = {
        "libwayland-server.so.0",
        "libwayland-server.so"
    };

    private final MethodHandle displayCreate;
    private final MethodHandle displayDestroy;
    private final MethodHandle displayDestroyClients;
    private final MethodHandle displayAddSocketAuto;
    private final MethodHandle displayAddSocket;
    private final MethodHandle displayGetEventLoop;
    private final MethodHandle displayRun;
    private final MethodHandle displayTerminate;
    private final MethodHandle displayFlushClients;
    private final MethodHandle eventLoopGetFd;

    WaylandNative() {
        SymbolLookup library = loadLibrary();
        displayCreate = down(library, "wl_display_create",
            FunctionDescriptor.of(ValueLayout.ADDRESS));
        displayDestroy = down(library, "wl_display_destroy",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));
        displayDestroyClients = down(library, "wl_display_destroy_clients",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));
        displayAddSocketAuto = down(library, "wl_display_add_socket_auto",
            FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
        displayAddSocket = down(library, "wl_display_add_socket",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
        displayGetEventLoop = down(library, "wl_display_get_event_loop",
            FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
        displayRun = down(library, "wl_display_run",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
        displayTerminate = down(library, "wl_display_terminate",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));
        displayFlushClients = down(library, "wl_display_flush_clients",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));
        eventLoopGetFd = down(library, "wl_event_loop_get_fd",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    }

    private static SymbolLookup loadLibrary() {
        for (String name : LIBRARY_NAMES) {
            try {
                return SymbolLookup.libraryLookup(name, Arena.global());
            } catch (RuntimeException | Error ignored) {
                // try the next soname
            }
        }
        throw new WaylandException(
            "Cannot load libwayland-server. Install it with:\n"
            + "  sudo apt install libwayland-server0\n"
            + "(development headers are only needed when generating bindings).");
    }

    private static MethodHandle down(SymbolLookup library, String symbol, FunctionDescriptor descriptor) {
        MemorySegment address = library.find(symbol).orElseThrow(
            () -> new WaylandException("libwayland-server is missing symbol '" + symbol + "'"));
        return LINKER.downcallHandle(address, descriptor);
    }

    MemorySegment createDisplay() {
        try {
            return (MemorySegment) displayCreate.invoke();
        } catch (Throwable t) {
            throw new WaylandException("wl_display_create failed", t);
        }
    }

    void destroyDisplay(MemorySegment display) {
        call(displayDestroy, "wl_display_destroy", display);
    }

    void destroyClients(MemorySegment display) {
        call(displayDestroyClients, "wl_display_destroy_clients", display);
    }

    void flushClients(MemorySegment display) {
        call(displayFlushClients, "wl_display_flush_clients", display);
    }

    String addSocketAuto(MemorySegment display) {
        try {
            MemorySegment name = (MemorySegment) displayAddSocketAuto.invoke(display);
            if (name.equals(MemorySegment.NULL)) {
                return null;
            }
            return name.reinterpret(Long.MAX_VALUE).getString(0);
        } catch (Throwable t) {
            throw new WaylandException("wl_display_add_socket_auto failed", t);
        }
    }

    void addSocket(MemorySegment display, String name) {
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment cName = arena.allocateFrom(name);
            int result = (int) displayAddSocket.invoke(display, cName);
            if (result != 0) {
                throw new WaylandException("wl_display_add_socket('" + name + "') failed (" + result + ")");
            }
        } catch (WaylandException e) {
            throw e;
        } catch (Throwable t) {
            throw new WaylandException("wl_display_add_socket failed", t);
        }
    }

    MemorySegment eventLoop(MemorySegment display) {
        try {
            return (MemorySegment) displayGetEventLoop.invoke(display);
        } catch (Throwable t) {
            throw new WaylandException("wl_display_get_event_loop failed", t);
        }
    }

    int eventLoopFd(MemorySegment eventLoop) {
        try {
            return (int) eventLoopGetFd.invoke(eventLoop);
        } catch (Throwable t) {
            throw new WaylandException("wl_event_loop_get_fd failed", t);
        }
    }

    int run(MemorySegment display) {
        try {
            return (int) displayRun.invoke(display);
        } catch (Throwable t) {
            throw new WaylandException("wl_display_run failed", t);
        }
    }

    void terminate(MemorySegment display) {
        call(displayTerminate, "wl_display_terminate", display);
    }

    private static void call(MethodHandle handle, String symbol, MemorySegment argument) {
        try {
            handle.invoke(argument);
        } catch (Throwable t) {
            throw new WaylandException(symbol + " failed", t);
        }
    }
}
