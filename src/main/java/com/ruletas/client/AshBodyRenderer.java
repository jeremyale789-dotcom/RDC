package com.ruletas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ruletas.RuletasMod;
import com.ruletas.entity.AshBodyEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Dibuja el cuerpo de ceniza: el modelo del jugador, arrodillado y de color ceniza, cada vez más transparente según el desgaste. */
public class AshBodyRenderer extends EntityRenderer<AshBodyEntity> {
    private static final ResourceLocation TEX = ResourceLocation.fromNamespaceAndPath(RuletasMod.ID, "textures/entity/ceniza_cuerpo.png");
    private final PlayerModel<AbstractClientPlayer> model;

    public AshBodyRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        model = new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER), false);
    }

    @Override public ResourceLocation getTextureLocation(AshBodyEntity e) { return TEX; }

    @Override
    public void render(AshBodyEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        float alpha = Math.max(0.06f, 1f - e.decay() / 1000f);
        float down = KneelPose.apply(model, 1f, 0f, 0f);
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(180f - e.getYRot()));
        ps.scale(-1f, -1f, 1f);
        ps.scale(0.9375f, 0.9375f, 0.9375f);
        ps.translate(0f, -1.501f + down, 0f);
        int a = Math.round(alpha * 255);
        model.renderToBuffer(ps, buf.getBuffer(RenderType.entityTranslucent(TEX)), light, OverlayTexture.NO_OVERLAY, (a << 24) | 0xFFFFFF);
        ps.popPose();
        super.render(e, yaw, pt, ps, buf, light);
    }
}
