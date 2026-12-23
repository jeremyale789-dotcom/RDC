package com.ruletas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ruletas.RuletasMod;
import com.ruletas.entity.NukeEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * Dibuja la explosión con geometría real (no partículas): destello, bola de fuego, tallo, hongo de fuego y humo,
 * y la onda expansiva (anillo + muro de polvo) que llega a 200 bloques. Todo con texturas propias y a máxima luz.
 */
public class NukeRenderer extends EntityRenderer<NukeEntity> {
    private static final ResourceLocation FIRE = tex("nuke_fire"), SMOKE = tex("nuke_smoke"), FLASH = tex("nuke_flash"), SHOCK = tex("nuke_shock");
    private static final float SHOCK_R = 200f, SHOCK_SPEED = 4.0f;   // bloques por tick: 200 bloques en 50 ticks
    private static final int FULL = 15728880;

    public NukeRenderer(EntityRendererProvider.Context ctx) { super(ctx); }

    private static ResourceLocation tex(String n) { return ResourceLocation.fromNamespaceAndPath(RuletasMod.ID, "textures/entity/" + n + ".png"); }

    @Override public ResourceLocation getTextureLocation(NukeEntity e) { return FIRE; }

    @Override
    public boolean shouldRender(NukeEntity e, Frustum f, double x, double y, double z) { return true; }   // enorme: nunca se descarta

    private static int argb(float a, float r, float g, float b) {
        return (Math.round(Mth01(a) * 255) << 24) | (Math.round(Mth01(r) * 255) << 16) | (Math.round(Mth01(g) * 255) << 8) | Math.round(Mth01(b) * 255);
    }
    private static float Mth01(float v) { return Math.max(0f, Math.min(1f, v)); }
    private static float smooth(float x) { x = Mth01(x); return x * x * (3 - 2 * x); }

    @Override
    public void render(NukeEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        float t = (e.tickCount + pt) / 20f;                      // segundos
        float fade = 1f - smooth((t - 11f) / 5f);                // todo se desvanece entre los 11 y los 16 s
        if (fade <= 0.01f) return;
        ps.pushPose();

        // ---- destello (0-0.9 s)
        if (t < 0.9f) {
            float a = 1f - smooth(t / 0.9f);
            float r = 8f + 40f * smooth(t / 0.5f);
            VertexConsumer vc = buf.getBuffer(RenderType.entityTranslucentEmissive(FLASH));
            ps.pushPose(); ps.translate(0, r * 0.35f, 0);
            Mesh.ellipsoid(ps, vc, r, r, r, 14, 20, 1f, 1f, 0f, 0f, argb(a, 1f, 1f, 1f), FULL, 0f, 0f);
            ps.popPose();
        }

        // ---- bola de fuego inicial (0-6 s): crece, sube y se enfría de blanco a rojo oscuro
        if (t < 6.5f) {
            float k = t / 6f;
            float r = 9f + 20f * (1f - (float) Math.exp(-t * 1.6f));
            float a = (1f - smooth((t - 3.5f) / 3f)) * fade;
            float heat = 1f - smooth(k * 1.4f);
            VertexConsumer vc = buf.getBuffer(RenderType.entityTranslucentEmissive(FIRE));
            ps.pushPose(); ps.translate(0, r * 0.75f + t * 3f, 0);
            Mesh.ellipsoid(ps, vc, r * 1.15f, r * 0.9f, r * 1.15f, 20, 28, 2f, 1.5f, t * 0.12f, -t * 0.35f,
                    argb(a, 1f, 0.55f + 0.45f * heat, 0.25f + 0.75f * heat * heat), FULL, 0.07f, t);
            ps.popPose();
        }

        // ---- tallo (desde 0,4 s): sube hasta 78 bloques; abajo brilla, arriba es humo
        float stemH = Math.min(78f, Math.max(0f, (t - 0.3f) * 16f));
        if (stemH > 1f) {
            float aStem = Math.min(1f, (t - 0.3f) / 0.8f) * fade;
            float glow = 1f - smooth((t - 1f) / 6f);
            VertexConsumer vcF = buf.getBuffer(RenderType.entityTranslucentEmissive(FIRE));
            VertexConsumer vcS = buf.getBuffer(RenderType.entityTranslucentEmissive(SMOKE));
            // núcleo incandescente
            Mesh.tube(ps, vcF, 4.5f, 7.5f, stemH, 20, 12, 1.2f, stemH / 14f, t * 0.05f, -t * 0.6f,
                    argb(aStem * glow, 1f, 0.75f, 0.35f), argb(aStem * glow * 0.85f, 1f, 0.45f, 0.12f), FULL, 0.08f, t);
            // capa de humo alrededor
            Mesh.tube(ps, vcS, 6.2f, 10.5f, stemH, 20, 12, 1.5f, stemH / 18f, -t * 0.04f, -t * 0.35f,
                    argb(aStem * 0.9f, 0.55f, 0.5f, 0.48f), argb(aStem * 0.85f, 0.32f, 0.3f, 0.3f), FULL, 0.09f, t);
        }

        // ---- hongo: sombrero de fuego que se enfría a humo + anillo de rodadura (desde 2,5 s)
        if (t > 2f) {
            float g = smooth((t - 2f) / 4f);
            float cy = stemH + 8f * g;
            float rx = 12f + 22f * g + (t > 6f ? Math.min(10f, (t - 6f) * 1.6f) : 0f);
            float cool = smooth((t - 3f) / 7f);
            VertexConsumer vcF = buf.getBuffer(RenderType.entityTranslucentEmissive(FIRE));
            VertexConsumer vcS = buf.getBuffer(RenderType.entityTranslucentEmissive(SMOKE));
            ps.pushPose(); ps.translate(0, cy, 0);
            Mesh.ellipsoid(ps, vcF, rx, rx * 0.46f, rx, 18, 30, 3f, 1.6f, t * 0.03f, -t * 0.25f,
                    argb((1f - cool) * fade, 1f, 0.55f, 0.18f), FULL, 0.06f, t);
            Mesh.ellipsoid(ps, vcS, rx * 1.04f, rx * 0.5f, rx * 1.04f, 18, 30, 3f, 1.6f, -t * 0.02f, -t * 0.18f,
                    argb((0.25f + 0.7f * cool) * fade * g, 0.62f - 0.25f * cool, 0.55f - 0.25f * cool, 0.5f - 0.22f * cool), FULL, 0.06f, t * 0.9f);
            // anillo de rodadura (donut) en el borde
            Mesh.torus(ps, vcS, rx * 0.88f, rx * 0.26f, 30, 12, 4f, 1.2f, t * 0.05f, -t * 0.3f,
                    argb((0.35f + 0.5f * cool) * fade * g, 0.55f, 0.5f, 0.48f), FULL);
            ps.popPose();
        }

        // ---- onda expansiva: anillo plano sobre el suelo + muro de polvo que crece hasta 200 bloques
        float sr = (e.tickCount + pt) * SHOCK_SPEED;
        if (sr > 1f && sr < SHOCK_R + 40f) {
            float a = (1f - smooth((sr - 90f) / 130f)) * Math.min(1f, sr / 12f);
            VertexConsumer vc = buf.getBuffer(RenderType.entityTranslucentEmissive(SHOCK));
            float wallH = 6f + Math.min(sr * 0.10f, 14f);
            Mesh.band(ps, vc, sr, wallH, 0.1f, 64, 10f, 1.5f, -t * 0.4f, 0f, argb(a * 0.9f, 1f, 0.82f, 0.62f), argb(0f, 1f, 0.8f, 0.6f), FULL);
            Mesh.ring(ps, vc, Math.max(0f, sr - 22f), sr, 0.25f, 64, 12f, 1.2f, t * 0.2f, argb(a * 0.8f, 1f, 0.85f, 0.65f), FULL);
        }
        ps.popPose();
    }

