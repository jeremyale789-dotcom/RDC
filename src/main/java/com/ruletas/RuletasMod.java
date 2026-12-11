package com.ruletas;

import com.ruletas.net.ModNet;
import net.minecraftforge.fml.common.Mod;

/** Ruletas estilo DEDsafio: panel (/ruleta), mensaje de color, comandos al terminar, cronómetro y capibara (ruleta 6). */
@Mod(RuletasMod.ID)
public class RuletasMod {
    public static final String ID = "ruletas";

    public RuletasMod() {
        ModNet.init();
    }
}
