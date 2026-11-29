package ru.smartsorter;

import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

/** События жизненного цикла мода. */
public final class ModEvents {

    private ModEvents() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(ModEvents::onCommonSetup);
    }

    private static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(Network::register);
    }
}
