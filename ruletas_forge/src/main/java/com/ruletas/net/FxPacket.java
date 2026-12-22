package com.ruletas.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.event.network.CustomPayloadEvent;

/**
 * Servidor -> cliente.
 * type 0 = abrir el panel, 1 = jugar ruleta (n = 1..6, color, text = mensaje),
 * 2 = cronómetro (n = segundos, color = 0 cuenta atrás / 1 cuenta hacia arriba), 3 = parar todo, 4 = parar cronómetro.
 */
public record FxPacket(int type, int n, int color, String text) {
    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(type); buf.writeVarInt(n); buf.writeInt(color); buf.writeUtf(text, 300);
    }
    public static FxPacket decode(FriendlyByteBuf buf) {
        return new FxPacket(buf.readVarInt(), buf.readVarInt(), buf.readInt(), buf.readUtf(300));
    }
    public static void handle(FxPacket msg, CustomPayloadEvent.Context ctx) {
        com.ruletas.client.ClientFx.onPacket(msg.type(), msg.n(), msg.color(), msg.text());
        ctx.setPacketHandled(true);
    }
}
