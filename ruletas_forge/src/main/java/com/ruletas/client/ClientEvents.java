package com.ruletas.client;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.logging.LogUtils;
import com.ruletas.RuletasMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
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
     * Se llama desde RuletasMod (cliente). Primero intenta un evento de HUD de Forge (los nombres cambian entre versiones);
     * si ninguno existe, dibuja al final de cada fotograma con RenderTickEvent.
     */
    @SuppressWarnings("unchecked")
    public static void init() {
        for (String n : new String[]{"net.minecraftforge.client.event.RenderGuiOverlayEvent$Post",
                                     "net.minecraftforge.client.event.RenderGuiLayerEvent$Post",
                                     "net.minecraftforge.client.event.RenderGuiEvent$Post"}) {
            try {
                Class<Event> c = (Class<Event>) Class.forName(n);
                Consumer<Event> h = ClientEvents::onHud;
                MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, c, h);
                LOG.info("[ruletas] Dibujando con el evento de HUD {}", n);
                return;
            } catch (ClassNotFoundException ignored) {
                // probar la siguiente
            }
        }
        try {
            Class<Event> c = (Class<Event>) Class.forName("net.minecraftforge.event.TickEvent$RenderTickEvent");
            Consumer<Event> h = ClientEvents::onRenderTick;
            MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, c, h);
            LOG.info("[ruletas] Dibujando con RenderTickEvent (al final de cada fotograma)");
        } catch (ClassNotFoundException e) {
            LOG.error("[ruletas] No hay forma de dibujar: ningún evento de render encontrado.");
        }
    }

    private static boolean newFrame(Minecraft mc) {
        long ft = mc.getFrameTimeNs();
        if (ft == lastFrame) return false;
        lastFrame = ft;
        return true;
    }

    private static void onHud(Event ev) {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (!newFrame(mc)) return;
            if (getGraphics == null) getGraphics = ev.getClass().getMethod("getGuiGraphics");
            GuiGraphics gg = (GuiGraphics) getGraphics.invoke(ev);
            if (!loggedFirst) { loggedFirst = true; LOG.info("[ruletas] El evento de HUD funciona."); }
            ClientFx.render(gg);
        } catch (ReflectiveOperationException e) {
            LOG.error("[ruletas] Error leyendo el evento de HUD", e);
        }
    }

    private static void onRenderTick(Event ev) {
        try {
            Object phase = ev.getClass().getField("phase").get(ev);
            if (!"END".equals(String.valueOf(phase))) return;
        } catch (ReflectiveOperationException e) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !ClientFx.needsRender()) return;

        Window w = mc.getWindow();
        Matrix4f oldProj = RenderSystem.getProjectionMatrix();
        VertexSorting oldSort = RenderSystem.getVertexSorting();
        try {
            Matrix4f m = new Matrix4f().setOrtho(0f, (float) (w.getWidth() / w.getGuiScale()),
                    (float) (w.getHeight() / w.getGuiScale()), 0f, 1000f, 21000f);
            RenderSystem.setProjectionMatrix(m, VertexSorting.ORTHOGRAPHIC_Z);
            RenderSystem.disableDepthTest();
            GuiGraphics gg = new GuiGraphics(mc, mc.renderBuffers().bufferSource());
            gg.pose().translate(0f, 0f, -11000f);
            if (!loggedFirst) { loggedFirst = true; LOG.info("[ruletas] Dibujando la animación (primer fotograma)."); }
            ClientFx.render(gg);
            gg.flush();
        } finally {
            RenderSystem.enableDepthTest();
            RenderSystem.setProjectionMatrix(oldProj, oldSort);
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent e) {
        if (e.phase == TickEvent.Phase.END) ClientFx.tick();
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        ClientFx.stopAll();
    }
}
