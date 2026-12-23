package com.ruletas.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.ruletas.RuletasMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import com.mojang.blaze3d.platform.Lighting;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

import java.util.Random;

/**
 * Cliente: la ruleta (pequeña, arriba al centro, como en DEDsafio), sus sonidos, el cronómetro y,
 * tras la ruleta 6, el capibara 3D con rayos. El mensaje ya NO se dibuja en pantalla: sale en el chat (lo manda el servidor).
 * El audio y los cambios de fase van en tick() (no dependen del dibujo); render() solo dibuja.
 */
public final class ClientFx {
    // ---- atlas de la ruleta: 216 fotogramas de 256x256 en una cuadrícula de 16 columnas
    private static final int FPS = 24, FRAMES = 216, COLS = 16, S = 256, TEX_W = 4096, TEX_H = 3584;

    // ---- línea de tiempo (segundos desde que empieza la ruleta) -- ajusta aquí si quieres cambiar los tiempos
    private static final double WHEEL_END = 9.0;      // el vídeo dura 9 s
    private static final double MSG_T = 7.7;          // resultado: sonido de victoria (y en el chat sale el mensaje)
    private static final double END_NORMAL = 9.3;     // ruletas 1-5 terminan aquí
    private static final double CAPY_T = 9.4;         // ruleta 6: empieza el capibara
    private static final double CAPY_DUR = 18.0;      // duración del capibara = duración de la canción recortada
    private static final double SLAM = 1.7;           // segundo (dentro del capibara) en que aparece la cabeza

    // ---- tamaño y posición (fracción de la altura de la pantalla)
    private static final double WHEEL_SIZE = 0.92, WHEEL_CY = 0.50;   // la ruleta es lo único que puede ocupar casi toda la pantalla
    private static final double CAPY_SIZE = 0.55, CAPY_CY = 0.45;
    private static final boolean HEAD_ONLY = true;    // false = capibara entero

    // ---- estado de la ruleta
    private static boolean active, resultDone, wheelReleased, capyStarted, boomDone, headLoaded;
    private static int roulette, color;
    private static String text = "";
    private static long startNs;
    private static SoundInstance spinSnd, songSnd;
    private static final boolean[] thunderDone = new boolean[4];
    private static CapibaraFxModel model;
    private static boolean modelLogged;

    // ---- estado del cronómetro
    private static boolean timerOn, timerUp, timerFinished;
    private static int timerTotal, lastBeep;
    private static long timerStartNs, finishedNs;

    private ClientFx() {}

    // =========================================================== paquetes
    public static void onPacket(int type, int n, int col, String txt) {
        Minecraft mc = Minecraft.getInstance();
        com.mojang.logging.LogUtils.getLogger().info("[ruletas] Paquete recibido: tipo {} n={}", type, n);
        switch (type) {
            case 0 -> mc.setScreen(new RoulettePanelScreen());
            case 1 -> play(n, col, txt);
            case 2 -> startTimer(n, col == 1);
            case 3 -> stopAll();
            case 4 -> timerOn = timerFinished = false;
            case 5 -> { try { SacrificeFx.start(java.util.UUID.fromString(txt)); } catch (IllegalArgumentException ignored) { } }
            case 6 -> SacrificeFx.stop();
            case 7 -> SkyFx.start(n);
            case 8 -> SkyFx.stop();
            default -> { }
        }
    }

    private static void play(int n, int col, String txt) {
        stopRoulette();
        roulette = Math.max(1, Math.min(6, n));
        color = col & 0xFFFFFF;
        text = txt == null ? "" : txt;
        resultDone = wheelReleased = capyStarted = boomDone = headLoaded = false;
        java.util.Arrays.fill(thunderDone, false);
        Minecraft mc = Minecraft.getInstance();
        mc.getTextureManager().getTexture(wheelTex());               // carga la textura antes de arrancar el reloj
        startNs = System.nanoTime();
        active = true;
        spinSnd = snd("spin" + roulette, 1f, 1f);                    // sonido propio de cada ruleta (tocs al pasar cada clavija, golpe de parada, campanitas)
    }

    private static void startTimer(int secs, boolean up) {
        timerOn = true; timerUp = up; timerTotal = secs; timerFinished = false; lastBeep = -1;
        timerStartNs = System.nanoTime();
    }

    public static void stopAll() {
        SacrificeFx.stop();
        SkyFx.stop();
        stopRoulette();
        timerOn = timerFinished = false;
    }

    private static void stopRoulette() {
        Minecraft mc = Minecraft.getInstance();
        if (spinSnd != null) mc.getSoundManager().stop(spinSnd);
        if (songSnd != null) mc.getSoundManager().stop(songSnd);
        spinSnd = songSnd = null;
        if (active) {
            mc.getTextureManager().release(wheelTex());
            mc.getTextureManager().release(CapibaraFxModel.TEX);
        }
        active = false;
    }

