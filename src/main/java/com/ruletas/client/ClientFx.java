package com.ruletas.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import com.ruletas.RuletasMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

import java.util.Random;

/**
 * Todo lo que se dibuja y suena en el cliente: la ruleta (vídeo en atlas de 24 fps), el mensaje de color,
 * el cronómetro y, tras la ruleta 6, la secuencia del capibara (rayos 2D, golpe de cabeza, rayos de fondo y canción).
 */
public final class ClientFx {
    // ---- atlas de la ruleta: 216 fotogramas de 256x256 en una cuadrícula de 16 columnas
    private static final int FPS = 24, FRAMES = 216, COLS = 16, S = 256, TEX_W = 4096, TEX_H = 3584;
    private static final int HEAD_W = 970, HEAD_H = 585;

    // ---- línea de tiempo (segundos desde que empieza la ruleta) -- ajusta aquí si quieres cambiar los tiempos
    private static final double WHEEL_END = 9.0;     // el vídeo dura 9 s
    private static final double MSG_T = 7.7;         // aparece el mensaje (los números ya se ven) y se ejecutan los comandos
    private static final double MSG_OUT_NORMAL = 12.0; // el mensaje desaparece (ruletas 1-5)
    private static final double MSG_OUT_6 = 11.0;    // en la ruleta 6 el mensaje se va y empieza el capibara
    private static final double CAPY_DUR = 18.0;     // duración de la secuencia del capibara = duración de la canción recortada
    private static final double SLAM = 1.7;          // segundo (dentro del capibara) en que cae la cabeza

