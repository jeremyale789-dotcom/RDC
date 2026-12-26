package com.ruletas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.ruletas.RuletasMod;
import com.ruletas.entity.MeteorEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import org.joml.Quaternionf;

/**
 * Meteorito en vuelo: roca irregular con grietas de lava que gira, núcleo fundido, halo de fuego y una cola enorme
 * (llamas + humo) que apunta hacia atrás. Todo geometría con texturas propias, sin partículas.
 */
public class MeteorRenderer extends EntityRenderer<MeteorEntity> {
    private static final ResourceLocation ROCK = ResourceLocation.fromNamespaceAndPath(RuletasMod.ID, "textures/block/meteorito.png");
    private static final ResourceLocation TAIL = ResourceLocation.fromNamespaceAndPath(RuletasMod.ID, "textures/entity/meteor_tail.png");
    private static final ResourceLocation FIRE = ResourceLocation.fromNamespaceAndPath(RuletasMod.ID, "textures/entity/nuke_fire.png");
    private static final ResourceLocation SMOKE = ResourceLocation.fromNamespaceAndPath(RuletasMod.ID, "textures/entity/nuke_smoke.png");
    private static final ResourceLocation FLASH = ResourceLocation.fromNamespaceAndPath(RuletasMod.ID, "textures/entity/nuke_flash.png");
    private static final int FULL = 15728880;

    public MeteorRenderer(EntityRendererProvider.Context ctx) { super(ctx); }

    @Override public ResourceLocation getTextureLocation(MeteorEntity e) { return FIRE; }

    @Override public boolean shouldRender(MeteorEntity e, Frustum f, double x, double y, double z) { return true; }

    private static int argb(float a, float r, float g, float b) {
        return (Math.round(c01(a) * 255) << 24) | (Math.round(c01(r) * 255) << 16) | (Math.round(c01(g) * 255) << 8) | Math.round(c01(b) * 255);
    }
    private static float c01(float v) { return Math.max(0f, Math.min(1f, v)); }

    @Override
    public void render(MeteorEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        float t = (e.tickCount + pt) / 20f;
        // dirección de vuelo a partir de la rotación que le pone el servidor (look vector); la cola va al revés
        double yr = Math.toRadians(e.getYRot()), xr = Math.toRadians(e.getXRot());
        float ux = (float) (Math.sin(yr) * Math.cos(xr)), uy = (float) Math.sin(xr), uz = (float) -(Math.cos(yr) * Math.cos(xr));
        float pulse = 0.88f + 0.12f * (float) Math.sin(t * 22f);

        ps.pushPose();
        ps.translate(0, 1.0, 0);                                           // el centro del meteorito (la caja mide 2)
        float sz = e.size();
        ps.scale(sz, sz, sz);                                              // crece 1,5 bloques de radio por minuto

        // ---- cola: se dibuja orientada hacia atrás (el eje Y local apunta contra la velocidad)
        ps.pushPose();
        ps.mulPose(new Quaternionf().rotationTo(0f, 1f, 0f, ux, uy, uz));
        // humo largo y oscuro
        Mesh.tube(ps, buf.getBuffer(RenderType.entityTranslucentEmissive(SMOKE)), 3.6f, 1.2f, 85f, 14, 12, 1.2f, 6f, 0f, -t * 0.6f,
                argb(0.55f, 0.35f, 0.3f, 0.28f), argb(0f, 0.2f, 0.2f, 0.2f), FULL, 0.14f, t * 2f);
        // llamas exteriores naranjas
        Mesh.tube(ps, buf.getBuffer(RenderType.entityTranslucentEmissive(TAIL)), 3.5f * pulse, 0.3f, 48f, 16, 14, 1f, 4f, 0f, -t * 2.4f,
                argb(0.95f, 1f, 0.75f, 0.3f), argb(0f, 1f, 0.3f, 0.05f), FULL, 0.12f, t * 3f);
        // llama interior amarilla muy caliente
        Mesh.tube(ps, buf.getBuffer(RenderType.entityTranslucentEmissive(TAIL)), 1.9f * pulse, 0.1f, 32f, 14, 12, 1f, 3f, 0.3f, -t * 3.4f,
                argb(1f, 1f, 0.95f, 0.7f), argb(0f, 1f, 0.6f, 0.15f), FULL, 0.1f, t * 4f);
        ps.popPose();

        // ---- halo de fuego y núcleo fundido
        Mesh.ellipsoid(ps, buf.getBuffer(RenderType.entityTranslucentEmissive(FLASH)), 5.2f, 5.2f, 5.2f, 12, 16, 1f, 1f, 0f, 0f,
                argb(0.5f * pulse, 1f, 0.7f, 0.35f), FULL, 0f, 0f);
        Mesh.ellipsoid(ps, buf.getBuffer(RenderType.entityTranslucentEmissive(FIRE)), 3.3f * pulse, 3.1f * pulse, 3.3f * pulse, 12, 18, 2f, 1.5f, t * 0.4f, -t * 0.9f,
                argb(0.75f, 1f, 0.8f, 0.5f), FULL, 0.12f, t * 3f);

        // ---- la roca: irregular, gira y tiene grietas de lava
        ps.pushPose();
        ps.mulPose(new Quaternionf().rotationXYZ(t * 1.1f, t * 1.7f, t * 0.6f));
        Mesh.ellipsoid(ps, buf.getBuffer(RenderType.entityCutoutNoCull(ROCK)), 2.4f, 2.1f, 2.3f, 10, 14, 3f, 2f, 0f, 0f,
                0xFFFFFFFF, FULL, 0.22f, 0f);
        ps.popPose();
        ps.popPose();
    }
}
