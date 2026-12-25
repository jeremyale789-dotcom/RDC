package com.ruletas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Generadores de geometría con ondulación (esferas, tubos, toros, anillos) para dibujar efectos reales sin partículas. */
final class Mesh {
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
