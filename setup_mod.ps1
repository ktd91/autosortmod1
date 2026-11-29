# ============================================
# AutoSort Mod - Автоматическая установка
# Запусти этот скрипт в PowerShell!
# ============================================

Write-Host ""
Write-Host "========================================" -ForegroundColor Cyan
Write-Host "  AutoSort Mod - Установка" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""

# Путь к проекту
$projectPath = "C:\AutoSortMod"

# Создаём папку проекта
if (!(Test-Path $projectPath)) {
    New-Item -ItemType Directory -Path $projectPath -Force | Out-Null
}
Set-Location $projectPath

# Создаём структуру папок
Write-Host "[1/8] Создаём структуру папок..." -ForegroundColor Yellow
$folders = @(
    "src\main\java\com\autosortmod\client",
    "src\main\java\com\autosortmod\network",
    "src\main\resources\META-INF"
)
foreach ($folder in $folders) {
    $fullPath = Join-Path $projectPath $folder
    if (!(Test-Path $fullPath)) {
        New-Item -ItemType Directory -Path $fullPath -Force | Out-Null
    }
}

# ============================================
# ФАЙЛ 1: build.gradle
# ============================================
Write-Host "[2/8] Создаём build.gradle..." -ForegroundColor Yellow
@'
plugins {
    id 'eclipse'
    id 'idea'
    id 'maven-publish'
    id 'net.minecraftforge.gradle' version '[6.0,6.2)'
}

version = '1.0.0'
group = 'com.autosortmod'

base {
    archivesName = 'autosortmod'
}

java.toolchain.languageVersion = JavaLanguageVersion.of(17)

minecraft {
    mappings channel: 'official', version: '1.20.1'

    runs {
        client {
            workingDirectory project.file('run')
            property 'forge.logging.markers', 'REGISTRIES'
            property 'forge.logging.console.level', 'debug'
            mods {
                autosortmod {
                    source sourceSets.main
                }
            }
        }

        server {
            workingDirectory project.file('run')
            property 'forge.logging.markers', 'REGISTRIES'
            property 'forge.logging.console.level', 'debug'
            mods {
                autosortmod {
                    source sourceSets.main
                }
            }
        }
    }
}

sourceSets.main.resources { srcDir 'src/generated/resources' }

repositories {
    mavenCentral()
}

dependencies {
    minecraft 'net.minecraftforge:forge:1.20.1-47.2.0'
}

tasks.named('processResources', ProcessResources).configure {
    var replaceProperties = [
            minecraft_version: '1.20.1',
            minecraft_version_range: '[1.20.1,1.21)',
            forge_version: '47.2.0',
            forge_version_range: '[47,)',
            mod_id: 'autosortmod',
            mod_name: 'AutoSort Mod',
            mod_license: 'MIT',
            mod_version: '1.0.0',
            mod_authors: 'AutoSort',
            mod_description: 'Automatically sort items into nearby chests'
    ]
    inputs.properties replaceProperties

    filesMatching(['META-INF/mods.toml', 'pack.mcmeta']) {
        expand replaceProperties + [project: project]
    }
}

tasks.named('jar', Jar).configure {
    manifest {
        attributes([
                "Specification-Title"     : "autosortmod",
                "Specification-Vendor"    : "autosortmod",
                "Specification-Version"   : "1",
                "Implementation-Title"    : project.name,
                "Implementation-Version"  : project.jar.archiveVersion,
                "Implementation-Vendor"   : "autosortmod",
                "Implementation-Timestamp": new Date().format("yyyy-MM-dd'T'HH:mm:ssZ")
        ])
    }
    finalizedBy 'reobfJar'
}

publishing {
    publications {
        register('mavenJava', MavenPublication) {
            artifact jar
        }
    }
    repositories {
        maven {
            url "file://${project.projectDir}/mcmodsrepo"
        }
    }
}
'@ | Set-Content -Path "$projectPath\build.gradle" -Encoding UTF8

# ============================================
# ФАЙЛ 2: AutoSortMod.java
# ============================================
Write-Host "[3/8] Создаём AutoSortMod.java..." -ForegroundColor Yellow
@'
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
        MinecraftForge.EVENT_BUS.register(this);
        LOGGER.info("AutoSort Mod initialized!");
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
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
'@ | Set-Content -Path "$projectPath\src\main\java\com\autosortmod\AutoSortMod.java" -Encoding UTF8

# ============================================
# ФАЙЛ 3: AutoSortLogic.java
# ============================================
Write-Host "[4/8] Создаём AutoSortLogic.java..." -ForegroundColor Yellow
@'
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
'@ | Set-Content -Path "$projectPath\src\main\java\com\autosortmod\AutoSortLogic.java" -Encoding UTF8

# ============================================
# ФАЙЛ 4: AutoSortClientEvents.java
# ============================================
Write-Host "[5/8] Создаём AutoSortClientEvents.java..." -ForegroundColor Yellow
@'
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

