package com.ruletas;

import com.ruletas.net.ModNet;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;

/** Ruletas estilo DEDsafio: panel (/ruleta), mensaje de color, comandos al terminar, cronómetro y capibara (ruleta 6). */
@Mod(RuletasMod.ID)
public class RuletasMod {
    public static final String ID = "ruletas";

    public RuletasMod() {
        ModNet.init();
        if (FMLEnvironment.dist == Dist.CLIENT) com.ruletas.client.ClientEvents.init();
    }
}
