package com.ruletas;

import com.ruletas.block.ModBlocks;
import com.ruletas.entity.ModEntities;
import com.ruletas.net.ModNet;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

/** Ruletas estilo DEDsafio: panel (/ruleta), mensaje de color en el chat, comandos al terminar, cronómetro, capibara (ruleta 6) y eventos. */
@Mod(RuletasMod.ID)
public class RuletasMod {
    public static final String ID = "ruletas";

    public RuletasMod() {
        ModBlocks.BLOCKS.register(FMLJavaModLoadingContext.get().getModEventBus());
        ModEntities.ENTITIES.register(FMLJavaModLoadingContext.get().getModEventBus());
        ModNet.init();
        if (FMLEnvironment.dist == Dist.CLIENT) com.ruletas.client.ClientEvents.init();
    }
}
