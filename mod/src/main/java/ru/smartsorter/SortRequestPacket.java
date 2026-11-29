package ru.smartsorter;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Простой пакет "клиент -> сервер": игрок нажал кнопку «Сортировать»
 * в окне сундука с координатами chestPos.
 */
public class SortRequestPacket {

    private final BlockPos chestPos;

    public SortRequestPacket(BlockPos chestPos) {
        this.chestPos = chestPos;
    }

    public static void encode(SortRequestPacket pkt, FriendlyByteBuf buf) {
        buf.writeBlockPos(pkt.chestPos);
    }

    public static SortRequestPacket decode(FriendlyByteBuf buf) {
        return new SortRequestPacket(buf.readBlockPos());
    }

    public static void handle(SortRequestPacket pkt, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            Player sender = ctx.getSender();
            if (sender instanceof ServerPlayer sp) {
                SortingLogic.handleSortRequest(sp, pkt.chestPos);
            }
        });
        ctx.setPacketHandled(true);
    }
}
