package com.ruletas.client;

import com.mojang.logging.LogUtils;
import com.ruletas.RuletasMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

import java.lang.reflect.Method;
import java.util.function.Consumer;

@Mod.EventBusSubscriber(modid = RuletasMod.ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class ClientEvents {
    private static final Logger LOG = LogUtils.getLogger();
    private static long lastFrame = Long.MIN_VALUE;
    private static boolean loggedFirst;
    private static Method getGraphics;

    private ClientEvents() {}

    /**
     * Se llama explícitamente desde RuletasMod (en el cliente). El evento del HUD cambia de nombre entre versiones de Forge
     * (RenderGuiLayerEvent.Post / RenderGuiEvent.Post), así que se busca el que exista.
     */
    @SuppressWarnings("unchecked")
    public static void init() {
        for (String n : new String[]{"net.minecraftforge.client.event.RenderGuiLayerEvent$Post",
                                     "net.minecraftforge.client.event.RenderGuiEvent$Post"}) {
            try {
                Class<Event> c = (Class<Event>) Class.forName(n);
                Consumer<Event> h = ClientEvents::onHud;
                MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, c, h);
                LOG.info("[ruletas] Escuchando el evento de HUD {}", n);
                return;
            } catch (ClassNotFoundException ignored) {
                // probar la siguiente
            }
        }
        LOG.error("[ruletas] No se encontró ningún evento de HUD: las animaciones no se dibujarán.");
    }

    private static void onHud(Event ev) {
        try {
            Minecraft mc = Minecraft.getInstance();
            // RenderGuiLayerEvent se dispara por cada capa del HUD: dibujamos solo una vez por fotograma
            long ft = mc.getFrameTimeNs();
            if (ft == lastFrame) return;
            lastFrame = ft;
            if (getGraphics == null) getGraphics = ev.getClass().getMethod("getGuiGraphics");
            GuiGraphics gg = (GuiGraphics) getGraphics.invoke(ev);
            if (!loggedFirst) { loggedFirst = true; LOG.info("[ruletas] El evento de HUD funciona."); }
            ClientFx.render(gg);
        } catch (ReflectiveOperationException e) {
            LOG.error("[ruletas] Error leyendo el evento de HUD", e);
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        ClientFx.stopAll();
    }
}
