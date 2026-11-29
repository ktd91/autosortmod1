@echo off
chcp 65001 >nul
echo.
echo ========================================
echo   AutoSort Mod - Автоматическая установка
echo ========================================
echo.

REM Создаём папку проекта
if not exist "C:\AutoSortMod" mkdir "C:\AutoSortMod"
cd /d "C:\AutoSortMod"

echo [1/7] Создаём структуру папок...
if not exist "src\main\java\com\autosortmod\client" mkdir "src\main\java\com\autosortmod\client"
if not exist "src\main\java\com\autosortmod\network" mkdir "src\main\java\com\autosortmod\network"
if not exist "src\main\resources\META-INF" mkdir "src\main\resources\META-INF"

echo [2/7] Создаём build.gradle...
(
echo plugins {
echo     id 'eclipse'
echo     id 'idea'
echo     id 'maven-publish'
echo     id 'net.minecraftforge.gradle' version '[6.0,6.2^)'
echo }
echo.
echo version = '1.0.0'
echo group = 'com.autosortmod'
echo.
echo base {
echo     archivesName = 'autosortmod'
echo }
echo.
echo java.toolchain.languageVersion = JavaLanguageVersion.of^(17^)
echo.
echo minecraft {
echo     mappings channel: 'official', version: '1.20.1'
echo.
echo     runs {
echo         client {
echo             workingDirectory project.file^('run'^)
echo             property 'forge.logging.markers', 'REGISTRIES'
echo             property 'forge.logging.console.level', 'debug'
echo             mods {
echo                 autosortmod {
echo                     source sourceSets.main
echo                 }
echo             }
echo         }
echo.
echo         server {
echo             workingDirectory project.file^('run'^)
echo             property 'forge.logging.markers', 'REGISTRIES'
echo             property 'forge.logging.console.level', 'debug'
echo             mods {
echo                 autosortmod {
echo                     source sourceSets.main
echo                 }
echo             }
echo         }
echo     }
echo }
echo.
echo sourceSets.main.resources { srcDir 'src/generated/resources' }
echo.
echo repositories {
echo     mavenCentral^(^)
echo }
echo.
echo dependencies {
echo     minecraft 'net.minecraftforge:forge:1.20.1-47.2.0'
echo }
echo.
echo tasks.named^('processResources', ProcessResources^).configure {
echo     var replaceProperties = [
echo             minecraft_version: '1.20.1',
echo             minecraft_version_range: '[1.20.1,1.21^)',
echo             forge_version: '47.2.0',
echo             forge_version_range: '[47,^)',
echo             mod_id: 'autosortmod',
echo             mod_name: 'AutoSort Mod',
echo             mod_license: 'MIT',
echo             mod_version: '1.0.0',
echo             mod_authors: 'AutoSort',
echo             mod_description: 'Automatically sort items into nearby chests'
echo     ]
echo     inputs.properties replaceProperties
echo.
echo     filesMatching^(['META-INF/mods.toml', 'pack.mcmeta'^]) {
echo         expand replaceProperties + [project: project]
echo     }
echo }
echo.
echo tasks.named^('jar', Jar^).configure {
echo     manifest {
echo         attributes^([
echo                 "Specification-Title"     : "autosortmod",
echo                 "Specification-Vendor"    : "autosortmod",
echo                 "Specification-Version"   : "1",
echo                 "Implementation-Title"    : project.name,
echo                 "Implementation-Version"  : project.jar.archiveVersion,
echo                 "Implementation-Vendor"   : "autosortmod",
echo                 "Implementation-Timestamp": new Date^(^).format^("yyyy-MM-dd'T'HH:mm:ssZ"^)
echo         ]^)
echo     }
echo     finalizedBy 'reobfJar'
echo }
echo.
echo publishing {
echo     publications {
echo         register^('mavenJava', MavenPublication^) {
echo             artifact jar
echo         }
echo     }
echo     repositories {
echo         maven {
echo             url "file://${project.projectDir}/mcmodsrepo"
echo         }
echo     }
echo }
) > build.gradle

