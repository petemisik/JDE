package com.jde.compositor;

import com.jde.backend.BackendType;
import com.jde.wayland.WaylandException;
import com.jde.wm.WmSelfTest;

/** Entry point for JDE as a Wayland compositor. */
public final class JdeCompositor {

    private JdeCompositor() {
    }

    public static void main(String[] args) {
        Options options;
        try {
            options = Options.parse(args);
        } catch (IllegalArgumentException e) {
            System.err.println("jde: " + e.getMessage());
            printUsage();
            System.exit(2);
            return;
        }

        if (options.help()) {
            printUsage();
            return;
        }
        if (options.doctor()) {
            Doctor.printReport();
            return;
        }
        if (options.selfTest()) {
            System.exit(WmSelfTest.run() ? 0 : 1);
            return;
        }

        CompositorConfig config = new CompositorConfig(
            options.backend(), options.socket(), options.width(), options.height());

        try (Compositor compositor = new Compositor(config)) {
            compositor.run();
        } catch (WaylandException e) {
            System.err.println("jde: " + e.getMessage());
            System.exit(1);
        } catch (UnsupportedOperationException e) {
            System.err.println("jde: " + e.getMessage());
            System.exit(1);
        }
    }

    private static void printUsage() {
        System.out.println("""
            Usage: jde [options]

            JDE runs as the Wayland compositor (it owns the display).

            Options:
              --backend=headless|nested|drm   output backend (default: headless)
              --socket=NAME                   Wayland socket name (default: auto)
              --size=WxH                      logical work area (default: 1920x1080)
              --doctor                        report Java + native library status
              --self-test                     run window-manager model tests
              -h, --help                      this help

            Examples:
              scripts/run.sh --doctor
              scripts/run.sh --self-test
              scripts/run.sh --backend=headless --size=1280x720
            """);
    }

    private record Options(
        BackendType backend,
        String socket,
        int width,
        int height,
        boolean selfTest,
        boolean doctor,
        boolean help
    ) {

        static Options parse(String[] args) {
            BackendType backend = BackendType.HEADLESS;
            String socket = null;
            int width = 1920;
            int height = 1080;
            boolean selfTest = false;
            boolean doctor = false;
            boolean help = false;

            for (int i = 0; i < args.length; i++) {
                String arg = args[i];
                switch (arg) {
                    case "-h", "--help" -> help = true;
                    case "--self-test" -> selfTest = true;
                    case "--doctor" -> doctor = true;
                    case "--socket" -> socket = requireValue(args, ++i, "--socket");
                    case "--backend" -> backend = BackendType.parse(requireValue(args, ++i, "--backend"));
                    case "--size" -> {
                        int[] size = parseSize(requireValue(args, ++i, "--size"));
                        width = size[0];
                        height = size[1];
                    }
                    default -> {
                        if (arg.startsWith("--backend=")) {
                            backend = BackendType.parse(arg.substring("--backend=".length()));
                        } else if (arg.startsWith("--socket=")) {
                            socket = arg.substring("--socket=".length());
                        } else if (arg.startsWith("--size=")) {
                            int[] size = parseSize(arg.substring("--size=".length()));
                            width = size[0];
                            height = size[1];
                        } else {
                            throw new IllegalArgumentException("unknown option '" + arg + "'");
                        }
                    }
                }
            }

            return new Options(backend, socket, width, height, selfTest, doctor, help);
        }

        private static String requireValue(String[] args, int index, String option) {
            if (index >= args.length) {
                throw new IllegalArgumentException(option + " needs a value");
            }
            return args[index];
        }

        private static int[] parseSize(String value) {
            String[] parts = value.toLowerCase(java.util.Locale.ROOT).split("x", -1);
            if (parts.length != 2) {
                throw new IllegalArgumentException("--size expects WxH, got '" + value + "'");
            }
            try {
                int width = Integer.parseInt(parts[0]);
                int height = Integer.parseInt(parts[1]);
                if (width <= 0 || height <= 0) {
                    throw new NumberFormatException("non-positive");
                }
                return new int[] {width, height};
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("--size expects positive WxH, got '" + value + "'");
            }
        }
    }
}
