package ru.smartsorter;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/** Простое сетевое сообщение мода (клиент -> сервер). */
public final class Network {

    private Network() {}

    private static final String PROTOCOL = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(SmartSorterMod.MODID, "main"),
            () -> PROTOCOL,
            PROTOCOL::equals,
            PROTOCOL::equals
    );

    private static int id = 0;

    public static void register() {
        CHANNEL.registerMessage(id++, SortRequestPacket.class,
                SortRequestPacket::encode,
                SortRequestPacket::decode,
                SortRequestPacket::handle);
    }

    public static void sendToServer(SortRequestPacket pkt) {
        CHANNEL.sendToServer(pkt);
    }
}