    // ---- estado de la ruleta
    private static boolean active, started, resultDone, wheelReleased, capyStarted, boomDone;
    private static int roulette, color;
    private static String text = "";
    private static long startNs;
    private static SoundInstance spinSnd, songSnd;
    private static final boolean[] thunderDone = new boolean[4];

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
            default -> { }
        }
    }

    private static void play(int n, int col, String txt) {
        stopRoulette();
        roulette = Math.max(1, Math.min(6, n));
        color = col & 0xFFFFFF;
        text = txt == null ? "" : txt;
        started = resultDone = wheelReleased = capyStarted = boomDone = false;
        java.util.Arrays.fill(thunderDone, false);
        active = true;
    }

    private static void startTimer(int secs, boolean up) {
        timerOn = true; timerUp = up; timerTotal = secs; timerFinished = false; lastBeep = -1;
        timerStartNs = System.nanoTime();
    }

    public static void stopAll() {
        stopRoulette();
        timerOn = timerFinished = false;
    }

    private static void stopRoulette() {
        Minecraft mc = Minecraft.getInstance();
        if (spinSnd != null) mc.getSoundManager().stop(spinSnd);
        if (songSnd != null) mc.getSoundManager().stop(songSnd);
        spinSnd = songSnd = null;
        if (active) releaseTextures();
        active = false;
    }

    private static void releaseTextures() {
        Minecraft mc = Minecraft.getInstance();
        mc.getTextureManager().release(wheelTex());
        mc.getTextureManager().release(headTex());
    }

    // =========================================================== utilidades
    private static ResourceLocation wheelTex() {
        return ResourceLocation.fromNamespaceAndPath(RuletasMod.ID, "textures/gui/ruleta_" + roulette + ".png");
    }
    private static ResourceLocation headTex() {
        return ResourceLocation.fromNamespaceAndPath(RuletasMod.ID, "textures/gui/capy_head.png");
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

    private static float easeOutBack(double x) {
        double c1 = 1.70158, c3 = c1 + 1;
        return (float) (1 + c3 * Math.pow(x - 1, 3) + c1 * Math.pow(x - 1, 2));
    }

    // =========================================================== render principal
    public static boolean needsRender() { return active || timerOn || timerFinished; }

    public static void render(GuiGraphics gg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        int W = gg.guiWidth(), H = gg.guiHeight();
        if (active) renderRoulette(gg, mc, W, H);
        renderTimer(gg, mc, W, H);
    }

    private static void renderRoulette(GuiGraphics gg, Minecraft mc, int W, int H) {
        if (!started) {
            mc.getTextureManager().getTexture(wheelTex());          // carga la textura antes de arrancar el reloj
            startNs = System.nanoTime();
            started = true;
            snd("whoosh", 0.9f, 1f);
            spinSnd = snd("spin" + roulette, 1f, 1f);               // el audio original del vídeo (tics sincronizados)
        }
        double t = (System.nanoTime() - startNs) / 1e9;
        double msgOut = roulette == 6 ? MSG_OUT_6 : MSG_OUT_NORMAL;
        double endT = roulette == 6 ? MSG_OUT_6 + CAPY_DUR : MSG_OUT_NORMAL;
        if (t >= endT) { stopRoulette(); return; }

        // ---- la ruleta (vídeo)
        int size = (int) (H * 0.62);
        int wx = (W - size) / 2, wy = (int) (H * 0.44 - size / 2.0);
        if (t < WHEEL_END) {
            int f = Math.min((int) (t * FPS), FRAMES - 2);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            gg.blit(wheelTex(), wx, wy, size, size, (float) ((f % COLS) * S), (float) ((f / COLS) * S), S, S, TEX_W, TEX_H);
        } else if (!wheelReleased) {
            wheelReleased = true;
            mc.getTextureManager().release(wheelTex());
        }

        // ---- resultado: destello, sonido y mensaje
        if (t >= MSG_T && !resultDone) {
            resultDone = true;
            snd("win", 1f, 1f);
            snd("fanfare", 0.8f, 1f);
        }
        if (t >= MSG_T && t < msgOut) {
            float flash = (float) (1 - (t - MSG_T) / 0.3);
            if (flash > 0) gg.fill(0, 0, W, H, argb(flash * 0.45f, 1, 1, 1));
            drawMessage(gg, mc.font, W, (int) (H * 0.86), t - MSG_T, Math.min(1.0, (msgOut - t) / 0.5), 4f, 1f);
        }

        // ---- ruleta 6: después de la animación, el capibara
        if (roulette == 6 && t >= MSG_OUT_6) renderCapy(gg, mc, W, H, t - MSG_OUT_6);
    }

    /** Mensaje centrado en (W/2, y). appear = segundos desde que aparece; fade 0..1; maxScale = tamaño máximo. */
    private static void drawMessage(GuiGraphics gg, Font font, int W, int y, double appear, double fade, float maxScale, float shake) {
        if (text.isEmpty() || fade <= 0.02) return;
        int tw = Math.max(1, font.width(text));
        float sc = Math.min(maxScale, (W * 0.9f) / tw) * easeOutBack(clamp(appear / 0.45, 0, 1));
        if (sc <= 0.01f) return;
        int a = (int) (clamp(fade, 0, 1) * 255);
        if (a < 8) return;
        gg.pose().pushPose();
        gg.pose().translate(W / 2f, y, 0);
        gg.pose().scale(sc, sc, 1f);
        gg.fill(-tw / 2 - 8, -6, tw / 2 + 8, font.lineHeight + 4, (int) (a * 0.55) << 24);
        gg.drawString(font, text, -tw / 2, 0, (a << 24) | color, true);
        gg.pose().popPose();
    }

    // =========================================================== capibara
    private static void renderCapy(GuiGraphics gg, Minecraft mc, int W, int H, double c) {
        if (!capyStarted) {
            capyStarted = true;
            mc.getTextureManager().getTexture(headTex());
            songSnd = snd("capy_song", 1f, 1f);                     // la canción ya está recortada desde el segundo 40
        }
        float fadeOut = (float) clamp((CAPY_DUR - c) / 1.2, 0, 1);

        // fondo oscuro
        gg.fill(0, 0, W, H, argb((float) (Math.min(1, c / 0.35) * 0.88) * fadeOut, 0, 0, 0));

        // rayos 2D al principio de la animación
        if (c < 2.0) lightning(gg, W, H, c);
        double[] tt = {0.0, 0.55, 1.15, 1.6};
        for (int i = 0; i < tt.length; i++) {
            if (!thunderDone[i] && c >= tt[i]) { thunderDone[i] = true; snd("thunder", 1f, 0.9f + 0.1f * i); }
        }

        if (c >= SLAM) {
            double p = c - SLAM;
            if (!boomDone) { boomDone = true; snd("boom", 1.2f, 1f); }

            // rayos de sol giratorios detrás de la cabeza
            float ra = (float) Math.min(1, p / 0.4) * fadeOut;
            float maxR = (float) Math.hypot(W, H) / 2f + 20f;
            sunburst(gg, W / 2, (int) (H * 0.46), (float) (p * 0.5), 22, maxR, argb(0.55f * ra, 0.85f, 0.05f, 0.05f));
            sunburst(gg, W / 2, (int) (H * 0.46), (float) (-p * 0.3 + 0.1), 14, maxR, argb(0.16f * ra, 1f, 0.8f, 0.2f));

            // cabeza: cae con rebote, luego late y se balancea; al final se acerca y se desvanece
            int hw = (int) Math.min(W * 0.6, H * 0.72 * HEAD_W / HEAD_H);
            int hh = hw * HEAD_H / HEAD_W;
            double amp = p < 1.4 ? 16 * Math.exp(-p * 3.5) : 0;
            float sx = (float) (Math.sin(c * 97) * amp), sy = (float) (Math.cos(c * 83) * amp);
            float sc = (float) (1 + 2.8 * Math.exp(-8 * p) * Math.cos(9 * p));
            if (p > 0.6) {
                sc = (float) (1 + 0.04 * Math.sin(p * Math.PI * 2 * 2.2) + 0.10 * (p / (CAPY_DUR - SLAM)));
            }
            double e = clamp((c - (CAPY_DUR - 1.4)) / 1.4, 0, 1);
            sc *= (float) (1 + e * e * 1.5);
            float rot = (float) (3.5 * Math.sin(p * 2.2) * Math.min(1, p / 0.5));
            float a = (float) Math.min(1, p / 0.06) * fadeOut;
            float cx = W / 2f + sx, cy = H * 0.46f + sy;

            float off = p < 0.6 ? (float) (14 * (1 - p / 0.6)) : (Math.sin(c * 40) > 0.97 ? 8f : 0f);
            if (off > 0.5f) {                                         // separación RGB (glitch)
                drawHead(gg, cx + off, cy, hw, hh, sc, rot, 1f, 0.15f, 0.15f, 0.55f * a);
                drawHead(gg, cx - off, cy, hw, hh, sc, rot, 0.15f, 1f, 1f, 0.55f * a);
            }
            drawHead(gg, cx, cy, hw, hh, sc, rot, 1f, 1f, 1f, a);

            // el mensaje otra vez, debajo de la cabeza
            gg.pose().pushPose();
            gg.pose().translate(sx, sy, 0);
            drawMessage(gg, mc.font, W, (int) (H * 0.9), 1.0, a, 3f, 1f);
            gg.pose().popPose();

            // destello blanco del golpe
            float flash = (float) (1 - p / 0.5);
            if (flash > 0) gg.fill(0, 0, W, H, argb(flash * 0.9f, 1, 1, 1));
        }
    }

    private static void drawHead(GuiGraphics gg, float cx, float cy, int hw, int hh, float sc, float rotDeg,
                                 float r, float g, float b, float a) {
        if (a <= 0.01f) return;
        gg.pose().pushPose();
        gg.pose().translate(cx, cy, 0);
        gg.pose().mulPose(Axis.ZP.rotationDegrees(rotDeg));
        gg.pose().scale(sc, sc, 1f);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        gg.setColor(r, g, b, a);
        gg.blit(headTex(), -hw / 2, -hh / 2, hw, hh, 0f, 0f, HEAD_W, HEAD_H, HEAD_W, HEAD_H);
        gg.setColor(1f, 1f, 1f, 1f);
        gg.pose().popPose();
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
                float x0 = W * (0.08f + 0.84f * r.nextFloat());
                float x1 = x0 + (r.nextFloat() - 0.5f) * W * 0.25f;
                float y1 = H * (0.55f + 0.45f * r.nextFloat());
                bolt(gg, x0, -5, x1, y1, r, true);
            }
            gg.fill(0, 0, W, H, argb(0.22f * (float) (1 - phase), 0.75f, 0.85f, 1f));
        }
    }

    private static void bolt(GuiGraphics gg, float x0, float y0, float x1, float y1, Random r, boolean branch) {
        int n = 14;
        float[] xs = new float[n + 1], ys = new float[n + 1];
        float span = (float) Math.hypot(x1 - x0, y1 - y0);
        for (int i = 0; i <= n; i++) {
            float f = i / (float) n;
            float j = (i == 0 || i == n) ? 0 : (r.nextFloat() - 0.5f) * span * 0.14f;
            xs[i] = x0 + (x1 - x0) * f + j;
            ys[i] = y0 + (y1 - y0) * f;
        }
        for (int i = 0; i < n; i++) {
            seg(gg, xs[i], ys[i], xs[i + 1], ys[i + 1], 14, 0x335577FF);
            seg(gg, xs[i], ys[i], xs[i + 1], ys[i + 1], 6, 0x77AACCFF);
            seg(gg, xs[i], ys[i], xs[i + 1], ys[i + 1], 2, 0xFFFFFFFF);
        }
        if (branch) {
            int m = 5 + r.nextInt(4);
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
        int slices = 14;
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
        int s;
        if (timerUp) {
            s = (int) el;
        } else {
            double rem = timerTotal - el;
            if (rem <= 0) { timerOn = false; timerFinished = true; finishedNs = now; snd("beep_end", 1f, 1f); return; }
            s = (int) Math.ceil(rem);
        }
        if (!timerUp && s <= 5 && s != lastBeep) { lastBeep = s; snd("beep", 1f, s == 1 ? 1.5f : 1f); }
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
