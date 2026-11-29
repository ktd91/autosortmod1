package com.autosortmod.client;

import com.autosortmod.AutoSortMod;
import com.autosortmod.network.AutoSortPacket;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Client-side event handler that adds a sort button to the player inventory screen.
 * Only loaded on the client distribution.
 */
@Mod.EventBusSubscriber(modid = AutoSortMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public class AutoSortClientEvents {

    private static final int BUTTON_WIDTH = 60;
    private static final int BUTTON_HEIGHT = 16;

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (event.getScreen() instanceof InventoryScreen inventoryScreen) {
            // Calculate position relative to the inventory GUI
            int guiLeft = (inventoryScreen.width - 176) / 2;
            int guiTop = (inventoryScreen.height - 166) / 2;

            // Place button to the right of the player model area
            int buttonX = guiLeft + 115;
            int buttonY = guiTop + 58;

            Button sortButton = Button.builder(
                    Component.literal("\u00A76\u2B07 Sort"),
                    button -> {
                        // Send packet to server to perform the sort
                        AutoSortMod.NETWORK_CHANNEL.sendToServer(new AutoSortPacket());
                    }
            )
            .bounds(buttonX, buttonY, BUTTON_WIDTH, BUTTON_HEIGHT)
            .build();

            event.addListener(sortButton);
        }
    }
}
