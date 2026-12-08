package com.jde.wayland;

/** Raised when the native Wayland server library cannot be used. */
public class WaylandException extends RuntimeException {

    public WaylandException(String message) {
        super(message);
    }

    public WaylandException(String message, Throwable cause) {
        super(message, cause);
    }
}
