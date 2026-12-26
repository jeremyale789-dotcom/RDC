package com.ruletas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ruletas.RuletasMod;
import com.ruletas.entity.SacBeamEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import org.joml.Quaternionf;

/**
 * El rayo del sacrificado, como en la referencia (Cíclope arrodillado): una masa cegadora blanco-amarilla que sale de los ojos
 * y se abre hacia el cielo, rodeada de llamas naranjas y una corona roja turbulenta; anillos de calor que suben por el haz,
 * humo oscuro que se abre a los lados y fuego en el suelo. Sale exactamente del punto medio entre los ojos (KneelPose.eye)
 * y sigue la dirección de la mirada. Geometría y texturas propias, sin partículas.
 */
public class BeamRenderer extends EntityRenderer<SacBeamEntity> {
    private static final ResourceLocation BEAM = ResourceLocation.fromNamespaceAndPath(RuletasMod.ID, "textures/entity/beam.png");
    private static final ResourceLocation FIRE = ResourceLocation.fromNamespaceAndPath(RuletasMod.ID, "textures/entity/nuke_fire.png");
    private static final ResourceLocation SMOKE = ResourceLocation.fromNamespaceAndPath(RuletasMod.ID, "textures/entity/nuke_smoke.png");
    private static final ResourceLocation FLASH = ResourceLocation.fromNamespaceAndPath(RuletasMod.ID, "textures/entity/nuke_flash.png");
    private static final ResourceLocation SHOCK = ResourceLocation.fromNamespaceAndPath(RuletasMod.ID, "textures/entity/nuke_shock.png");
    private static final int FULL = 15728880;
    private static final float LEN = 140f;

    public BeamRenderer(EntityRendererProvider.Context ctx) { super(ctx); }

    @Override public ResourceLocation getTextureLocation(SacBeamEntity e) { return BEAM; }

    @Override public boolean shouldRender(SacBeamEntity e, Frustum f, double x, double y, double z) { return true; }

    private static float c01(float v) { return Math.max(0f, Math.min(1f, v)); }
    private static int argb(float a, float r, float g, float b) {
        return (Math.round(c01(a) * 255) << 24) | (Math.round(c01(r) * 255) << 16) | (Math.round(c01(g) * 255) << 8) | Math.round(c01(b) * 255);
    }
    private static RenderType fire() { return RenderType.entityTranslucentEmissive(FIRE); }
    private static RenderType smoke() { return RenderType.entityTranslucentEmissive(SMOKE); }
    private static RenderType flash() { return RenderType.entityTranslucentEmissive(FLASH); }
    private static RenderType beam() { return RenderType.entityTranslucentEmissive(BEAM); }
    private static RenderType shock() { return RenderType.entityTranslucentEmissive(SHOCK); }

