package com.ruletas.client;

/** Durante los meteoritos el cielo y la niebla se van tiñendo poco a poco de rojo anaranjado (hasta ~75 % del evento). */
public final class SkyFx {
    private static boolean active;
    private static long startNs, endNs = -1;
    private static double totalSeconds;

    private SkyFx() {}

    public static void start(int ticks) {
        active = true;
        startNs = System.nanoTime();
        endNs = -1;
        totalSeconds = ticks / 20.0;
    }

    public static void stop() {
        if (active && endNs < 0) endNs = System.nanoTime();
    }

    /** 0 = cielo normal, 1 = máximo tinte. */
    public static float intensity() {
        if (!active) return 0f;
        double t = (System.nanoTime() - startNs) / 1e9;
        double p = Math.min(1.0, t / (totalSeconds * 0.75));
        float v = (float) (p * p * (3 - 2 * p));                // aparece poco a poco
        if (endNs >= 0) {
            double e = (System.nanoTime() - endNs) / 1e9;
            float f = (float) (1 - e / 8.0);                    // al terminar se aclara en 8 s
            if (f <= 0) { active = false; return 0f; }
            v *= f;
        }
        return v * 0.9f;
    }
}
