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

        double t = SacrificeFx.time();
        float charge = (float) Math.min(1.0, t / 2.5);                       // 0..1: se va armando la pose
        float drop = (float) Math.max(0.0, Math.min(1.0, (t - 27.5) / 2.0)); // al final se desploma, agotado
        float k = charge * (1f - drop);
        float shake = (float) (Math.sin(t * 38) * 0.02 * charge);

        PlayerRenderer r = e.getRenderer();
        PlayerModel<AbstractClientPlayer> m = r.getModel();
        m.setAllVisible(true);
        m.young = false;
        m.crouching = false;
        m.head.xRot = -1.2f * k + 0.9f * drop;                                // mirando al cielo (y al suelo al final)
        m.head.yRot = 0f;
        m.head.zRot = 0f;
        m.body.xRot = -0.18f * k + 0.30f * drop;
        m.body.yRot = 0f;
        m.rightArm.xRot = -0.35f * k;
        m.leftArm.xRot = -0.35f * k;
        m.rightArm.yRot = 0f;
        m.leftArm.yRot = 0f;
        m.rightArm.zRot = 1.45f * k + shake;                                  // brazos abiertos hacia arriba (derecho = +, izquierdo = -)
        m.leftArm.zRot = -1.45f * k - shake;
        // arrodillado: las piernas se pliegan hacia atrás y el cuerpo baja hasta apoyar las rodillas
        m.rightLeg.xRot = 1.05f * k; m.leftLeg.xRot = 1.05f * k;
        m.rightLeg.yRot = 0f; m.leftLeg.yRot = 0f;
        m.rightLeg.zRot = 0.08f * k;
        m.leftLeg.zRot = -0.08f * k;
        m.hat.copyFrom(m.head);
        m.jacket.copyFrom(m.body);
        m.leftSleeve.copyFrom(m.leftArm);
        m.rightSleeve.copyFrom(m.rightArm);
        m.leftPants.copyFrom(m.leftLeg);
        m.rightPants.copyFrom(m.rightLeg);

        PoseStack ps = e.getPoseStack();
        ps.pushPose();
        float yaw = Mth.rotLerp(e.getPartialTick(), p.yBodyRotO, p.yBodyRot);
        ps.mulPose(Axis.YP.rotationDegrees(180f - yaw));
        ps.scale(-1f, -1f, 1f);
        ps.scale(0.9375f, 0.9375f, 0.9375f);
        float down = 0.34f * k + 0.16f * drop;                               // bajada del cuerpo al arrodillarse (y al desplomarse)
        ps.translate(0f, -1.501f + down, 0f);
        VertexConsumer vc = e.getMultiBufferSource().getBuffer(RenderType.entityTranslucent(p.getSkin().texture()));
        m.renderToBuffer(ps, vc, e.getPackedLight(), OverlayTexture.NO_OVERLAY, -1);
        ps.popPose();
    }
}
