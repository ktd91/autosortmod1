package com.autosortmod;

import com.autosortmod.network.AutoSortPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(AutoSortMod.MOD_ID)
public class AutoSortMod {

    public static final String MOD_ID = "autosortmod";
    public static final Logger LOGGER = LogManager.getLogger();

    // Network channel
    private static final String PROTOCOL_VERSION = "1";
    public static final SimpleChannel NETWORK_CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(MOD_ID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );

    public AutoSortMod() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        modEventBus.addListener(this::commonSetup);

        // Register on Forge event bus (client events are handled internally with side checks)
        MinecraftForge.EVENT_BUS.register(this);

        LOGGER.info("AutoSort Mod initialized!");
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        LOGGER.info("AutoSort Mod common setup - registering packets");

        // Register network packets
        int packetId = 0;
        NETWORK_CHANNEL.registerMessage(
                packetId++,
                AutoSortPacket.class,
                AutoSortPacket::encode,
                AutoSortPacket::decode,
                AutoSortPacket::handle
        );
    }
}
