package com.ruletas.net;

import com.ruletas.server.RuletaServer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.network.CustomPayloadEvent;

import java.util.ArrayList;
import java.util.List;

/** Cliente -> servidor: "gira la ruleta n con este mensaje/color y, al terminar, ejecuta estos comandos". Solo operadores (nivel 2). */
public record RequestPacket(int roulette, int color, String message, List<String> commands) {
    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(roulette); buf.writeInt(color); buf.writeUtf(message, 200);
        buf.writeVarInt(commands.size());
        for (String c : commands) buf.writeUtf(c, 256);
    }
    public static RequestPacket decode(FriendlyByteBuf buf) {
        int r = buf.readVarInt(); int col = buf.readInt(); String m = buf.readUtf(200);
        int n = Math.min(buf.readVarInt(), 8);
        List<String> cmds = new ArrayList<>();
        for (int i = 0; i < n; i++) cmds.add(buf.readUtf(256));
        return new RequestPacket(r, col, m, cmds);
    }
    public static void handle(RequestPacket msg, CustomPayloadEvent.Context ctx) {
        ServerPlayer p = ctx.getSender();
        if (p != null && p.hasPermissions(2) && msg.roulette() >= 1 && msg.roulette() <= 6) {
            RuletaServer.start(p.createCommandSourceStack(), msg.roulette(), msg.color(), msg.message(), msg.commands());
        }
        ctx.setPacketHandled(true);
    }
}
