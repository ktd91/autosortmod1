package ru.smartsorter;

import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.ChestMenu;

/**
 * Клиент не знает точную позицию открытого сундука (в 1.20.1 у ChestMenu
 * нет публичного getBlockPos()). Отправляем на сервер "нулевой" маркер —
 * сервер сам определит открытый сундук через ChestPosTracker.
 */
public final class ChestPosResolver {

    private ChestPosResolver() {}

    public static BlockPos resolve(ChestMenu menu) {
        return BlockPos.ZERO; // сервер разберётся сам
    }
}
