package com.ruletas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ruletas.RuletasMod;
import com.ruletas.entity.NukeEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/**
 * La explosión, con geometría real y texturas propias (sin partículas):
 * pilar de luz y destello, bola de fuego con núcleo blanco, tallo con vórtices, hongo de fuego y humo hecho de bolsas que se
 * hinchan, falda de polvo a ras de suelo, escombros de roca que vuelan en parábola, brillo de magma en el cráter y una
 * onda expansiva de doble frente que llega a 200 bloques.
 */
public class NukeRenderer extends EntityRenderer<NukeEntity> {
    private static final ResourceLocation FIRE = tex("entity/nuke_fire"), SMOKE = tex("entity/nuke_smoke"), FLASH = tex("entity/nuke_flash"),
            SHOCK = tex("entity/nuke_shock"), ROCK = tex("block/meteorito");
    private static final float SHOCK_R = 200f, SHOCK_SPEED = 4.0f;   // bloques por tick: 200 bloques en 50 ticks
    private static final int FULL = 15728880;

    public NukeRenderer(EntityRendererProvider.Context ctx) { super(ctx); }

    private static ResourceLocation tex(String n) { return ResourceLocation.fromNamespaceAndPath(RuletasMod.ID, "textures/" + n + ".png"); }

    @Override public ResourceLocation getTextureLocation(NukeEntity e) { return FIRE; }

    @Override
    public boolean shouldRender(NukeEntity e, Frustum f, double x, double y, double z) { return true; }   // enorme: nunca se descarta

    private static float c01(float v) { return Math.max(0f, Math.min(1f, v)); }
    private static int argb(float a, float r, float g, float b) {
        return (Math.round(c01(a) * 255) << 24) | (Math.round(c01(r) * 255) << 16) | (Math.round(c01(g) * 255) << 8) | Math.round(c01(b) * 255);
    }
    private static float smooth(float x) { x = c01(x); return x * x * (3 - 2 * x); }
    /** Número "aleatorio" estable en [0,1) para el índice i y una sal. */
    private static float rnd(int i, int salt) {
        double v = Math.sin(i * 12.9898 + salt * 78.233) * 43758.5453;
        return (float) (v - Math.floor(v));
    }

    private static RenderType fire() { return RenderType.entityTranslucentEmissive(FIRE); }
    private static RenderType smoke() { return RenderType.entityTranslucentEmissive(SMOKE); }
    private static RenderType flash() { return RenderType.entityTranslucentEmissive(FLASH); }
    private static RenderType shock() { return RenderType.entityTranslucentEmissive(SHOCK); }

