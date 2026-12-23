package com.ruletas.client;

import com.ruletas.RuletasMod;
import net.minecraft.client.CameraType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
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

    private static final double CAM_DIST = 7.0;             // la cámara grupal se ve desde 7 bloques
    private static boolean active, camSet, prevHide;
    private static ArmorStand cam;
    private static double camX, camY, camZ;
    private static float camYaw, camPitch;
    private static long startNs;
    private static UUID target;
    private static CameraType prevCam;
    private static SoundInstance snd;

    private SacrificeFx() {}

    private static ResourceLocation tex(int k) {
        return ResourceLocation.fromNamespaceAndPath(RuletasMod.ID, "textures/gui/tierra_" + k + ".png");
    }

    public static boolean isActive() { return active; }

    /** datos = "uuid|x|y|z|yaw" (posición del sacrificado y hacia dónde mira). */
    public static void start(String datos) {
        String[] d = datos.split("\\|");
        UUID id;
        double px, py, pz;
        float pyaw;
        try {
            id = UUID.fromString(d[0]);
            px = Double.parseDouble(d[1]); py = Double.parseDouble(d[2]); pz = Double.parseDouble(d[3]);
            pyaw = Float.parseFloat(d[4]);
        } catch (RuntimeException e) {
            return;
        }
        stop();
        Minecraft mc = Minecraft.getInstance();
        for (int k = 0; k < 3; k++) mc.getTextureManager().getTexture(tex(k));   // precarga los 3 atlas del video
        target = id;
        active = true;
        startNs = System.nanoTime();
        snd = ClientFx.snd("sacrificio", 1f, 1f);
        // cámara fija: a 7 bloques por delante del sacrificado (hacia donde mira), un poco elevada, mirándolo. Sin HUD.
        if (mc.level != null && mc.player != null) {
            prevCam = mc.options.getCameraType();
            prevHide = mc.options.hideGui;
            double ang = Math.toRadians(pyaw);
            camX = px - Math.sin(ang) * CAM_DIST;
            camZ = pz + Math.cos(ang) * CAM_DIST;
            camY = py + 1.9;
            double dx = px - camX, dy = (py + 0.9) - camY, dz = pz - camZ;
            camYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
            camPitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
            cam = new ArmorStand(EntityType.ARMOR_STAND, mc.level);
            cam.noPhysics = true;
            placeCamera();
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.hideGui = true;
            camSet = true;
            mc.setCameraEntity(cam);
        }
    }

    public static void stop() {
        if (!active) return;
        Minecraft mc = Minecraft.getInstance();
        active = false;
        for (int k = 0; k < 3; k++) mc.getTextureManager().release(tex(k));
        if (snd != null) mc.getSoundManager().stop(snd);
        snd = null;
        if (camSet) {
            if (mc.player != null) mc.setCameraEntity(mc.player);
            if (prevCam != null) mc.options.setCameraType(prevCam);
            mc.options.hideGui = prevHide;
        }
        camSet = false;
        cam = null;
    }

    public static boolean isPosed(UUID id) { return active && id.equals(target); }

    /** Segundos desde el inicio del evento. */
    public static double time() { return (System.nanoTime() - startNs) / 1e9; }

    public static void tick() {
        if (!active) return;
        if (time() >= DUR + 0.5) { stop(); return; }
        if (camSet && cam != null) placeCamera();                               // cámara fija: se mantiene en su sitio
    }

    private static void placeCamera() {
        cam.setPos(camX, camY - cam.getEyeHeight(), camZ);
        cam.xo = cam.xOld = camX; cam.yo = cam.yOld = camY - cam.getEyeHeight(); cam.zo = cam.zOld = camZ;
        cam.setYRot(camYaw); cam.setXRot(camPitch);
        cam.yRotO = camYaw; cam.xRotO = camPitch;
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
