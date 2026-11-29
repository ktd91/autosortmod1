package ru.smartsorter;

import com.mojang.logging.LogUtils;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/**
 * Smart Sorter — простой мод для Minecraft 1.20.1 (Forge).
 *
 * Открываешь сундук → нажимаешь кнопку «Сортировать» в левом нижнем углу
 * (или клавишу R) → все подходящие предметы из твоего инвентаря
 * автоматически раскладываются по сундукам рядом (радиус настраивается, по умолчанию 5).
 *
 * Предмет отправляется в сундук только если:
 *   1) такой же предмет (и та же прочность) там УЖЕ есть, либо
 *   2) в сундуке вообще пусто (там ему и место).
 */
@Mod(SmartSorterMod.MODID)
public class SmartSorterMod {

    public static final String MODID = "smartsorter";
    private static final Logger LOGGER = LogUtils.getLogger();

    /** Радиус поиска сундуков в блоках (настраивается в конфиге). */
    public static final ForgeConfigSpec.IntValue SORT_RADIUS;
    public static final ForgeConfigSpec.ConfigValue<String> BUTTON_LABEL;
    public static final ForgeConfigSpec.BooleanValue ENABLE_BUTTON;
    public static final ForgeConfigSpec.BooleanValue ENABLE_HOTKEY;
    public static final ForgeConfigSpec.BooleanValue ALLOW_EMPTY_CHESTS;

    public static final int MAX_RADIUS = 32;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();

        builder.comment("Основные настройки сортировки").push("general");

        SORT_RADIUS = builder
                .comment("Радиус поиска сундуков вокруг открытого сундука (в блоках).",
                        "По умолчанию 5. Можно ставить от 1 до " + MAX_RADIUS + ".")
                .defineInRange("sortRadius", 5, 1, MAX_RADIUS);

        ALLOW_EMPTY_CHESTS = builder
                .comment("Разрешить складывать ПЕРВЫЕ предметы в полностью пустые сундуки рядом.",
                        "Если false — предметы поедут только туда, где такой предмет уже лежит.")
                .define("allowEmptyChests", true);

        BUTTON_LABEL = builder
                .comment("Текст на кнопке в окне сундука (по умолчанию переводится на язык игры).")
                .define("buttonLabel", "");

        ENABLE_BUTTON = builder
                .comment("Показывать кнопку «Сортировать» в окне сундука.")
                .define("enableButton", true);

        ENABLE_HOTKEY = builder
                .comment("Разрешить сортировку клавишей R, когда открыт сундук.")
                .define("enableHotkey", true);

        builder.pop();
        CONFIG_SPEC = builder.build();
    }

    public static final ForgeConfigSpec CONFIG_SPEC;

    public SmartSorterMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModEvents.register(modBus);
        // Конфиг доступен из меню "Моды" в игре
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, CONFIG_SPEC, "smartsorter-client.toml");
        LOGGER.info("Smart Sorter загружен! Открой сундук и нажми кнопку «Сортировать».");
    }

    /** Актуальное значение радиуса из конфига (с защитой от дурака). */
    public static int radius() {
        int r = SORT_RADIUS.get();
        return Math.max(1, Math.min(MAX_RADIUS, r));
    }
}