echo [3/7] Создаём AutoSortMod.java...
(
echo package com.autosortmod;
echo.
echo import com.autosortmod.network.AutoSortPacket;
echo import net.minecraft.resources.ResourceLocation;
echo import net.minecraftforge.common.MinecraftForge;
echo import net.minecraftforge.eventbus.api.IEventBus;
echo import net.minecraftforge.fml.common.Mod;
echo import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
echo import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
echo import net.minecraftforge.network.NetworkRegistry;
echo import net.minecraftforge.network.simple.SimpleChannel;
echo import org.apache.logging.log4j.LogManager;
echo import org.apache.logging.log4j.Logger;
echo.
echo @Mod^(AutoSortMod.MOD_ID^)
echo public class AutoSortMod {
echo.
echo     public static final String MOD_ID = "autosortmod";
echo     public static final Logger LOGGER = LogManager.getLogger^(^);
echo.
echo     private static final String PROTOCOL_VERSION = "1";
echo     public static final SimpleChannel NETWORK_CHANNEL = NetworkRegistry.newSimpleChannel^(
echo             new ResourceLocation^(MOD_ID, "main"^),
echo             ^(^) -^> PROTOCOL_VERSION,
echo             PROTOCOL_VERSION::equals,
echo             PROTOCOL_VERSION::equals
echo     ^);
echo.
echo     public AutoSortMod^(^) {
echo         IEventBus modEventBus = FMLJavaModLoadingContext.get^(^).getModEventBus^(^);
echo         modEventBus.addListener^(this::commonSetup^);
echo         MinecraftForge.EVENT_BUS.register^(this^);
echo         LOGGER.info^("AutoSort Mod initialized!"^);
echo     }
echo.
echo     private void commonSetup^(final FMLCommonSetupEvent event^) {
echo         int packetId = 0;
echo         NETWORK_CHANNEL.registerMessage^(
echo                 packetId++,
echo                 AutoSortPacket.class,
echo                 AutoSortPacket::encode,
echo                 AutoSortPacket::decode,
echo                 AutoSortPacket::handle
echo         ^);
echo     }
echo }
) > "src\main\java\com\autosortmod\AutoSortMod.java"