    @Override
    public void render(SacBeamEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        float age = e.tickCount + pt;                                       // ticks
        float a = c01(age / 14f) * c01((SacBeamEntity.LIFE - age) / 16f);
        if (a <= 0.01f) return;
        float flare = 0f;                                                   // latido en cada golpe del audio
        for (int p : SacBeamEntity.PULSES) if (age >= p) flare = Math.max(flare, (float) Math.exp(-(age - p) / 6.0));
        float w = 1f + 0.8f * flare;
        float t = age / 20f;

        float yawRad = (float) Math.toRadians(e.getYRot());
        float fx = (float) -Math.sin(yawRad), fz = (float) Math.cos(yawRad);          // adelante del jugador
        float rx = (float) Math.cos(yawRad), rz = (float) Math.sin(yawRad);           // derecha

        float[] eyeR = KneelPose.eye(1), eyeL = KneelPose.eye(-1);
        float cx = 0.5f * (eyeR[0] + eyeL[0]), cy = eyeR[1], cf = eyeR[2];            // punto medio entre los ojos (lateral = 0)
        float[] g = KneelPose.gaze();
        float gx = fx * g[0], gy = g[1], gz = fz * g[0];                              // dirección de la mirada

        ps.pushPose();

        // ===== humo oscuro que se abre a los lados (como las "alas" de la referencia) y fuego en el suelo
        ps.pushPose();
        ps.mulPose(Axis.YP.rotation(-yawRad));                                        // eje X local = lateral del jugador
        for (int side = -1; side <= 1; side += 2) {
            ps.pushPose();
            ps.translate(side * (11f + 6f * flare), 24f, 0f);
            ps.mulPose(Axis.ZP.rotationDegrees(side * -24f));
            Mesh.ellipsoid(ps, buf.getBuffer(smoke()), 22f, 5f + 2f * flare, 11f, 12, 24, 3f, 1.2f, side * t * 0.03f, -t * 0.12f,
                    argb(0.5f * a, 0.42f, 0.1f, 0.06f), FULL, 0.14f, t + side);
            ps.translate(side * 12f, 7f, 0f);
            Mesh.ellipsoid(ps, buf.getBuffer(smoke()), 15f, 3.5f, 8f, 10, 20, 3f, 1.2f, -t * 0.02f, -t * 0.1f,
                    argb(0.38f * a, 0.5f, 0.14f, 0.08f), FULL, 0.16f, t * 1.2f + side);
            ps.popPose();
            // llamaradas a los costados del arrodillado
            ps.pushPose();
            ps.translate(side * (3.6f + 0.4f * (float) Math.sin(t * 6f)), 1.6f, 0.5f);
            float fh = 2.2f + 0.7f * (float) Math.sin(t * 9f + side) + 0.8f * flare;
            Mesh.ellipsoid(ps, buf.getBuffer(fire()), 1.7f, fh, 1.7f, 10, 14, 1.5f, 2f, side * 0.2f, -t * 1.5f,
                    argb(0.85f * a, 1f, 0.7f, 0.3f), FULL, 0.16f, t * 3f + side);
            ps.popPose();
        }
        ps.popPose();
        // brillo de brasas en el suelo alrededor del jugador
        Mesh.ring(ps, buf.getBuffer(fire()), 0f, 6.5f, 0.12f, 28, 3f, 3f, t * 0.1f, argb(0.55f * a * (0.8f + 0.2f * (float) Math.sin(t * 7f)), 1f, 0.45f, 0.15f), FULL);
        Mesh.ring(ps, buf.getBuffer(shock()), 0f, 9f + 24f * flare, 0.18f, 36, 8f, 1f, -t * 0.3f, argb(0.7f * flare * a, 1f, 0.8f, 0.55f), FULL);   // onda de suelo en cada golpe

        // ===== el haz, desde el punto medio entre los ojos y a lo largo de la mirada
        ps.translate(fx * cf + rx * cx, cy, fz * cf + rz * cx);
        ps.pushPose();
        ps.mulPose(new Quaternionf().rotationTo(0f, 1f, 0f, gx, gy, gz));            // el eje Y local apunta donde mira

        // corona roja turbulenta (muy ancha, se desvanece arriba)
        Mesh.tube(ps, buf.getBuffer(smoke()), 1.0f * w, 24f * w, LEN, 32, 22, 2f, 9f, t * 0.05f, -t * 1.1f,
                argb(0.55f * a, 1f, 0.28f, 0.1f), argb(0.02f * a, 0.5f, 0.08f, 0.05f), FULL, 0.2f, t * 1.5f);
        // llamas naranjas
        Mesh.tube(ps, buf.getBuffer(fire()), 0.75f * w, 12.5f * w, LEN * 0.8f, 32, 20, 2f, 8f, -t * 0.04f, -t * 1.6f,
                argb(0.75f * a, 1f, 0.6f, 0.22f), argb(0.04f * a, 1f, 0.3f, 0.08f), FULL, 0.14f, t * 2f);
        // masa blanco-amarilla muy caliente
        Mesh.tube(ps, buf.getBuffer(beam()), 0.5f * w, 6.4f * w, LEN * 0.65f, 28, 18, 1.5f, 10f, 0.2f, -t * 2.4f,
                argb(0.97f * a, 1f, 0.97f, 0.82f), argb(0.08f * a, 1f, 0.75f, 0.35f), FULL, 0.1f, t * 3f);
        // núcleo blanco fino que casi no se ensancha
        Mesh.tube(ps, buf.getBuffer(beam()), 0.24f * w, 1.9f * w, LEN * 0.9f, 20, 18, 1f, 14f, 0.4f, -t * 4f,
                argb(1f * a, 1f, 1f, 1f), argb(0.55f * a, 1f, 0.92f, 0.85f), FULL, 0.05f, t * 4f);

        // anillos de calor que suben por el haz
        for (int i = 0; i < 4; i++) {
            float h = (t * 16f + i * (LEN / 4f)) % (LEN * 0.9f);
            float rr = 1.6f + h * 0.19f * w;
            float fa = a * (1f - h / (LEN * 0.9f)) * 0.55f;
            ps.pushPose();
            ps.translate(0, h, 0);
            Mesh.torus(ps, buf.getBuffer(flash()), rr, 0.5f + h * 0.025f, 36, 8, 5f, 1f, 0f, -t, argb(fa, 1f, 0.55f, 0.25f), FULL);
            ps.popPose();
        }
        ps.popPose();

        // ===== destello cegador en los ojos (sin orientar): dos focos pequeños y un halo grande
        for (int side = -1; side <= 1; side += 2) {
            float[] ey = KneelPose.eye(side);
            ps.pushPose();
            ps.translate(ey[0] * rx - cx * rx + ey[0] * 0f, 0f, ey[0] * rz - cx * rz);   // desplaza al ojo desde el punto medio (lateral)
            float er = 0.5f + 0.35f * flare;
            Mesh.ellipsoid(ps, buf.getBuffer(flash()), er, er, er, 8, 12, 1f, 1f, 0f, 0f, argb(a, 1f, 0.95f, 0.85f), FULL, 0f, 0f);
            ps.popPose();
        }
        float gr = (2.4f + 3.5f * flare) * (0.9f + 0.1f * (float) Math.sin(t * 17f));
        Mesh.ellipsoid(ps, buf.getBuffer(flash()), gr, gr, gr, 12, 18, 1f, 1f, 0f, 0f, argb(0.85f * a, 1f, 0.9f, 0.6f), FULL, 0f, 0f);
        Mesh.ellipsoid(ps, buf.getBuffer(flash()), gr * 2.4f, gr * 2.4f, gr * 2.4f, 12, 18, 1f, 1f, 0f, 0f, argb(0.3f * a, 1f, 0.55f, 0.25f), FULL, 0f, 0f);
        ps.popPose();
    }
}
