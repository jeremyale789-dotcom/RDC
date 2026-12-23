package com.ruletas.client;

import com.ruletas.RuletasMod;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

/**
 * Evento "sacrificio" (30 s) en el cliente: alterna el juego (el jugador elegido con su pose, lanzando rayos)
 * con la animación de la Tierra a pantalla completa, todo al ritmo del audio de 30 s. El video va SIN su audio.
 */
public final class SacrificeFx {
    private static final double DUR = 30.0;
    /** {inicio, fin, tipo}: tipo 0 = juego, 1 = animación de la Tierra. Alineado con los golpes del audio (3,0 / 8,5 / 14,5 / 20 / 23 / 26 s). */
    private static final double[][] SEGS = {{0, 3, 0}, {3, 8.5, 1}, {8.5, 14.5, 0}, {14.5, 20, 1}, {20, 23, 0}, {23, 26, 1}, {26, 30, 0}};
    private static final double VIDEO_START = 1.0;          // el video continúa de corte en corte desde el segundo 1
    private static final int VFPS = 15, FRAMES_PER_ATLAS = 80, COLS = 8, FW = 480, FH = 270, TEX_W = 3840, TEX_H = 2700;

    private static boolean active, camSet;
    private static long startNs;
    private static UUID target;
    private static CameraType prevCam;
    private static SoundInstance snd;

    private SacrificeFx() {}

    private static ResourceLocation tex(int k) {
        return ResourceLocation.fromNamespaceAndPath(RuletasMod.ID, "textures/gui/tierra_" + k + ".png");
    }

    public static boolean isActive() { return active; }

    public static void start(UUID id) {
        stop();
        Minecraft mc = Minecraft.getInstance();
        for (int k = 0; k < 3; k++) mc.getTextureManager().getTexture(tex(k));   // precarga los 3 atlas del video
        target = id;
        active = true;
        startNs = System.nanoTime();
        snd = ClientFx.snd("sacrificio", 1f, 1f);
        if (mc.player != null && mc.player.getUUID().equals(id)) {                // el elegido se ve a sí mismo de frente
            prevCam = mc.options.getCameraType();
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            camSet = true;
        }
    }

    public static void stop() {
        if (!active) return;
        Minecraft mc = Minecraft.getInstance();
        active = false;
        for (int k = 0; k < 3; k++) mc.getTextureManager().release(tex(k));
        if (snd != null) mc.getSoundManager().stop(snd);
        snd = null;
        if (camSet && prevCam != null) mc.options.setCameraType(prevCam);
        camSet = false;
    }

    public static boolean isPosed(UUID id) { return active && id.equals(target); }

    /** Segundos desde el inicio del evento. */
    public static double time() { return (System.nanoTime() - startNs) / 1e9; }

    public static void tick() {
        if (active && time() >= DUR + 0.5) stop();
    }

    public static void render(GuiGraphics gg, int W, int H) {
        if (!active) return;
        double t = time();
        double videoSeconds = VIDEO_START;
        for (double[] s : SEGS) {
            if (t >= s[1]) { if (s[2] == 1) videoSeconds += s[1] - s[0]; continue; }
            if (t < s[0] || s[2] != 1) return;                      // tramo de juego: no se dibuja nada
            double v = videoSeconds + (t - s[0]);
            int f = Math.max(0, Math.min((int) (v * VFPS), 3 * FRAMES_PER_ATLAS - 1));
            int atlas = f / FRAMES_PER_ATLAS, local = f % FRAMES_PER_ATLAS;
            gg.fill(0, 0, W, H, 0xFF000000);
            gg.blit(tex(atlas), 0, 0, W, H, (float) ((local % COLS) * FW), (float) ((local / COLS) * FH), FW, FH, TEX_W, TEX_H);
            double since = t - s[0];                                 // destello blanco en cada corte
            if (since < 0.2) gg.fill(0, 0, W, H, ((int) ((1 - since / 0.2) * 200) << 24) | 0xFFFFFF);
            return;
        }
    }
}