echo [4/7] Создаём AutoSortLogic.java...
(
echo package com.autosortmod;
echo.
echo import net.minecraft.core.BlockPos;
echo import net.minecraft.world.Container;
echo import net.minecraft.world.entity.player.Player;
echo import net.minecraft.world.item.ItemStack;
echo import net.minecraft.world.level.Level;
echo import net.minecraft.world.level.block.entity.BlockEntity;
echo import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
echo.
echo import java.util.ArrayList;
echo import java.util.Comparator;
echo import java.util.HashSet;
echo import java.util.List;
echo import java.util.Set;
echo.
echo public class AutoSortLogic {
echo.
echo     public static final int SORT_RADIUS = 5;
echo.
echo     public static int sortInventory^(Player player^) {
echo         Level level = player.level^(^);
echo         BlockPos playerPos = player.blockPosition^(^);
echo         int totalMoved = 0;
echo.
echo         List^<ChestInfo^> nearbyChests = findNearbyContainers^(level, playerPos, SORT_RADIUS^);
echo.
echo         if ^(nearbyChests.isEmpty^(^)^) {
echo             return 0;
echo         }
echo.
echo         nearbyChests.sort^(Comparator.comparingDouble^(c -^> c.pos.distSqr^(playerPos^)^)^);
echo.
echo         for ^(int slot = 9; slot ^< 36; slot++^) {
echo             ItemStack stack = player.getInventory^(^).getItem^(slot^);
echo             if ^(stack.isEmpty^(^)^) continue;
echo.
echo             for ^(ChestInfo chest : nearbyChests^) {
echo                 if ^(stack.isEmpty^(^)^) break;
echo                 int moved = tryMoveItemToContainer^(chest, stack^);
echo                 if ^(moved ^> 0^) {
echo                     totalMoved += moved;
echo                 }
echo             }
echo         }
echo.
echo         return totalMoved;
echo     }
echo.
echo     private static List^<ChestInfo^> findNearbyContainers^(Level level, BlockPos center, int radius^) {
echo         List^<ChestInfo^> containers = new ArrayList^<^>(^);
echo         Set^<BlockPos^> visited = new HashSet^<^>(^);
echo         BlockPos.MutableBlockPos mutablePos = new BlockPos.MutableBlockPos^(^);
echo.
echo         for ^(int x = -radius; x ^<= radius; x++^) {
echo             for ^(int y = -radius; y ^<= radius; y++^) {
echo                 for ^(int z = -radius; z ^<= radius; z++^) {
echo                     if ^(x * x + y * y + z * z ^> radius * radius^) continue;
echo.
echo                     mutablePos.set^(center.getX^(^) + x, center.getY^(^) + y, center.getZ^(^) + z^);
echo                     BlockPos pos = mutablePos.immutable^(^);
echo.
echo                     if ^(visited.contains^(pos^)^) continue;
echo                     visited.add^(pos^);
echo.
echo                     BlockEntity blockEntity = level.getBlockEntity^(pos^);
echo                     if ^(blockEntity == null^) continue;
echo.
echo                     if ^(blockEntity instanceof RandomizableContainerBlockEntity randomizable^) {
echo                         if ^(randomizable.getLootTable^(^) != null^) {
echo                             continue;
echo                         }
echo                     }
echo.
echo                     if ^(blockEntity instanceof Container container^) {
echo                         if ^(container.getContainerSize^(^) ^> 0^) {
echo                             containers.add^(new ChestInfo^(pos, container, blockEntity^)^);
echo                         }
echo                     }
echo                 }
echo             }
echo         }
echo.
echo         return containers;
echo     }
echo.
echo     private static int tryMoveItemToContainer^(ChestInfo chest, ItemStack stack^) {
echo         Container container = chest.container;
echo         int containerSize = container.getContainerSize^(^);
echo.
echo         boolean hasMatch = false;
echo         int matchingSlot = -1;
echo         int spaceInMatchingSlot = 0;
echo.
echo         for ^(int i = 0; i ^< containerSize; i++^) {
echo             ItemStack chestStack = container.getItem^(i^);
echo             if ^(chestStack.isEmpty^(^)^) continue;
echo.
echo             if ^(canStackWith^(chestStack, stack^)^) {
echo                 hasMatch = true;
echo                 int remaining = chestStack.getMaxStackSize^(^) - chestStack.getCount^(^);
echo                 if ^(remaining ^> 0^) {
echo                     matchingSlot = i;
echo                     spaceInMatchingSlot = remaining;
echo                 }
echo                 break;
echo             }
echo         }
echo.
echo         if ^(!hasMatch^) {
echo             return 0;
echo         }
echo.
echo         int toMove;
echo.
echo         if ^(matchingSlot ^>= 0 ^&^& spaceInMatchingSlot ^> 0^) {
echo             toMove = Math.min^(stack.getCount^(^), spaceInMatchingSlot^);
echo             ItemStack existing = container.getItem^(matchingSlot^);
echo             existing.grow^(toMove^);
echo             container.setItem^(matchingSlot, existing^);
echo         } else {
echo             int emptySlot = -1;
echo             for ^(int i = 0; i ^< containerSize; i++^) {
echo                 if ^(container.getItem^(i^).isEmpty^(^)^) {
echo                     emptySlot = i;
echo                     break;
echo                 }
echo             }
echo.
echo             if ^(emptySlot == -1^) {
echo                 return 0;
echo             }
echo.
echo             toMove = Math.min^(stack.getCount^(^), stack.getMaxStackSize^(^)^);
echo             ItemStack toInsert = stack.copy^(^);
echo             toInsert.setCount^(toMove^);
echo             container.setItem^(emptySlot, toInsert^);
echo         }
echo.
echo         stack.shrink^(toMove^);
echo         chest.blockEntity.setChanged^(^);
echo.
echo         return toMove;
echo     }
echo.
echo     private static boolean canStackWith^(ItemStack a, ItemStack b^) {
echo         return ItemStack.isSameItemSameTags^(a, b^);
echo     }
echo.
echo     private static class ChestInfo {
echo         final BlockPos pos;
echo         final Container container;
echo         final BlockEntity blockEntity;
echo.
echo         ChestInfo^(BlockPos pos, Container container, BlockEntity blockEntity^) {
echo             this.pos = pos;
echo             this.container = container;
echo             this.blockEntity = blockEntity;
echo         }
echo     }
echo }
) > "src\main\java\com\autosortmod\AutoSortLogic.java"

