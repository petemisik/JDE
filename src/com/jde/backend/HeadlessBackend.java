package com.jde.backend;

import com.jde.wayland.WaylandServer;

/**
 * No outputs, no input. It still serves a real Wayland socket and runs the event
 * loop, which makes it useful for development and for exercising the compositor
 * lifecycle without a GPU or a parent compositor.
 */
public final class HeadlessBackend implements Backend {

    @Override
    public String name() {
        return "headless";
    }

    @Override
    public void start(WaylandServer server) {
        System.out.println("[backend] headless: serving Wayland on WAYLAND_DISPLAY=" + server.socketName());
        System.out.println("[backend] headless: no outputs or input devices (render path not wired yet)");
    }
}
