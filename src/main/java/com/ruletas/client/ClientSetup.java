package com.ruletas.client;

import com.ruletas.RuletasMod;
import com.ruletas.entity.ModEntities;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = RuletasMod.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {}

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(ModEntities.NUKE.get(), NukeRenderer::new);
        e.registerEntityRenderer(ModEntities.ASH_BODY.get(), AshBodyRenderer::new);
        e.registerEntityRenderer(ModEntities.METEOR.get(), MeteorRenderer::new);
        e.registerEntityRenderer(ModEntities.SAC_BEAM.get(), BeamRenderer::new);
    }
}