echo [5/7] Создаём AutoSortClientEvents.java...
(
echo package com.autosortmod.client;
echo.
echo import com.autosortmod.AutoSortMod;
echo import com.autosortmod.network.AutoSortPacket;
echo import net.minecraft.client.gui.components.Button;
echo import net.minecraft.client.gui.screens.inventory.InventoryScreen;
echo import net.minecraft.network.chat.Component;
echo import net.minecraftforge.api.distmarker.Dist;
echo import net.minecraftforge.client.event.ScreenEvent;
echo import net.minecraftforge.eventbus.api.SubscribeEvent;
echo import net.minecraftforge.fml.common.Mod;
echo.
echo @Mod.EventBusSubscriber^(modid = AutoSortMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT^)
echo public class AutoSortClientEvents {
echo.
echo     private static final int BUTTON_WIDTH = 60;
echo     private static final int BUTTON_HEIGHT = 16;
echo.
echo     @SubscribeEvent
echo     public static void onScreenInit^(ScreenEvent.Init.Post event^) {
echo         if ^(event.getScreen^(^) instanceof InventoryScreen inventoryScreen^) {
echo             int guiLeft = ^(inventoryScreen.width - 176^) / 2;
echo             int guiTop = ^(inventoryScreen.height - 166^) / 2;
echo.
echo             int buttonX = guiLeft + 115;
echo             int buttonY = guiTop + 58;
echo.
echo             Button sortButton = Button.builder^(
echo                     Component.literal^("\u00A76\u2B07 Sort"^),
echo                     button -^> {
echo                         AutoSortMod.NETWORK_CHANNEL.sendToServer^(new AutoSortPacket^(^)^);
echo                     }
echo             ^)
echo             .bounds^(buttonX, buttonY, BUTTON_WIDTH, BUTTON_HEIGHT^)
echo             .build^(^);
echo.
echo             event.addListener^(sortButton^);
echo         }
echo     }
echo }
) > "src\main\java\com\autosortmod\client\AutoSortClientEvents.java"

echo [6/7] Создаём AutoSortPacket.java...
(
echo package com.autosortmod.network;
echo.
echo import com.autosortmod.AutoSortLogic;
echo import com.autosortmod.AutoSortMod;
echo import net.minecraft.network.FriendlyByteBuf;
echo import net.minecraft.server.level.ServerPlayer;
echo import net.minecraft.network.chat.Component;
echo import net.minecraftforge.network.NetworkEvent;
echo.
echo import java.util.function.Supplier;
echo.
echo public class AutoSortPacket {
echo.
echo     public AutoSortPacket^(^) {
echo     }
echo.
echo     public static void encode^(AutoSortPacket msg, FriendlyByteBuf buf^) {
echo     }
echo.
echo     public static AutoSortPacket decode^(FriendlyByteBuf buf^) {
echo         return new AutoSortPacket^(^);
echo     }
echo.
echo     public static void handle^(AutoSortPacket msg, Supplier^<NetworkEvent.Context^> ctx^) {
echo         ctx.get^(^).enqueueWork^(-^> {
echo             ServerPlayer player = ctx.get^(^).getSender^(^);
echo             if ^(player == null^) return;
echo.
echo             int moved = AutoSortLogic.sortInventory^(player^);
echo.
echo             if ^(moved ^> 0^) {
echo                 player.sendSystemMessage^(
echo                     Component.literal^("\u00A7a[AutoSort] \u00A7fMoved items: \u00A7e" + moved^)
echo                 ^);
echo             } else {
echo                 player.sendSystemMessage^(
echo                     Component.literal^("\u00A7c[AutoSort] \u00A7fNothing to sort or no chests found!"^)
echo                 ^);
echo             }
echo         }^);
echo         ctx.get^(^).setPacketHandled^(true^);
echo     }
echo }
) > "src\main\java\com\autosortmod\network\AutoSortPacket.java"

echo [7/7] Создаём mods.toml...
(
echo modLoader="javafml"
echo loaderVersion="[47,^)"
echo license="MIT"
echo.
echo [[mods]]
echo modId="autosortmod"
echo version="1.0.0"
echo displayName="AutoSort Mod"
echo description='''Automatically sort items into nearby chests'''
echo authors="AutoSort"
echo.
echo [[dependencies.autosortmod]]
echo     modId="forge"
echo     mandatory=true
echo     versionRange="[47,^)"
echo     ordering="NONE"
echo     side="BOTH"
echo.
echo [[dependencies.autosortmod]]
echo     modId="minecraft"
echo     mandatory=true
echo     versionRange="[1.20.1,1.21^)"
echo     ordering="NONE"
echo     side="BOTH"
) > "src\main\resources\META-INF\mods.toml"

echo.
echo ========================================
echo   ГОТОВО! Все файлы созданы!
echo ========================================
echo.
echo Теперь нужно:
echo 1. Скопировать gradlew.bat и gradle\ из MDK в C:\AutoSortMod\
echo 2. Открыть cmd в C:\AutoSortMod\
echo 3. Выполнить: gradlew.bat build
echo 4. Готовый мод будет в build\libs\
echo.
pause
