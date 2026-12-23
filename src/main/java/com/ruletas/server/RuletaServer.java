package com.ruletas.server;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.ruletas.RuletaColors;
import com.ruletas.RuletasMod;
import com.ruletas.net.FxPacket;
import com.ruletas.net.ModNet;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/**
 * Lado servidor: comandos /ruleta y /cronometro, y ejecución de los comandos programados cuando la ruleta enseña el resultado.
 * Los comandos se ejecutan con los permisos de quien lanzó la ruleta (no se escalan).
 */
@Mod.EventBusSubscriber(modid = RuletasMod.ID)
public final class RuletaServer {
    /** Ticks hasta que aparece el mensaje en el cliente (7,7 s de animación). */
    public static final int RESULT_TICKS = 154;
    /** Los comandos "evento ..." de la ruleta 6 esperan a que termine la animación del capibara (9,4 s + 18 s). */
    public static final int EVENT_TICKS = 550;

    private record Pending(long due, CommandSourceStack src, List<String> cmds, String msg, int color, int roulette) {}
    private static final List<Pending> PENDING = new ArrayList<>();
    private static long now = 0;

    private RuletaServer() {}

    public static void start(CommandSourceStack src, int roulette, int color, String message, List<String> commands) {
        ModNet.sendToAll(new FxPacket(1, roulette, color, message));
        List<String> cmds = new ArrayList<>();
        for (String c : commands) if (c != null && !c.isBlank()) cmds.add(c.trim());
        List<String> normal = new ArrayList<>(), events = new ArrayList<>();
        for (String c : cmds) {
            String low = c.startsWith("/") ? c.substring(1) : c;
            if (roulette == 6 && low.toLowerCase().startsWith("evento")) events.add(c); else normal.add(c);
        }
        PENDING.add(new Pending(now + (roulette == 6 ? EVENT_TICKS : RESULT_TICKS), src, normal, message == null ? "" : message, color, roulette));   // ruleta 6: el texto sale al acabar la cabeza del capibara
        if (!events.isEmpty()) PENDING.add(new Pending(now + EVENT_TICKS, src, events, "", color, roulette));
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        now++;
        if (PENDING.isEmpty()) return;
        List<Pending> due = new ArrayList<>();
        PENDING.removeIf(p -> { if (p.due() <= now) { due.add(p); return true; } return false; });
        for (Pending p : due) {
            // el mensaje sale en el chat (para todos los jugadores) en el momento del resultado
            if (!p.msg().isBlank()) {
                MutableComponent chat = Component.literal("[Ruleta " + p.roulette() + "] ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                        .append(Component.literal(p.msg()).withStyle(Style.EMPTY.withColor(TextColor.fromRgb(p.color())).withBold(true)));
                p.src().getServer().getPlayerList().broadcastSystemMessage(chat, false);
            }
            String player = p.src().getTextName();
            EventManager.authorized = p.roulette() == 6;       // los eventos solo se activan desde la ruleta 6
            for (String raw : p.cmds()) {
                String cmd = raw.startsWith("/") ? raw.substring(1) : raw;
                cmd = cmd.replace("{mensaje}", p.msg()).replace("{jugador}", player);
                try {
                    p.src().getServer().getCommands().performPrefixedCommand(p.src(), cmd);
                } catch (Exception ex) {
                    // un comando mal escrito no debe romper el resto
                }
            }
            EventManager.authorized = false;
        }
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("ruleta")
                .requires(s -> s.hasPermission(2))
                .executes(c -> {                                   // /ruleta -> abre el panel
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    ModNet.sendToPlayer(p, new FxPacket(0, 0, 0, ""));
                    return 1;
                })
                .then(Commands.literal("parar").executes(c -> {    // /ruleta parar
                    ModNet.sendToAll(new FxPacket(3, 0, 0, ""));
                    return 1;
                }))
                .then(Commands.literal("jugar")                   // /ruleta jugar <1-6> <color|#hex> <mensaje>
                        .then(Commands.argument("n", IntegerArgumentType.integer(1, 6))
                                .then(Commands.argument("color", StringArgumentType.word())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(RuletaColors.NAMES, b))
                                        .then(Commands.argument("mensaje", StringArgumentType.greedyString())
                                                .executes(c -> {
                                                    start(c.getSource(), IntegerArgumentType.getInteger(c, "n"),
                                                            RuletaColors.parse(StringArgumentType.getString(c, "color")),
                                                            StringArgumentType.getString(c, "mensaje"), List.of());
                                                    return 1;
                                                }))))));

        e.getDispatcher().register(Commands.literal("cronometro")
                .requires(s -> s.hasPermission(2))
                .then(Commands.literal("parar").executes(c -> {
                    ModNet.sendToAll(new FxPacket(4, 0, 0, ""));
                    return 1;
                }))
                .then(Commands.literal("subir").executes(c -> {     // cuenta hacia arriba desde 0
                    ModNet.sendToAll(new FxPacket(2, 0, 1, ""));
                    return 1;
                }))
                .then(Commands.argument("segundos", IntegerArgumentType.integer(1, 359999)).executes(c -> {
                    ModNet.sendToAll(new FxPacket(2, IntegerArgumentType.getInteger(c, "segundos"), 0, ""));
                    return 1;
                })));
    }
}