@Mod.EventBusSubscriber(modid = AutoSortMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public class AutoSortClientEvents {

    private static final int BUTTON_WIDTH = 60;
    private static final int BUTTON_HEIGHT = 16;

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (event.getScreen() instanceof InventoryScreen inventoryScreen) {
            int guiLeft = (inventoryScreen.width - 176) / 2;
            int guiTop = (inventoryScreen.height - 166) / 2;

            int buttonX = guiLeft + 115;
            int buttonY = guiTop + 58;

            Button sortButton = Button.builder(
                    Component.literal("\u00A76\u2B07 Sort"),
                    button -> {
                        AutoSortMod.NETWORK_CHANNEL.sendToServer(new AutoSortPacket());
                    }
            )
            .bounds(buttonX, buttonY, BUTTON_WIDTH, BUTTON_HEIGHT)
            .build();

            event.addListener(sortButton);
        }
    }
}
'@ | Set-Content -Path "$projectPath\src\main\java\com\autosortmod\client\AutoSortClientEvents.java" -Encoding UTF8

# ============================================
# ФАЙЛ 5: AutoSortPacket.java
# ============================================
Write-Host "[6/8] Создаём AutoSortPacket.java..." -ForegroundColor Yellow
@'
package com.autosortmod.network;

import com.autosortmod.AutoSortLogic;
import com.autosortmod.AutoSortMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class AutoSortPacket {

    public AutoSortPacket() {
    }

    public static void encode(AutoSortPacket msg, FriendlyByteBuf buf) {
    }

    public static AutoSortPacket decode(FriendlyByteBuf buf) {
        return new AutoSortPacket();
    }

    public static void handle(AutoSortPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;

            int moved = AutoSortLogic.sortInventory(player);

            if (moved > 0) {
                player.sendSystemMessage(
                    Component.literal("\u00A7a[AutoSort] \u00A7fMoved items: \u00A7e" + moved)
                );
            } else {
                player.sendSystemMessage(
                    Component.literal("\u00A7c[AutoSort] \u00A7fNothing to sort or no chests found!")
                );
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
'@ | Set-Content -Path "$projectPath\src\main\java\com\autosortmod\network\AutoSortPacket.java" -Encoding UTF8

# ============================================
# ФАЙЛ 6: mods.toml
# ============================================
Write-Host "[7/8] Создаём mods.toml..." -ForegroundColor Yellow
@'
modLoader="javafml"
loaderVersion="[47,)"
license="MIT"

[[mods]]
modId="autosortmod"
version="1.0.0"
displayName="AutoSort Mod"
description='''Automatically sort items into nearby chests'''
authors="AutoSort"

[[dependencies.autosortmod]]
    modId="forge"
    mandatory=true
    versionRange="[47,)"
    ordering="NONE"
    side="BOTH"

[[dependencies.autosortmod]]
    modId="minecraft"
    mandatory=true
    versionRange="[1.20.1,1.21)"
    ordering="NONE"
    side="BOTH"
'@ | Set-Content -Path "$projectPath\src\main\resources\META-INF\mods.toml" -Encoding UTF8

# ============================================
# ФАЙЛ 7: pack.mcmeta
# ============================================
Write-Host "[8/8] Создаём pack.mcmeta..." -ForegroundColor Yellow
@'
{
  "pack": {
    "description": "AutoSort Mod Resources",
    "pack_format": 15
  }
}
'@ | Set-Content -Path "$projectPath\src\main\resources\pack.mcmeta" -Encoding UTF8

# ============================================
# ГОТОВО!
# ============================================
Write-Host ""
Write-Host "========================================" -ForegroundColor Green
Write-Host "  ВСЕ ФАЙЛЫ СОЗДАНЫ!" -ForegroundColor Green
Write-Host "========================================" -ForegroundColor Green
Write-Host ""
Write-Host "Файлы созданы в: $projectPath" -ForegroundColor White
Write-Host ""
Write-Host "Теперь нужно:" -ForegroundColor Cyan
Write-Host "1. Скопировать из MDK в C:\AutoSortMod\:" -ForegroundColor White
Write-Host "   - gradlew.bat" -ForegroundColor White
Write-Host "   - gradlew" -ForegroundColor White  
Write-Host "   - Папку gradle\" -ForegroundColor White
Write-Host ""
Write-Host "2. Открыть cmd в C:\AutoSortMod\ и выполнить:" -ForegroundColor White
Write-Host "   gradlew.bat build" -ForegroundColor Yellow
Write-Host ""
Write-Host "3. Готовый мод: build\libs\autosortmod-1.0.0.jar" -ForegroundColor White
Write-Host ""
Write-Host "Нажми любую клавишу для выхода..." -ForegroundColor Gray
$null = $Host.UI.RawUI.ReadKey("NoEcho,IncludeKeyDown")
