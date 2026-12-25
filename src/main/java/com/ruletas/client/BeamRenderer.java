package com.ruletas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.ruletas.RuletasMod;
import com.ruletas.entity.SacBeamEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/** Los dos rayos del sacrificado: haces rojos con núcleo blanco que suben al cielo, con textura propia que fluye hacia arriba. */
public class BeamRenderer extends EntityRenderer<SacBeamEntity> {
    private static final ResourceLocation BEAM = ResourceLocation.fromNamespaceAndPath(RuletasMod.ID, "textures/entity/beam.png");
    private static final ResourceLocation FLASH = ResourceLocation.fromNamespaceAndPath(RuletasMod.ID, "textures/entity/nuke_flash.png");
    private static final int FULL = 15728880;
    private static final float EYE_Y = 1.30f;          // altura de los ojos arrodillado (1,62 - 0,32)
    private static final float HEIGHT = 120f;

    public BeamRenderer(EntityRendererProvider.Context ctx) { super(ctx); }

    @Override public ResourceLocation getTextureLocation(SacBeamEntity e) { return BEAM; }

    @Override public boolean shouldRender(SacBeamEntity e, Frustum f, double x, double y, double z) { return true; }

    private static int argb(float a, float r, float g, float b) {
        return (Math.round(c01(a) * 255) << 24) | (Math.round(c01(r) * 255) << 16) | (Math.round(c01(g) * 255) << 8) | Math.round(c01(b) * 255);
    }
    private static float c01(float v) { return Math.max(0f, Math.min(1f, v)); }

    @Override
    public void render(SacBeamEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        float age = e.tickCount + pt;                                       // ticks
        float fadeIn = c01(age / 12f), fadeOut = c01((SacBeamEntity.LIFE - age) / 14f);
        float a = fadeIn * fadeOut;
        if (a <= 0.01f) return;
        // latido en cada golpe del audio: el haz se ensancha y se reduce
        float flare = 0f;
        for (int p : SacBeamEntity.PULSES) if (age >= p) flare = Math.max(flare, (float) Math.exp(-(age - p) / 5.0));
        float w = 1f + 1.1f * flare;
        float t = age / 20f;

        double yr = Math.toRadians(e.getYRot());
        float rx = (float) Math.cos(yr) * 0.14f, rz = (float) Math.sin(yr) * 0.14f;     // un ojo a cada lado

        for (int side = -1; side <= 1; side += 2) {
            ps.pushPose();
            ps.translate(rx * side, EYE_Y, rz * side);
            // resplandor exterior
            Mesh.tube(ps, buf.getBuffer(RenderType.entityTranslucentEmissive(BEAM)), 0.75f * w, 0.95f * w, HEIGHT, 14, 16, 2f, 22f, t * 0.2f, -t * 6f,
                    argb(0.55f * a, 1f, 0.2f, 0.15f), argb(0.25f * a, 1f, 0.35f, 0.2f), FULL, 0.06f, t * 4f);
            // haz rojo
            Mesh.tube(ps, buf.getBuffer(RenderType.entityTranslucentEmissive(BEAM)), 0.42f * w, 0.5f * w, HEIGHT, 12, 16, 1f, 26f, 0f, -t * 9f,
                    argb(0.9f * a, 1f, 0.45f, 0.4f), argb(0.6f * a, 1f, 0.55f, 0.45f), FULL, 0.04f, t * 6f);
            // núcleo blanco
            Mesh.tube(ps, buf.getBuffer(RenderType.entityTranslucentEmissive(BEAM)), 0.17f * w, 0.2f * w, HEIGHT, 8, 12, 1f, 30f, 0.4f, -t * 14f,
                    argb(1f * a, 1f, 1f, 1f), argb(0.8f * a, 1f, 0.9f, 0.9f), FULL, 0f, 0f);
            // destello en la base (el ojo)
            Mesh.ellipsoid(ps, buf.getBuffer(RenderType.entityTranslucentEmissive(FLASH)), 0.9f * w, 0.9f * w, 0.9f * w, 8, 12, 1f, 1f, 0f, 0f,
                    argb(0.9f * a, 1f, 0.5f, 0.4f), FULL, 0f, 0f);
            ps.popPose();
        }
        // halo grande sobre el jugador, más fuerte en cada golpe
        ps.pushPose();
        ps.translate(0, 1.1f, 0);
        float hr = 2.2f + 3.2f * flare;
        Mesh.ellipsoid(ps, buf.getBuffer(RenderType.entityTranslucentEmissive(FLASH)), hr, hr * 1.3f, hr, 10, 16, 1f, 1f, 0f, 0f,
                argb((0.18f + 0.4f * flare) * a, 1f, 0.35f, 0.25f), FULL, 0f, 0f);
        ps.popPose();
    }
}
