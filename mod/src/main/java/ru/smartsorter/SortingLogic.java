package ru.smartsorter;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Серверная логика сортировки.
 *
 * Правила:
 *  - Предмет уезжает из инвентаря игрока в ближайшее хранилище (сундук/двойной сундук/баррель),
 *    где такой же предмет УЖЕ лежит и стаки не забиты до конца.
 *  - Если в радиусе есть полностью пустое хранилище (и это разрешено конфигом),
 *    предмет находит там новый дом.
 *  - Вещи, которые сейчас открыты в окне сундука, не трогаются.
 */
public final class SortingLogic {

    private SortingLogic() {}

    /** Защита от спама кнопкой: не чаще раза в секунду на игрока. */
    private static final Map<java.util.UUID, Long> LAST_USE = new java.util.HashMap<>();

    private static boolean onCooldown(Player player) {
        long now = System.currentTimeMillis();
        Long last = LAST_USE.get(player.getUUID());
        if (last != null && now - last < 1000L) return true;
        LAST_USE.put(player.getUUID(), now);
        return false;
    }

    /** Одно доступное хранилище: позиция + актуальное содержимое. */
    private static final class Storage {
        final BlockPos pos;
        final Container container;
        final boolean wasEmpty;

        Storage(BlockPos pos, Container container) {
            this.pos = pos;
            this.container = container;
            boolean empty = true;
            for (int i = 0; i < container.getContainerSize(); i++) {
                if (!container.getItem(i).isEmpty()) { empty = false; break; }
            }
            this.wasEmpty = empty;
        }
    }

    /**
     * Точка входа: вызывается на сервере, когда игрок нажал кнопку/клавишу.
     */
    public static void handleSortRequest(ServerPlayer player, BlockPos clickedChestPos) {
        ServerLevel level = player.serverLevel();

        AbstractContainerMenu menu = player.containerMenu;
        if (!(menu instanceof ChestMenu)) return; // сортировка только когда открыт сундук/баррель

        // Определяем позицию открытого хранилища на сервере (клиенту в 1.20.1 она недоступна).
        // Кликнутое в пакете положение используем только как подсказку; главный источник — трекер.
        BlockPos chestPos = ChestPosTracker.get(player);
        if (chestPos == null) {
            BlockPos hint = clickedChestPos;
            if (hint != null && !hint.equals(BlockPos.ZERO) && level.isLoaded(hint)) chestPos = hint;
        }
        if (chestPos == null) return;
        if (chestPos.distSqr(player.blockPosition()) > 20 * 20) return; // античит: далеко от игрока

        int radius = SmartSorterMod.radius();
        List<Storage> storages = findNearbyStorages(level, chestPos, radius);
        if (storages.isEmpty()) {
            player.displayClientMessage(Component.translatable("msg.smartsorter.nostorage"), true);
            return;
        }

        if (onCooldown(player)) return;

        Inventory inv = player.getInventory();
        int moved = 0;

        // Перебираем хотбар (0..8) и основной рюкзак (inv 10..36).
        // Броня (inv 37..39) и вторая правая рука (inv 40) не трогаются.
        // broadcastChanges() ниже обновит окно на клиенте.
        for (int slot = 0; slot <= 8; slot++) {
            ItemStack stack = inv.getItem(slot);
            if (stack.isEmpty()) continue;
            if (stack.getCount() <= 0 || stack.getMaxStackSize() <= 0) continue;

            for (Storage storage : storages) {
                stack = tryInsert(storage, stack);
                if (stack.isEmpty()) break;
            }

            int putAway = inv.getItem(slot).getCount() - stack.getCount();
            inv.setItem(slot, stack);
            moved += Math.max(0, putAway);
        }
        for (int slot = 10; slot <= 36; slot++) {
            ItemStack stack = inv.getItem(slot);
            if (stack.isEmpty()) continue;
            if (stack.getCount() <= 0 || stack.getMaxStackSize() <= 0) continue;

            for (Storage storage : storages) {
                stack = tryInsert(storage, stack);
                if (stack.isEmpty()) break;
            }

            int putAway = inv.getItem(slot).getCount() - stack.getCount();
            inv.setItem(slot, stack);
            moved += Math.max(0, putAway);
        }

        if (moved > 0) {
            inv.setChanged();
            if (menu != null) menu.broadcastChanges();
            level.playSound(null, chestPos, SoundEvents.ARMOR_STAND_HIT, SoundSource.BLOCKS, 0.7F, 1.6F);
            player.displayClientMessage(Component.translatable("msg.smartsorter.done", moved), true);
        } else {
            player.displayClientMessage(Component.translatable("msg.smartsorter.none"), true);
        }
    }

