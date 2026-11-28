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
                    Component.literal("\u00A7a[AutoSort] \u00A7fMoved items: \u00A7e" + moved)
                );
            } else {
                player.sendSystemMessage(
                    Component.literal("\u00A7c[AutoSort] \u00A7fNothing to sort or no chests found!")
                );
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
