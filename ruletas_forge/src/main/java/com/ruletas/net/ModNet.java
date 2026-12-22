package com.ruletas.net;

import com.ruletas.RuletasMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.SimpleChannel;

public final class ModNet {
    public static final SimpleChannel CHANNEL = ChannelBuilder
            .named(ResourceLocation.fromNamespaceAndPath(RuletasMod.ID, "main"))
            .networkProtocolVersion(1)
            .optional()
            .simpleChannel();

    private ModNet() {}

    public static void init() {
        CHANNEL.messageBuilder(FxPacket.class, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(FxPacket::encode).decoder(FxPacket::decode).consumerMainThread(FxPacket::handle).add();
        CHANNEL.messageBuilder(RequestPacket.class, NetworkDirection.PLAY_TO_SERVER)
                .encoder(RequestPacket::encode).decoder(RequestPacket::decode).consumerMainThread(RequestPacket::handle).add();
    }

    public static void sendToPlayer(ServerPlayer p, Object msg) { CHANNEL.send(msg, PacketDistributor.PLAYER.with(p)); }
    public static void sendToAll(Object msg) { CHANNEL.send(msg, PacketDistributor.ALL.noArg()); }
    public static void sendToServer(Object msg) { CHANNEL.send(msg, PacketDistributor.SERVER.noArg()); }
}
