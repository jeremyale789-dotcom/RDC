package com.ruletas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.ruletas.RuletasMod;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Pose del jugador sacrificado: arrodillado, cabeza hacia el cielo y brazos abiertos hacia arriba
 * (lanzando rayos por los ojos). Se dibuja el modelo del jugador a mano mientras dura el evento.
 */
@Mod.EventBusSubscriber(modid = RuletasMod.ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class PoseEvents {
    private PoseEvents() {}

    @SubscribeEvent
    public static void onRenderPlayer(RenderPlayerEvent.Pre e) {
        Player pl = e.getEntity();
        if (!(pl instanceof AbstractClientPlayer p) || !SacrificeFx.isPosed(p.getUUID())) return;
        e.setCanceled(true);

        double t = SacrificeFx.time();                                       // negativo durante los 3 s de preparación
        float charge = (float) Math.max(0.0, Math.min(1.0, (t + SacrificeFx.PREP_SECONDS) / 2.5));   // la pose se arma en la preparación
        float drop = (float) Math.max(0.0, Math.min(1.0, (t - 28.5) / 1.5));  // hacia el final se desploma, agotado
        float k = charge * (1f - drop);
        float shake = (float) (Math.sin(t * 38) * 0.02 * charge);

        PlayerRenderer r = e.getRenderer();
        PlayerModel<AbstractClientPlayer> m = r.getModel();
        float down = KneelPose.apply(m, k, drop, shake);

        PoseStack ps = e.getPoseStack();
        ps.pushPose();
        float yaw = SacrificeFx.poseYaw();                                   // fijo: igual que el rayo y la cámara
        ps.mulPose(Axis.YP.rotationDegrees(180f - yaw));
        ps.scale(-1f, -1f, 1f);
        ps.scale(0.9375f, 0.9375f, 0.9375f);
        ps.translate(0f, -1.501f + down, 0f);
        VertexConsumer vc = e.getMultiBufferSource().getBuffer(RenderType.entityTranslucent(p.getSkin().texture()));
        m.renderToBuffer(ps, vc, e.getPackedLight(), OverlayTexture.NO_OVERLAY, -1);
        ps.popPose();
    }
}
