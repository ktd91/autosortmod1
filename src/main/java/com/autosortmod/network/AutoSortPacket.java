package com.autosortmod.network;

import com.autosortmod.AutoSortLogic;
import com.autosortmod.AutoSortMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class AutoSortPacket {

    public AutoSortPacket() {
    }

    public static void encode(AutoSortPacket msg, FriendlyByteBuf buf) {
        // No data to send
    }

    public static AutoSortPacket decode(FriendlyByteBuf buf) {
        return new AutoSortPacket();
    }

    public static void handle(AutoSortPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;

            int moved = AutoSortLogic.sortInventory(player);

            if (moved > 0) {
                player.sendSystemMessage(
                    Component.literal("§a[AutoSort] §fПеремещено предметов: §e" + moved)
                );
            } else {
                player.sendSystemMessage(
                    Component.literal("§c[AutoSort] §fНечего сортировать или сундуки не найдены!")
                );
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
