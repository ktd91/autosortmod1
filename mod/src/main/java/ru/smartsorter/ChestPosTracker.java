package ru.smartsorter;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Сервер запоминает, какой именно сундук/баррель игрок открыл.
 * В 1.20.1 у ChestMenu нет публичного getBlockPos(), поэтому на сервере
 * сверяем активные BlockEntity мира с реальным контейнером меню.
 */
@Mod.EventBusSubscriber(modid = SmartSorterMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ChestPosTracker {

    private ChestPosTracker() {}

    private static final Map<Player, BlockPos> OPEN_STORAGE = new WeakHashMap<>();

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        if (!(event.player instanceof ServerPlayer player)) return;

        AbstractContainerMenu menu = player.containerMenu;
        if (!(menu instanceof ChestMenu chestMenu)) {
            OPEN_STORAGE.remove(player);
            return;
        }

        if (!OPEN_STORAGE.containsKey(player)) {
            BlockPos found = findStorageNear(player, chestMenu.getContainer());
            if (found != null) OPEN_STORAGE.put(player, found);
        }
    }

    /** Позиция хранилища, которое игрок сейчас держит открытым (или null). */
    public static BlockPos get(Player player) {
        return OPEN_STORAGE.get(player);
    }

    private static BlockPos findStorageNear(ServerPlayer player, Container menuContainer) {
        var level = player.serverLevel();
        BlockPos center = player.blockPosition();
        int wantedSize = menuContainer.getContainerSize();

        for (int x = -8; x <= 8; x++) {
            for (int y = -6; y <= 6; y++) {
                for (int z = -8; z <= 8; z++) {
                    BlockPos pos = center.offset(x, y, z);
                    if (!level.isLoaded(pos)) continue;
                    BlockState state = level.getBlockState(pos);
                    BlockEntity be = level.getBlockEntity(pos);

                    if (be instanceof BarrelBlockEntity && state.getBlock() instanceof BarrelBlock) {
                        if (wantedSize == 27 && matchesContents((Container) be, menuContainer)) return pos;
                    } else if (be instanceof ChestBlockEntity chest && state.getBlock() instanceof ChestBlock cb) {
                        if (wantedSize == 27 && state.getValue(ChestBlock.TYPE) == ChestType.SINGLE
                                && matchesContents(chest, menuContainer)) {
                            return pos;
                        }
                        if (wantedSize == 54 && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
                            // любая половина двойного сундука подходит, если содержимое совпадает с окном
                            BlockPos partner = pos.relative(state.getValue(ChestBlock.FACING).getOpposite());
                            if (level.getBlockEntity(partner) instanceof ChestBlockEntity partnerChest
                                    && matchesDouble(chest, partnerChest, menuContainer)) return pos;
                        }
                    }
                }
            }
        }
        return null;
    }

    /** Сравнение объединённого двойного сундука (27+27) с окном на 54 слота. */
    private static boolean matchesDouble(ChestBlockEntity a, ChestBlockEntity b, Container menuContainer) {
        for (int i = 0; i < 27; i++) {
            if (!slotsEqual(a.getItem(i), menuContainer.getItem(i))) return false;
            if (!slotsEqual(b.getItem(i), menuContainer.getItem(i + 27))) return false;
        }
        return true;
    }

    private static boolean slotsEqual(ItemStack x, ItemStack y) {
        if (x.isEmpty() != y.isEmpty()) return false;
        return x.isEmpty() || ItemStack.isSameItemSameTags(x, y);
    }

    /** Сравнение содержимого двух контейнеров (для идентификации открытого окна). */
    private static boolean matchesContents(Container a, Container b) {
        if (a.getContainerSize() != b.getContainerSize()) return false;
        for (int i = 0; i < a.getContainerSize(); i++) {
            ItemStack ia = a.getItem(i);
            ItemStack ib = b.getItem(i);
            if (ia.isEmpty() != ib.isEmpty()) return false;
            if (!ia.isEmpty() && !ItemStack.isSameItemSameTags(ia, ib)) return false;
        }
        return true;
    }
}