    // =========================================================== utilidades
    private static ResourceLocation wheelTex() {
        return ResourceLocation.fromNamespaceAndPath(RuletasMod.ID, "textures/gui/ruleta_" + roulette + ".png");
    }

    static SoundInstance snd(String name, float vol, float pitch) {
        SoundEvent ev = SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(RuletasMod.ID, name));
        SimpleSoundInstance si = SimpleSoundInstance.forUI(ev, pitch, vol);
        Minecraft.getInstance().getSoundManager().play(si);
        return si;
    }

    private static int argb(float a, float r, float g, float b) {
        int ia = (int) (Math.max(0f, Math.min(1f, a)) * 255f);
        int ir = (int) (Math.max(0f, Math.min(1f, r)) * 255f);
        int ig = (int) (Math.max(0f, Math.min(1f, g)) * 255f);
        int ib = (int) (Math.max(0f, Math.min(1f, b)) * 255f);
        return (ia << 24) | (ir << 16) | (ig << 8) | ib;
    }

    private static double clamp(double v, double lo, double hi) { return Math.max(lo, Math.min(hi, v)); }

    private static double elapsed() { return (System.nanoTime() - startNs) / 1e9; }

    // =========================================================== tick: sonidos y fases (no dependen del dibujo)
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (active) {
            double t = elapsed();
            if (t >= MSG_T && !resultDone) {
                resultDone = true;
                snd("win", 1f, 1f);
                snd("fanfare", 0.8f, 1f);
            }
            if (t >= WHEEL_END && !wheelReleased) {
                wheelReleased = true;
                mc.getTextureManager().release(wheelTex());
            }
            if (roulette == 6 && t >= CAPY_T) {
                double c = t - CAPY_T;
                if (!capyStarted) {
                    capyStarted = true;
                    mc.getTextureManager().getTexture(CapibaraFxModel.TEX);
                    songSnd = snd("capy_song", 1f, 1f);               // la canción ya está recortada desde el segundo 40
                }
                double[] tt = {0.0, 0.07, 0.15, 0.24};
                for (int i = 0; i < tt.length; i++) {
                    if (!thunderDone[i] && c >= tt[i]) { thunderDone[i] = true; snd("thunder", 1f, 0.9f + 0.1f * i); }
                }
                if (!boomDone && c >= SLAM) { boomDone = true; snd("boom", 1.2f, 1f); }
            }
            double endT = roulette == 6 ? CAPY_T + CAPY_DUR : END_NORMAL;
            if (t >= endT) stopRoulette();
        }
        tickTimer();
        SacrificeFx.tick();
    }

    private static void tickTimer() {
        if (!timerOn) return;
        long now = System.nanoTime();
        double el = (now - timerStartNs) / 1e9;
        if (timerUp) return;
        double rem = timerTotal - el;
        if (rem <= 0) { timerOn = false; timerFinished = true; finishedNs = now; snd("beep_end", 1f, 1f); return; }
        int s = (int) Math.ceil(rem);
        if (s <= 5 && s != lastBeep) { lastBeep = s; snd("beep", 1f, s == 1 ? 1.5f : 1f); }
    }

    // =========================================================== render principal
    public static boolean needsRender() { return active || timerOn || timerFinished || SacrificeFx.isActive(); }

    public static void render(GuiGraphics gg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        int W = gg.guiWidth(), H = gg.guiHeight();
        if (active) renderRoulette(gg, mc, W, H);
        renderTimer(gg, mc, W, H);
        SacrificeFx.render(gg, W, H);
    }

    private static void renderRoulette(GuiGraphics gg, Minecraft mc, int W, int H) {
        double t = elapsed();

        // ---- la ruleta (vídeo), pequeña y arriba al centro
        if (t < WHEEL_END) {
            int size = (int) (H * WHEEL_SIZE);
            int wx = (W - size) / 2, wy = (int) (H * WHEEL_CY - size / 2.0);
            int f = Math.min((int) (t * FPS), FRAMES - 2);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            gg.blit(wheelTex(), wx, wy, size, size, (float) ((f % COLS) * S), (float) ((f / COLS) * S), S, S, TEX_W, TEX_H);
        }

        // ---- ruleta 6: después de la animación, el capibara
        if (roulette == 6 && t >= CAPY_T) renderCapy(gg, mc, W, H, t - CAPY_T);
    }

    // =========================================================== capibara 3D
    private static void renderCapy(GuiGraphics gg, Minecraft mc, int W, int H, double c) {
        float fadeOut = (float) clamp((CAPY_DUR - c) / 1.2, 0, 1);
        float cx = W / 2f, cy = (float) (H * CAPY_CY);

        // rayos 2D al principio (solo en la zona central, sin tapar la pantalla)
        if (c < SLAM) lightning(gg, W, H, c);

        if (c < SLAM) return;
        double p = c - SLAM;

        // rayos de sol giratorios, pequeños, detrás del capibara
        float ra = (float) Math.min(1, p / 0.4) * fadeOut;
        float maxR = H * 0.28f;
        sunburst(gg, (int) cx, (int) cy, (float) (p * 0.5), 18, maxR, argb(0.22f * ra, 1f, 0.15f, 0.1f));
        sunburst(gg, (int) cx, (int) cy, (float) (-p * 0.3 + 0.1), 12, maxR * 0.8f, argb(0.10f * ra, 1f, 0.8f, 0.3f));

        // temblor al aparecer
        double amp = p < 1.4 ? 7 * Math.exp(-p * 3.5) : 0;
        float sx = (float) (Math.sin(c * 97) * amp), sy = (float) (Math.cos(c * 83) * amp);

        // tamaño: cae con rebote, luego late; al final se encoge
        float base = (float) (H * CAPY_SIZE / (HEAD_ONLY ? 22.0 / 16.0 : 66.0 / 16.0));   // las piezas del modelo van en 1/16 de bloque
        float sc = (float) (1 + 2.2 * Math.exp(-8 * p) * Math.cos(9 * p));
        if (p > 0.6) sc = (float) (1 + 0.04 * Math.sin(p * Math.PI * 2 * 2.2));
        double e = clamp((c - (CAPY_DUR - 1.2)) / 1.2, 0, 1);
        sc *= (float) (1 - e);
        if (sc <= 0.02f) return;
        sc *= base;

        float yaw = (float) (22 * Math.sin(p * 1.6) * Math.min(1, p / 0.5));
        float pitch = (float) (6 * Math.sin(p * 2.3));
        float roll = (float) (3 * Math.sin(p * 1.1));
        float anim = (float) p;

        // efecto "glitch" estilo momento Revill: fantasmas rojo/cian desplazados
        float off = p < 0.8 ? (float) (H * 0.02 * (1 - p / 0.8)) : (Math.sin(c * 40) > 0.96 ? H * 0.012f : 0f);
        if (off > 0.5f) {
            drawModel(gg, cx + sx + off, cy + sy, sc, yaw, pitch, roll, anim, 0x66FF3030, true);
            drawModel(gg, cx + sx - off, cy + sy, sc, yaw, pitch, roll, anim, 0x6630FFFF, true);
        }
        // el tono rojizo del principio se aclara hasta el color real
        float tint = (float) clamp(p / 1.0, 0, 1);
        int col = argb(1f, 1f, 0.45f + 0.55f * tint, 0.45f + 0.55f * tint);
        drawModel(gg, cx + sx, cy + sy, sc, yaw, pitch, roll, anim, col, false);
    }

    private static void drawModel(GuiGraphics gg, float cx, float cy, float scale, float yaw, float pitch, float roll,
                                  float anim, int color, boolean translucent) {
        if (model == null) {
            model = new CapibaraFxModel();
            com.mojang.logging.LogUtils.getLogger().info("[ruletas] Modelo del capibara creado.");
        }
        if (!modelLogged) {
            modelLogged = true;
            com.mojang.logging.LogUtils.getLogger().info("[ruletas] Dibujando capibara: x={} y={} escala={}", cx, cy, scale);
        }
        model.pose(HEAD_ONLY, anim);
        gg.flush();
        RenderSystem.clear(256, Minecraft.ON_OSX);                   // limpia la profundidad: el modelo va por delante del HUD
        RenderSystem.enableDepthTest();
        PoseStack ps = gg.pose();
        ps.pushPose();
        ps.translate(cx, cy, 100f);
        ps.scale(scale, scale, scale);
        ps.mulPose(Axis.ZP.rotationDegrees(roll));
        ps.mulPose(Axis.XP.rotationDegrees(pitch));
        ps.mulPose(Axis.YP.rotationDegrees(180f + yaw));             // de frente a la cámara
        ps.translate(0f, HEAD_ONLY ? 3f : 1f, HEAD_ONLY ? 0.375f : 0f); // centra la cabeza (o el cuerpo) en el origen
        Lighting.setupForEntityInInventory();
        VertexConsumer vc = gg.bufferSource().getBuffer(translucent
                ? RenderType.entityTranslucent(CapibaraFxModel.TEX)
                : RenderType.entityCutoutNoCull(CapibaraFxModel.TEX));
        model.render(ps, vc, color);
        gg.flush();
        Lighting.setupFor3DItems();
        ps.popPose();
        RenderSystem.disableDepthTest();
    }

    // =========================================================== rayos 2D
    private static void lightning(GuiGraphics gg, int W, int H, double c) {
        final double step = 0.09;
        int k = (int) (c / step);
        double phase = (c - k * step) / step;
        if (phase < 0.8) {
            Random r = new Random(k * 7919L + 13);
            int bolts = 1 + r.nextInt(3);
            for (int i = 0; i < bolts; i++) {
                float x0 = W * (0.30f + 0.40f * r.nextFloat());
                float x1 = x0 + (r.nextFloat() - 0.5f) * W * 0.12f;
                float y1 = H * (0.30f + 0.28f * r.nextFloat());
                bolt(gg, x0, -5, x1, y1, r, true);
            }
        }
    }

    private static void bolt(GuiGraphics gg, float x0, float y0, float x1, float y1, Random r, boolean branch) {
        int n = 12;
        float[] xs = new float[n + 1], ys = new float[n + 1];
        float span = (float) Math.hypot(x1 - x0, y1 - y0);
        for (int i = 0; i <= n; i++) {
            float f = i / (float) n;
            float j = (i == 0 || i == n) ? 0 : (r.nextFloat() - 0.5f) * span * 0.14f;
            xs[i] = x0 + (x1 - x0) * f + j;
            ys[i] = y0 + (y1 - y0) * f;
        }
        for (int i = 0; i < n; i++) {
            seg(gg, xs[i], ys[i], xs[i + 1], ys[i + 1], 8, 0x335577FF);
            seg(gg, xs[i], ys[i], xs[i + 1], ys[i + 1], 4, 0x77AACCFF);
            seg(gg, xs[i], ys[i], xs[i + 1], ys[i + 1], 2, 0xFFFFFFFF);
        }
        if (branch) {
            int m = 4 + r.nextInt(4);
            bolt(gg, xs[m], ys[m], xs[m] + (r.nextFloat() - 0.5f) * span * 0.5f, ys[m] + span * 0.3f, r, false);
        }
    }

    private static void seg(GuiGraphics gg, float ax, float ay, float bx, float by, int th, int col) {
        float dx = bx - ax, dy = by - ay;
        int len = (int) Math.ceil(Math.sqrt(dx * dx + dy * dy)) + 1;
        gg.pose().pushPose();
        gg.pose().translate(ax, ay, 0);
        gg.pose().mulPose(Axis.ZP.rotation((float) Math.atan2(dy, dx)));
        gg.fill(0, -th / 2, len, th - th / 2, col);
        gg.pose().popPose();
    }

    /** Rayos en abanico (cuñas hechas con rectángulos que se ensanchan con la distancia). */
    private static void sunburst(GuiGraphics gg, int cx, int cy, float rot, int rays, float maxR, int col) {
        int slices = 12;
        double half = Math.PI / rays * 0.55;
        for (int k = 0; k < rays; k++) {
            gg.pose().pushPose();
            gg.pose().translate(cx, cy, 0);
            gg.pose().mulPose(Axis.ZP.rotation(rot + k * (float) (2 * Math.PI / rays)));
            for (int s = 0; s < slices; s++) {
                float r0 = s * maxR / slices, r1 = (s + 1) * maxR / slices;
                int w = (int) (((r0 + r1) / 2) * Math.tan(half));
                gg.fill((int) r0, -w, (int) r1 + 1, w, col);
            }
            gg.pose().popPose();
        }
    }

    // =========================================================== cronómetro
    private static void renderTimer(GuiGraphics gg, Minecraft mc, int W, int H) {
        Font font = mc.font;
        long now = System.nanoTime();
        if (timerFinished) {
            double d = (now - finishedNs) / 1e9;
            if (d > 4) { timerFinished = false; return; }
            if (((int) (d * 4) % 2) == 0) bigText(gg, font, "¡TIEMPO!", W / 2f, 24, 4f, 0xFFFF3333);
            return;
        }
        if (!timerOn) return;
        double el = (now - timerStartNs) / 1e9;
        int s = timerUp ? (int) el : (int) Math.ceil(Math.max(0, timerTotal - el));
        String txt = s >= 3600 ? String.format("%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60)
                               : String.format("%02d:%02d", s / 60, s % 60);
        int col = 0xFFFFFFFF;
        if (!timerUp && s <= 10) col = (s <= 5 && ((int) (el * 2) % 2) == 0) ? 0xFFFF9999 : 0xFFFF3333;
        bigText(gg, font, txt, W / 2f, 24, 3.5f, col);
    }

    private static void bigText(GuiGraphics gg, Font font, String s, float cx, float y, float sc, int col) {
        int w = font.width(s);
        gg.pose().pushPose();
        gg.pose().translate(cx, y, 0);
        gg.pose().scale(sc, sc, 1f);
        gg.fill(-w / 2 - 6, -4, w / 2 + 6, font.lineHeight + 4, 0xAA000000);
        gg.drawString(font, s, -w / 2, 0, col, true);
        gg.pose().popPose();
    }
}
