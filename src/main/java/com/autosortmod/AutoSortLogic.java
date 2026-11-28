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

/**
 * Core logic for sorting items from player inventory into nearby chests.
 * Items are only moved to chests that already contain a matching item.
 */
public class AutoSortLogic {

    public static final int SORT_RADIUS = 5;

    /**
     * Main entry point: sorts items from player inventory into nearby chests.
     *
     * @param player The player whose inventory to sort
     * @return Total number of items moved
     */
    public static int sortInventory(Player player) {
        Level level = player.level();
        BlockPos playerPos = player.blockPosition();
        int totalMoved = 0;

        // Find all nearby containers (chests, barrels, etc.) within radius
        List<ChestInfo> nearbyChests = findNearbyContainers(level, playerPos, SORT_RADIUS);

        if (nearbyChests.isEmpty()) {
            AutoSortMod.LOGGER.info("AutoSort: No containers found within {} blocks", SORT_RADIUS);
            return 0;
        }

        AutoSortMod.LOGGER.info("AutoSort: Found {} containers nearby", nearbyChests.size());

        // Sort chests by distance (closest first)
        nearbyChests.sort(Comparator.comparingDouble(c -> c.pos.distSqr(playerPos)));

        // Process each slot in player inventory (slots 9-35, excluding hotbar 0-8)
        for (int slot = 9; slot < 36; slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.isEmpty()) continue;

            // Try to move this stack to a matching chest
            for (ChestInfo chest : nearbyChests) {
                if (stack.isEmpty()) break; // Stack fully moved

                int moved = tryMoveItemToContainer(chest, stack);
                if (moved > 0) {
                    totalMoved += moved;
                }
            }
        }

        return totalMoved;
    }

    /**
     * Finds all valid containers (chests, barrels, shulker boxes) within the given radius.
     * Excludes unopened loot chests to prevent griefing loot tables.
     */
    private static List<ChestInfo> findNearbyContainers(Level level, BlockPos center, int radius) {
        List<ChestInfo> containers = new ArrayList<>();
        Set<BlockPos> visited = new HashSet<>();

        BlockPos.MutableBlockPos mutablePos = new BlockPos.MutableBlockPos();

        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    // Skip positions outside spherical radius
                    if (x * x + y * y + z * z > radius * radius) continue;

                    mutablePos.set(center.getX() + x, center.getY() + y, center.getZ() + z);
                    BlockPos pos = mutablePos.immutable();

                    if (visited.contains(pos)) continue;
                    visited.add(pos);

                    BlockEntity blockEntity = level.getBlockEntity(pos);
                    if (blockEntity == null) continue;

                    // Skip loot chests that haven't been opened (to not break loot tables)
                    if (blockEntity instanceof RandomizableContainerBlockEntity randomizable) {
                        if (randomizable.getLootTable() != null) {
                            continue; // Skip unlooted natural chests
                        }
                    }

                    // Check if this block entity is a container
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

    /**
     * Attempts to move items from the player's stack into the given container.
     * Only moves items if a matching item already exists in the container.
     *
     * @param chest The target container
     * @param stack The item stack to try to move (modified in place)
     * @return Number of items moved
     */
    private static int tryMoveItemToContainer(ChestInfo chest, ItemStack stack) {
        Container container = chest.container;
        int containerSize = container.getContainerSize();

        // Step 1: Check if there's a matching item in the container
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
            return 0; // No matching item in this container
        }

        // Step 2: Calculate how many items we can move
        int toMove;

        if (matchingSlot >= 0 && spaceInMatchingSlot > 0) {
            // Add to existing stack
            toMove = Math.min(stack.getCount(), spaceInMatchingSlot);
            ItemStack existing = container.getItem(matchingSlot);
            existing.grow(toMove);
            container.setItem(matchingSlot, existing);
        } else {
            // Matching item exists but slot is full, find an empty slot
            int emptySlot = -1;
            for (int i = 0; i < containerSize; i++) {
                if (container.getItem(i).isEmpty()) {
                    emptySlot = i;
                    break;
                }
            }

            if (emptySlot == -1) {
                return 0; // Container is full
            }

            toMove = Math.min(stack.getCount(), stack.getMaxStackSize());
            ItemStack toInsert = stack.copy();
            toInsert.setCount(toMove);
            container.setItem(emptySlot, toInsert);
        }

        // Step 3: Remove from player inventory
        stack.shrink(toMove);
        chest.blockEntity.setChanged();

        return toMove;
    }

    /**
     * Checks if two item stacks can be merged (same item, same tags/NBT).
     */
    private static boolean canStackWith(ItemStack a, ItemStack b) {
        return ItemStack.isSameItemSameTags(a, b);
    }

    /**
     * Helper class to hold container information.
     */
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
