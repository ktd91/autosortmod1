package ru.smartsorter;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Клиентские штуки: кнопка «Сортировать» в окне сундука + клавиша R.
 */
@Mod.EventBusSubscriber(modid = SmartSorterMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientEvents {

    private ClientEvents() {}

    /** Добавляем кнопку при открытии окна сундука (двойной сундук и баррель — тоже ChestScreen). */
    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof ContainerScreen screen)) return;
        if (!(screen.getMenu() instanceof ChestMenu)) return;
        if (!SmartSorterMod.ENABLE_BUTTON.get()) return;

        event.addListener(makeButton(screen));
    }

    private static Button makeButton(AbstractContainerScreen<?> screen) {
        String custom = SmartSorterMod.BUTTON_LABEL.get();
        Component label = (custom != null && !custom.isBlank())
                ? Component.literal(custom)
                : Component.translatable("button.smartsorter.sort");

        int w = 80, h = 20;
        // getGuiLeft()/getGuiTop()/getHeight() — публичные геттеры позиционирования окна
        int x = screen.getGuiLeft() - w - 6;                 // слева от окна сундука
        int winH = chestWindowHeight(screen);
        int y = screen.getGuiTop() + winH - h; // на уровне нижней части окна
        // Если слева нет места (окно прижато к краю экрана) — ставим под окно
        if (x < 4) x = screen.getGuiLeft();
        if (y + h > screen.getMinecraft().getWindow().getGuiScaledHeight() - 4) {
            y = screen.getGuiTop() + chestWindowHeight(screen) + 6;
        }

        return Button.builder(label, b -> sendSortRequest(screen)).bounds(x, y, w, h).build();
    }

    /** Высота окна сундука: 27 слотов -> 168px, 54 слота -> 222px (vanilla-формула). */
    private static int chestWindowHeight(AbstractContainerScreen<?> screen) {
        if (screen.getMenu() instanceof ChestMenu chestMenu) {
            int slots = chestMenu.getContainer().getContainerSize();
            int rows = Math.max(1, (slots + 8) / 9); // 27 -> 3 ряда, 54 -> 6 рядов
            return rows * 18 + 114;
        }
        return 168;
    }

    /** Отправляем на сервер запрос на сортировку для текущего открытого хранилища. */
    private static void sendSortRequest(AbstractContainerScreen<?> screen) {
        if (screen.getMenu() instanceof ChestMenu chestMenu) {
            Network.sendToServer(new SortRequestPacket(ChestPosResolver.resolve(chestMenu)));
        }
    }

    /** Клавиша R в открытом окне сундука — альтернатива кнопке. */
    @SubscribeEvent
    public static void onKeyPressed(ScreenEvent.KeyReleased.Post event) {
        if (!SmartSorterMod.ENABLE_HOTKEY.get()) return;
        if (!(event.getScreen() instanceof ContainerScreen screen)) return;
        if (!(screen.getMenu() instanceof ChestMenu)) return;
        if (event.getKeyCode() != com.mojang.blaze3d.platform.InputConstants.KEY_R) return;
        if (event.getModifiers() != 0) return; // без Shift/Ctrl/Alt

        sendSortRequest(screen);
    }
}