    @Override
    public void render(NukeEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        float tk = e.tickCount + pt;
        float t = tk / 20f;                                       // segundos
        float fade = 1f - smooth((t - 11f) / 5f);                // todo se desvanece entre los 11 y los 16 s
        if (fade <= 0.01f) return;
        float size = e.size();
        ps.pushPose();
        ps.pushPose();
        ps.scale(size, size, size);                              // el cráter (y la explosión) crecen 1,5 bloques de radio por minuto

        // ===== destello (0 - 1,4 s)
        if (t < 1.4f) {
            float a = 1f - smooth(t / 1.4f);
            float r = 10f + 46f * smooth(t / 0.55f);
            ps.pushPose(); ps.translate(0, r * 0.35f, 0);
            Mesh.ellipsoid(ps, buf.getBuffer(flash()), r, r, r, 14, 20, 1f, 1f, 0f, 0f, argb(a, 1f, 1f, 1f), FULL, 0f, 0f);
            ps.popPose();
        }

        // ===== bola de fuego (0 - 6,5 s): capa exterior que se enfría + núcleo blanco + bultos en la superficie
        if (t < 6.5f) {
            float r = 9f + 20f * (1f - (float) Math.exp(-t * 1.6f));
            float a = (1f - smooth((t - 3.5f) / 3f)) * fade;
            float heat = 1f - smooth(t / 5f * 1.4f);
            float cy = r * 0.75f + t * 3f;
            ps.pushPose(); ps.translate(0, cy, 0);
            Mesh.ellipsoid(ps, buf.getBuffer(fire()), r * 1.15f, r * 0.9f, r * 1.15f, 22, 30, 2f, 1.5f, t * 0.12f, -t * 0.35f,
                    argb(a, 1f, 0.55f + 0.45f * heat, 0.25f + 0.75f * heat * heat), FULL, 0.08f, t);
            Mesh.ellipsoid(ps, buf.getBuffer(fire()), r * 0.62f, r * 0.55f, r * 0.62f, 16, 22, 1.5f, 1.2f, -t * 0.2f, t * 0.5f,
                    argb(a * (0.4f + 0.5f * heat), 1f, 0.95f, 0.75f), FULL, 0.1f, t * 1.4f);
            for (int i = 0; i < 7; i++) {                          // bultos que hierven en la superficie
                float ang = rnd(i, 1) * 6.2832f + t * 0.3f, el = (rnd(i, 2) - 0.3f) * 1.6f;
                float br = r * (0.28f + 0.14f * rnd(i, 3)) * (0.8f + 0.3f * (float) Math.sin(t * 3 + i));
                ps.pushPose();
                ps.translate((float) Math.cos(ang) * r * 0.85f * (float) Math.cos(el * 0.6f), el * r * 0.45f, (float) Math.sin(ang) * r * 0.85f * (float) Math.cos(el * 0.6f));
                Mesh.ellipsoid(ps, buf.getBuffer(fire()), br, br, br, 10, 14, 1.5f, 1.5f, i * 0.31f, -t * 0.4f,
                        argb(a * 0.85f, 1f, 0.6f + 0.35f * heat, 0.2f + 0.5f * heat), FULL, 0.1f, t * 2f + i);
                ps.popPose();
            }
            ps.popPose();
        }

        // ===== tallo (desde 0,3 s): columna de bolsas de fuego y humo apiladas y ondulantes (no un cilindro)
        float stemH = Math.min(78f, Math.max(0f, (t - 0.3f) * 16f));
        if (stemH > 1f) {
            float aStem = c01((t - 0.3f) / 0.8f) * fade;
            float glow = 1f - smooth((t - 1f) / 6f);
            int n = 26;
            for (int i = 0; i < n; i++) {
                float f = i / (float) (n - 1);
                float yy = f * stemH;
                float sx = (float) Math.sin(t * 0.8f + f * 5.5f) * 2.6f * f, sz = (float) Math.cos(t * 0.65f + f * 4.1f) * 2.6f * f;
                float rr = (3.4f + 8.8f * f * f + 2.4f * rnd(i, 21)) * (0.92f + 0.1f * (float) Math.sin(t * 1.7f + i));
                ps.pushPose(); ps.translate(sx, yy, sz);
                Mesh.ellipsoid(ps, buf.getBuffer(smoke()), rr * 1.3f, rr * 0.95f, rr * 1.3f, 10, 18, 1.5f, 1.5f, i * 0.17f, -t * 0.2f,
                        argb(aStem * 0.8f, 0.55f - 0.2f * f, 0.5f - 0.2f * f, 0.47f - 0.19f * f), FULL, 0.16f, t + i);
                float hot = glow * (1f - f * 0.55f);
                if (hot > 0.03f)
                    Mesh.ellipsoid(ps, buf.getBuffer(fire()), rr * 0.9f, rr * 0.72f, rr * 0.9f, 8, 14, 1.5f, 1.5f, i * 0.3f, -t * 0.5f,
                            argb(aStem * hot, 1f, 0.6f, 0.2f), FULL, 0.14f, t * 1.3f + i);
                ps.popPose();
            }
            // anillos de vórtice que suben girando
            for (int i = 0; i < 4; i++) {
                float hh = ((t * 9f + i * 19f) % Math.max(10f, stemH));
                float rr = 7f + 5f * (hh / Math.max(1f, stemH));
                ps.pushPose(); ps.translate(0, hh, 0); ps.mulPose(Axis.YP.rotationDegrees(t * 40f + i * 90f));
                Mesh.torus(ps, buf.getBuffer(smoke()), rr, 1.8f, 28, 8, 3f, 1f, 0f, -t * 0.3f,
                        argb(aStem * 0.55f * (1f - hh / Math.max(1f, stemH) * 0.5f), 0.6f, 0.55f, 0.5f), FULL);
                ps.popPose();
            }
        }

        // ===== hongo (desde 2 s): sombrero de fuego que se enfría a humo, hecho de bolsas que se hinchan + anillo de rodadura
        if (t > 2f) {
            float g = smooth((t - 2f) / 4f);
            float cy = stemH + 8f * g;
            float rx = 12f + 22f * g + (t > 6f ? Math.min(10f, (t - 6f) * 1.6f) : 0f);
            float cool = smooth((t - 3f) / 7f);
            ps.pushPose(); ps.translate(0, cy, 0);
            Mesh.ellipsoid(ps, buf.getBuffer(fire()), rx, rx * 0.46f, rx, 20, 32, 3f, 1.6f, t * 0.03f, -t * 0.25f,
                    argb((1f - cool) * fade, 1f, 0.55f, 0.18f), FULL, 0.06f, t);
            Mesh.ellipsoid(ps, buf.getBuffer(smoke()), rx * 1.04f, rx * 0.5f, rx * 1.04f, 20, 32, 3f, 1.6f, -t * 0.02f, -t * 0.18f,
                    argb((0.25f + 0.7f * cool) * fade * g, 0.62f - 0.25f * cool, 0.55f - 0.25f * cool, 0.5f - 0.22f * cool), FULL, 0.06f, t * 0.9f);
            // bolsas (coliflor) alrededor del borde y arriba
            for (int i = 0; i < 16; i++) {
                float ang = (i / 16f) * 6.2832f + t * 0.08f * (i % 2 == 0 ? 1 : -1);
                float rad = rx * (0.78f + 0.16f * rnd(i, 4));
                float yy = (rnd(i, 5) - 0.25f) * rx * 0.34f;
                float pr = rx * (0.24f + 0.12f * rnd(i, 6)) * (0.9f + 0.15f * (float) Math.sin(t * 1.5f + i));
                ps.pushPose();
                ps.translate((float) Math.cos(ang) * rad, yy, (float) Math.sin(ang) * rad);
                Mesh.ellipsoid(ps, buf.getBuffer(smoke()), pr, pr * 0.85f, pr, 10, 14, 1.5f, 1.5f, i * 0.2f, -t * 0.15f,
                        argb((0.3f + 0.6f * cool) * fade * g, 0.62f - 0.28f * cool, 0.55f - 0.26f * cool, 0.5f - 0.24f * cool), FULL, 0.12f, t + i);
                ps.popPose();
            }
            for (int i = 0; i < 7; i++) {                         // coronilla de fuego arriba mientras está caliente
                float ang = rnd(i, 7) * 6.2832f, rad = rx * 0.35f * rnd(i, 8);
                float pr = rx * (0.2f + 0.1f * rnd(i, 9));
                ps.pushPose();
                ps.translate((float) Math.cos(ang) * rad, rx * 0.2f + rnd(i, 10) * rx * 0.1f, (float) Math.sin(ang) * rad);
                Mesh.ellipsoid(ps, buf.getBuffer(fire()), pr, pr * 0.8f, pr, 10, 14, 1.5f, 1.5f, i * 0.4f, -t * 0.3f,
                        argb((1f - cool) * 0.9f * fade * g, 1f, 0.6f, 0.2f), FULL, 0.1f, t * 1.6f + i);
                ps.popPose();
            }
            Mesh.torus(ps, buf.getBuffer(smoke()), rx * 0.88f, rx * 0.26f, 32, 12, 4f, 1.2f, t * 0.05f, -t * 0.3f,
                    argb((0.35f + 0.5f * cool) * fade * g, 0.55f, 0.5f, 0.48f), FULL);
            ps.popPose();
        }

        // ===== falda de polvo a ras de suelo (0,3 - 11 s): toro que se expande + disco bajo de humo
        if (t > 0.3f) {
            float k = (t - 0.3f);
            float R = Math.min(85f, 10f + k * 22f);
            float a = (1f - smooth((t - 4f) / 7f)) * c01(k / 0.6f) * fade;
            ps.pushPose(); ps.translate(0, 2.5f, 0);
            Mesh.torus(ps, buf.getBuffer(smoke()), R, 5f + k * 1.1f, 40, 10, 8f, 1.5f, t * 0.04f, -t * 0.2f,
                    argb(a * 0.8f, 0.7f, 0.58f, 0.45f), FULL);
            Mesh.ellipsoid(ps, buf.getBuffer(smoke()), R * 0.92f, 3.5f, R * 0.92f, 8, 36, 6f, 1f, -t * 0.03f, 0f,
                    argb(a * 0.55f, 0.6f, 0.5f, 0.4f), FULL, 0.1f, t);
            ps.popPose();
        }

        // ===== escombros: rocas que salen despedidas en parábola (28 piezas)
        if (t < 7f) {
            for (int i = 0; i < 28; i++) {
                float ang = rnd(i, 11) * 6.2832f;
                float hs = 18f + 38f * rnd(i, 12);                 // velocidad horizontal (bloques/s)
                float vy = 34f + 46f * rnd(i, 13);                 // velocidad vertical
                float x = (float) Math.cos(ang) * hs * t, z = (float) Math.sin(ang) * hs * t;
                float y = 2f + vy * t - 0.5f * 38f * t * t;        // gravedad exagerada 38 b/s²
                if (y < 0.5f) continue;
                float s = 0.7f + 1.1f * rnd(i, 14);
                ps.pushPose();
                ps.translate(x, y, z);
                ps.mulPose(Axis.XP.rotationDegrees(t * 260f * (rnd(i, 15) + 0.4f)));
                ps.mulPose(Axis.ZP.rotationDegrees(t * 180f * (rnd(i, 16) + 0.3f)));
                Mesh.ellipsoid(ps, buf.getBuffer(RenderType.entityCutoutNoCull(ROCK)), s, s * 0.8f, s * 0.9f, 7, 10, 1.5f, 1.5f, 0f, 0f,
                        0xFFFFFFFF, FULL, 0.25f, i);
                float glowA = (1f - smooth(t / 2.5f)) * 0.8f;          // las rocas recién salidas están al rojo vivo
                if (glowA > 0.02f)
                    Mesh.ellipsoid(ps, buf.getBuffer(fire()), s * 1.5f, s * 1.3f, s * 1.5f, 7, 10, 1f, 1f, t, 0f, argb(glowA, 1f, 0.6f, 0.2f), FULL, 0.1f, i + t);
                ps.popPose();
            }
        }

        // ===== brillo del cráter (0,5 - 14 s): disco de magma en el suelo que palpita y se apaga
        if (t > 0.5f) {
            float a = (1f - smooth((t - 6f) / 8f)) * c01((t - 0.5f) / 0.5f);
            float pul = 0.8f + 0.2f * (float) Math.sin(t * 5f);
            Mesh.ring(ps, buf.getBuffer(fire()), 0f, 17f, 0.35f, 36, 3f, 3f, t * 0.05f, argb(a * 0.8f * pul, 1f, 0.7f, 0.35f), FULL);
            Mesh.ring(ps, buf.getBuffer(fire()), 17f, 26f, 0.3f, 36, 4f, 1f, -t * 0.05f, argb(a * 0.4f * pul, 1f, 0.45f, 0.15f), FULL);
        }

        ps.popPose();                                            // fin del grupo escalado: la onda no depende del tamaño del cráter

        // ===== onda expansiva: domo bajo de polvo + anillo plano + frente brillante, hasta 200 bloques
        float sr = tk * SHOCK_SPEED;
        if (sr > 1f && sr < SHOCK_R + 40f) {
            float a = (1f - smooth((sr - 90f) / 130f)) * Math.min(1f, sr / 12f);
            float domeH = Math.min(sr * 0.30f, 55f);
            Mesh.ellipsoid(ps, buf.getBuffer(shock()), sr, domeH, sr, 12, 56, 14f, 2f, -t * 0.2f, 0f, argb(a * 0.35f, 1f, 0.88f, 0.7f), FULL, 0f, 0f);
            Mesh.ellipsoid(ps, buf.getBuffer(shock()), sr * 0.72f, domeH * 0.7f, sr * 0.72f, 10, 48, 12f, 2f, t * 0.15f, 0f, argb(a * 0.22f, 0.95f, 0.75f, 0.55f), FULL, 0f, 0f);
            Mesh.ring(ps, buf.getBuffer(shock()), Math.max(0f, sr - 22f), sr, 0.25f, 72, 12f, 1.2f, t * 0.2f, argb(a * 0.8f, 1f, 0.85f, 0.65f), FULL);
            Mesh.ring(ps, buf.getBuffer(flash()), Math.max(0f, sr - 4f), sr, 0.4f, 72, 1f, 1f, 0f, argb(a * 0.75f, 1f, 0.95f, 0.8f), FULL);
        }
        ps.popPose();
    }
}