    /** Ищем все сундуки/баррели в сфере радиуса (сортируем от ближних к дальним). */
    private static List<Storage> findNearbyStorages(ServerLevel level, BlockPos center, int radius) {
        List<Storage> result = new ArrayList<>();
        Set<BlockPos> visited = new HashSet<>();
        double r2 = (double) radius * radius;

        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    if ((long) x * x + (long) y * y + (long) z * z > (long) radius * radius + radius) continue;
                    BlockPos pos = center.offset(x, y, z);
                    if (!visited.add(pos)) continue;

                    BlockState state = level.getBlockState(pos);
                    BlockEntity be = level.getBlockEntity(pos);

                    if (be instanceof ChestBlockEntity && state.getBlock() instanceof ChestBlock chestBlock) {
                        Container container = resolveDoubleChest(level, state, pos, chestBlock);
                        result.add(new Storage(pos, container));
                        // вторую половину двойного сундука не добавляем отдельно:
                        // в 1.20.1 facing партнёра = противоположный facing самого сундука
                        if (state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
                            visited.add(pos.relative(state.getValue(ChestBlock.FACING).getOpposite()));
                        }
                    } else if (be instanceof BarrelBlockEntity barrel) {
                        result.add(new Storage(pos, barrel));
                    }
                }
            }
        }
        result.sort(Comparator.comparingDouble(s -> s.pos.distSqr(center)));
        return result;
    }

    /** Для двойного сундука возвращаем объединённый контейнер из 54 слотов. */
    private static Container resolveDoubleChest(ServerLevel level, BlockState state, BlockPos pos, ChestBlock block) {
        if (state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            // в 1.20.1 facing партнёра = противоположный facing самого сундука
            BlockPos partner = pos.relative(state.getValue(ChestBlock.FACING).getOpposite());
            if (level.getBlockEntity(partner) instanceof ChestBlockEntity) {
                return new CombinedChestContainer(pos, partner, level);
            }
        }
        return level.getBlockEntity(pos) instanceof ChestBlockEntity c ? c : new SimpleContainer(0);
    }

    /**
     * Контейнер-обёртка над двумя половинами двойного сундука.
     * Чтение через UnmodifiableContainer, запись — напрямую в BlockEntity,
     * чтобы не зависеть от приватных конструкторов vanilla-обёрток.
     */
    private static final class CombinedChestContainer implements Container {
        private final BlockPos a, b;
        private final ServerLevel level;

        CombinedChestContainer(BlockPos a, BlockPos b, ServerLevel level) {
            this.a = a; this.b = b; this.level = level;
        }

        private ChestBlockEntity be(BlockPos p) {
            return level.getBlockEntity(p) instanceof ChestBlockEntity c ? c : null;
        }

        @Override public int getContainerSize() {
            ChestBlockEntity ba = be(a), bb = be(b);
            return (ba != null ? ba.getContainerSize() : 0) + (bb != null ? bb.getContainerSize() : 0);
        }

        @Override public boolean isEmpty() {
            for (int i = 0; i < getContainerSize(); i++) if (!getItem(i).isEmpty()) return false;
            return true;
        }

        @Override public ItemStack getItem(int index) {
            ChestBlockEntity ba = be(a);
            int sizeA = ba != null ? ba.getContainerSize() : 0;
            if (index < sizeA) return ba.getItem(index);
            ChestBlockEntity bb = be(b);
            return bb != null ? bb.getItem(index - sizeA) : ItemStack.EMPTY;
        }

        @Override public ItemStack removeItem(int index, int count) {
            throw new UnsupportedOperationException();
        }

        @Override public ItemStack removeItemNoUpdate(int index) {
            throw new UnsupportedOperationException();
        }

        @Override public void setItem(int index, ItemStack stack) {
            ChestBlockEntity ba = be(a);
            int sizeA = ba != null ? ba.getContainerSize() : 0;
            if (index < sizeA) { ba.setItem(index, stack); ba.setChanged(); return; }
            ChestBlockEntity bb = be(b);
            if (bb != null) { bb.setItem(index - sizeA, stack); bb.setChanged(); }
        }

        @Override public boolean stillValid(Player player) { return true; }

        @Override public void setChanged() {
            ChestBlockEntity ba = be(a), bb = be(b);
            if (ba != null) ba.setChanged();
            if (bb != null) bb.setChanged();
        }

        @Override public boolean canPlaceItem(int index, ItemStack stack) {
            return true;
        }

        @Override public void clearContent() { }
    }

    /** Пытается запихнуть stack в хранилище; возвращает остаток. */
    private static ItemStack tryInsert(Storage storage, ItemStack stack) {
        Container c = storage.container;
        if (stack.isEmpty()) return stack;

        // Разрешаем вставку, если: в хранилище уже есть такой предмет ИЛИ оно пустое (и пустые разрешены)
        boolean hasSameHere = false;
        for (int i = 0; i < c.getContainerSize(); i++) {
            if (isSameItem(c.getItem(i), stack)) { hasSameHere = true; break; }
        }
        if (!hasSameHere && !(storage.wasEmpty && SmartSorterMod.ALLOW_EMPTY_CHESTS.get())) {
            return stack;
        }

        // 1) дозаполняем существующие стаки того же предмета
        for (int i = 0; i < c.getContainerSize() && !stack.isEmpty(); i++) {
            ItemStack here = c.getItem(i);
            if (!here.isEmpty() && isSameItem(here, stack) && here.getCount() < here.getMaxStackSize()) {
                int put = Math.min(here.getMaxStackSize() - here.getCount(), stack.getCount());
                here.grow(put);
                c.setItem(i, here);
                stack.shrink(put);
            }
        }
        // 2) кладём в пустые слоты
        for (int i = 0; i < c.getContainerSize() && !stack.isEmpty(); i++) {
            if (c.getItem(i).isEmpty()) {
                int put = Math.min(stack.getMaxStackSize(), stack.getCount());
                c.setItem(i, stack.split(put));
            }
        }
        if (!stack.isEmpty() || hasSameHere) c.setChanged();
        return stack;
    }

    /** Тот же предмет, та же прочность и те же NBT (зачарования и т.п.). */
    public static boolean isSameItem(ItemStack a, ItemStack b) {
        if (a.isEmpty() || b.isEmpty()) return false;
        return ItemStack.isSameItemSameTags(a, b);
    }
}
