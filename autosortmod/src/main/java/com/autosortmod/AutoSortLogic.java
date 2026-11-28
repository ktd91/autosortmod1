package com.autosortmod;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class AutoSortLogic {

    public static final int SORT_RADIUS = 5;

    public static int sortInventory(Player player) {
        Level level = player.level();
        BlockPos playerPos = player.blockPosition();
        int totalMoved = 0;

        List<ChestInfo> nearbyChests = findNearbyContainers(level, playerPos, SORT_RADIUS);

        if (nearbyChests.isEmpty()) {
            return 0;
        }

        nearbyChests.sort(Comparator.comparingDouble(c -> c.pos.distSqr(playerPos)));

        for (int slot = 9; slot < 36; slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.isEmpty()) continue;

            for (ChestInfo chest : nearbyChests) {
                if (stack.isEmpty()) break;
                int moved = tryMoveItemToContainer(chest, stack);
                if (moved > 0) {
                    totalMoved += moved;
                }
            }
        }

        return totalMoved;
    }

    private static List<ChestInfo> findNearbyContainers(Level level, BlockPos center, int radius) {
        List<ChestInfo> containers = new ArrayList<>();
        Set<BlockPos> visited = new HashSet<>();
        BlockPos.MutableBlockPos mutablePos = new BlockPos.MutableBlockPos();

        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    if (x * x + y * y + z * z > radius * radius) continue;

                    mutablePos.set(center.getX() + x, center.getY() + y, center.getZ() + z);
                    BlockPos pos = mutablePos.immutable();

                    if (visited.contains(pos)) continue;
                    visited.add(pos);

                    BlockEntity blockEntity = level.getBlockEntity(pos);
                    if (blockEntity == null) continue;

                    if (blockEntity instanceof RandomizableContainerBlockEntity randomizable) {
                        if (randomizable.getLootTable() != null) {
                            continue;
                        }
                    }

                    if (blockEntity instanceof Container container) {
                        if (container.getContainerSize() > 0) {
                            containers.add(new ChestInfo(pos, container, blockEntity));
                        }
                    }
                }
            }
        }

        return containers;
    }

    private static int tryMoveItemToContainer(ChestInfo chest, ItemStack stack) {
        Container container = chest.container;
        int containerSize = container.getContainerSize();

        boolean hasMatch = false;
        int matchingSlot = -1;
        int spaceInMatchingSlot = 0;

        for (int i = 0; i < containerSize; i++) {
            ItemStack chestStack = container.getItem(i);
            if (chestStack.isEmpty()) continue;

            if (canStackWith(chestStack, stack)) {
                hasMatch = true;
                int remaining = chestStack.getMaxStackSize() - chestStack.getCount();
                if (remaining > 0) {
                    matchingSlot = i;
                    spaceInMatchingSlot = remaining;
                }
                break;
            }
        }

        if (!hasMatch) {
            return 0;
        }

        int toMove;

        if (matchingSlot >= 0 && spaceInMatchingSlot > 0) {
            toMove = Math.min(stack.getCount(), spaceInMatchingSlot);
            ItemStack existing = container.getItem(matchingSlot);
            existing.grow(toMove);
            container.setItem(matchingSlot, existing);
        } else {
            int emptySlot = -1;
            for (int i = 0; i < containerSize; i++) {
                if (container.getItem(i).isEmpty()) {
                    emptySlot = i;
                    break;
                }
            }

            if (emptySlot == -1) {
                return 0;
            }

            toMove = Math.min(stack.getCount(), stack.getMaxStackSize());
            ItemStack toInsert = stack.copy();
            toInsert.setCount(toMove);
            container.setItem(emptySlot, toInsert);
        }

        stack.shrink(toMove);
        chest.blockEntity.setChanged();

        return toMove;
    }

    private static boolean canStackWith(ItemStack a, ItemStack b) {
        return ItemStack.isSameItemSameTags(a, b);
    }

    private static class ChestInfo {
        final BlockPos pos;
        final Container container;
        final BlockEntity blockEntity;

        ChestInfo(BlockPos pos, Container container, BlockEntity blockEntity) {
            this.pos = pos;
            this.container = container;
            this.blockEntity = blockEntity;
        }
    }
}