    /** Generadores de geometría con ondulación para que no parezca perfecta. */
    static final class Mesh {
        private Mesh() {}

        private static void v(VertexConsumer vc, PoseStack.Pose p, float x, float y, float z, float u, float vv, int col, int light, float nx, float ny, float nz) {
            vc.addVertex(p, x, y, z).setColor(col).setUv(u, vv).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
        }

        /** Elipsoide con radios rx/ry/rz; wobble = amplitud de la ondulación (0.07 = 7 %). */
        static void ellipsoid(PoseStack ps, VertexConsumer vc, float rx, float ry, float rz, int stacks, int slices,
                              float uRep, float vRep, float uOff, float vOff, int col, int light, float wobble, float time) {
            PoseStack.Pose p = ps.last();
            for (int i = 0; i < stacks; i++) {
                float p0 = (float) Math.PI * i / stacks, p1 = (float) Math.PI * (i + 1) / stacks;
                for (int j = 0; j < slices; j++) {
                    float t0 = (float) (2 * Math.PI * j / slices), t1 = (float) (2 * Math.PI * (j + 1) / slices);
                    float[][] pt = {{p0, t0}, {p1, t0}, {p1, t1}, {p0, t1}};
                    for (float[] q : pt) {
                        float w = 1f + wobble * (float) (Math.sin(q[1] * 3 + time * 1.7f) * Math.sin(q[0] * 5 + time * 1.3f));
                        float nx = (float) (Math.sin(q[0]) * Math.cos(q[1])), ny = (float) Math.cos(q[0]), nz = (float) (Math.sin(q[0]) * Math.sin(q[1]));
                        v(vc, p, nx * rx * w, ny * ry * w, nz * rz * w, uOff + uRep * q[1] / (float) (2 * Math.PI), vOff + vRep * q[0] / (float) Math.PI, col, light, nx, ny, nz);
                    }
                }
            }
        }

