package com.ruletas.client;

import com.ruletas.RuletasMod;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Method;
import java.util.function.Consumer;

@Mod.EventBusSubscriber(modid = RuletasMod.ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class ClientEvents {
    private ClientEvents() {}

    /**
     * El evento que se dispara al dibujar el HUD cambia de nombre entre versiones de Forge
     * (RenderGuiLayerEvent.Post / RenderGuiEvent.Post), así que se busca el que exista.
     */
    static {
        boolean ok = false;
        for (String n : new String[]{"net.minecraftforge.client.event.RenderGuiLayerEvent$Post",
                                     "net.minecraftforge.client.event.RenderGuiEvent$Post"}) {
            try {
                @SuppressWarnings("unchecked")
                Class<Event> c = (Class<Event>) Class.forName(n);
                Consumer<Event> h = ClientEvents::onHud;
                MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, c, h);
                ok = true;
                break;
            } catch (ClassNotFoundException ignored) {
                // probar la siguiente
            }
        }
        if (!ok) System.err.println("[ruletas] No se encontró ningún evento de HUD: las animaciones no se dibujarán.");
    }

    private static void onHud(Event ev) {
        try {
            // RenderGuiLayerEvent se dispara por cada capa del HUD: dibujamos solo una vez por fotograma (capa del chat)
            Method nm = null;
            try { nm = ev.getClass().getMethod("getName"); } catch (NoSuchMethodException ignored) { }
            if (nm != null && !String.valueOf(nm.invoke(ev)).contains("chat")) return;
            GuiGraphics gg = (GuiGraphics) ev.getClass().getMethod("getGuiGraphics").invoke(ev);
            ClientFx.render(gg);
        } catch (ReflectiveOperationException e) {
            // ignorar: no es el evento que esperábamos
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        ClientFx.stopAll();
    }
}