        /** Tronco de cono hueco (cilindro con radios distintos arriba y abajo), de y=0 a y=h. */
        static void tube(PoseStack ps, VertexConsumer vc, float rBot, float rTop, float h, int slices, int rings,
                         float uRep, float vRep, float uOff, float vOff, int colBot, int colTop, int light, float wobble, float time) {
            PoseStack.Pose p = ps.last();
            for (int i = 0; i < rings; i++) {
                float f0 = i / (float) rings, f1 = (i + 1) / (float) rings;
                for (int j = 0; j < slices; j++) {
                    float t0 = (float) (2 * Math.PI * j / slices), t1 = (float) (2 * Math.PI * (j + 1) / slices);
                    float[][] q = {{f0, t0}, {f1, t0}, {f1, t1}, {f0, t1}};
                    for (float[] c : q) {
                        float r = (rBot + (rTop - rBot) * c[0]) * (1f + wobble * (float) Math.sin(c[1] * 4 + c[0] * 9 - time * 2f));
                        float cx = (float) Math.cos(c[1]), cz = (float) Math.sin(c[1]);
                        v(vc, p, cx * r, c[0] * h, cz * r, uOff + uRep * c[1] / (float) (2 * Math.PI), vOff + vRep * c[0], lerp(colBot, colTop, c[0]), light, cx, 0f, cz);
                    }
                }
            }
        }

        /** Toro (donut) horizontal con radio mayor R y menor r. */
        static void torus(PoseStack ps, VertexConsumer vc, float R, float r, int slices, int sides, float uRep, float vRep, float uOff, float vOff, int col, int light) {
            PoseStack.Pose p = ps.last();
            for (int i = 0; i < slices; i++) {
                float a0 = (float) (2 * Math.PI * i / slices), a1 = (float) (2 * Math.PI * (i + 1) / slices);
                for (int j = 0; j < sides; j++) {
                    float b0 = (float) (2 * Math.PI * j / sides), b1 = (float) (2 * Math.PI * (j + 1) / sides);
                    float[][] q = {{a0, b0}, {a1, b0}, {a1, b1}, {a0, b1}};
                    for (float[] c : q) {
                        float cx = (float) (Math.cos(c[0]) * Math.cos(c[1])), cy = (float) Math.sin(c[1]), cz = (float) (Math.sin(c[0]) * Math.cos(c[1]));
                        float x = (float) Math.cos(c[0]) * R + cx * r, z = (float) Math.sin(c[0]) * R + cz * r;
                        v(vc, p, x, cy * r * 0.9f, z, uOff + uRep * c[0] / (float) (2 * Math.PI), vOff + vRep * c[1] / (float) (2 * Math.PI), col, light, cx, cy, cz);
                    }
                }
            }
        }

        /** Muro cilíndrico vertical (la onda de choque vista de lado): opaco abajo, transparente arriba. */
        static void band(PoseStack ps, VertexConsumer vc, float r, float h, float y0, int slices, float uRep, float vRep, float uOff, float vOff,
                         int colBot, int colTop, int light) {
            PoseStack.Pose p = ps.last();
            for (int j = 0; j < slices; j++) {
                float t0 = (float) (2 * Math.PI * j / slices), t1 = (float) (2 * Math.PI * (j + 1) / slices);
                float[][] q = {{0, t0}, {1, t0}, {1, t1}, {0, t1}};
                for (float[] c : q) {
                    float cx = (float) Math.cos(c[1]), cz = (float) Math.sin(c[1]);
                    v(vc, p, cx * r, y0 + c[0] * h, cz * r, uOff + uRep * c[1] / (float) (2 * Math.PI), vOff + vRep * c[0], c[0] == 0 ? colBot : colTop, light, cx, 0f, cz);
                }
            }
        }

        /** Anillo plano horizontal entre rInner y rOuter a la altura y. */
        static void ring(PoseStack ps, VertexConsumer vc, float rInner, float rOuter, float y, int slices, float uRep, float vRep, float uOff, int col, int light) {
            PoseStack.Pose p = ps.last();
            for (int j = 0; j < slices; j++) {
                float t0 = (float) (2 * Math.PI * j / slices), t1 = (float) (2 * Math.PI * (j + 1) / slices);
                float[][] q = {{rInner, t0, 0}, {rOuter, t0, 1}, {rOuter, t1, 1}, {rInner, t1, 0}};
                for (float[] c : q)
                    v(vc, p, (float) Math.cos(c[1]) * c[0], y, (float) Math.sin(c[1]) * c[0], uOff + uRep * c[1] / (float) (2 * Math.PI), vRep * c[2], col, light, 0f, 1f, 0f);
            }
        }

        private static int lerp(int a, int b, float f) {
            int aa = a >>> 24, ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
            int ba = b >>> 24, br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
            return (Math.round(aa + (ba - aa) * f) << 24) | (Math.round(ar + (br - ar) * f) << 16) | (Math.round(ag + (bg - ag) * f) << 8) | Math.round(ab + (bb - ab) * f);
        }
    }
}
