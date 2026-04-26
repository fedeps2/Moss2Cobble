package com.moss2cobble;

import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.ModConfigSpec;

public class Moss2CobbleConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue ENABLED = BUILDER
            .comment("Enable Moss2Cobble functionality. When disabled, only vanilla moss spreading works (no additional blocks).")
            .translation("moss2cobble.configuration.enabled")
            .define("enabled", true);

    public static final ModConfigSpec.BooleanValue DISABLE_VANILLA_MOSS = BUILDER
            .comment("Disable ALL vanilla moss bonemeal spreading on moss blocks.",
                    "When enabled, bonemeal on moss blocks will NOT spread moss at all.",
                    "This only takes effect if 'enabled' is also true.")
            .translation("moss2cobble.configuration.disableVanillaMoss")
            .define("disableVanillaMoss", false);

    public static final ModConfigSpec.ConfigValue<List<? extends String>> ADDITIONAL_BLOCKS = BUILDER
            .comment("Additional blocks that can be converted to moss via bonemeal on moss blocks.",
                    "Format: namespace:block_id (e.g., minecraft:cobblestone)",
                    "These blocks are added ON TOP of the vanilla moss_replaceable blocks.")
            .translation("moss2cobble.configuration.additionalBlocks")
            .defineListAllowEmpty("additionalBlocks",
                    List.of("minecraft:cobblestone",
                            "minecraft:polished_andesite",
                            "minecraft:polished_diorite",
                            "minecraft:polished_granite"),
                    () -> "", Moss2CobbleConfig::validateBlockName);

    public static final ModConfigSpec.ConfigValue<List<? extends String>> EXCLUDED_BLOCKS = BUILDER
            .comment("Vanilla moss_replaceable blocks to EXCLUDE from moss bonemeal spreading.",
                    "Format: namespace:block_id (e.g., minecraft:stone)",
                    "Blocks listed here will NOT be converted even though vanilla would normally convert them.",
                    "This requires the mod to take full control of moss spreading (slight behavior difference possible).")
            .translation("moss2cobble.configuration.excludedBlocks")
            .defineListAllowEmpty("excludedBlocks",
                    List.of(),
                    () -> "", Moss2CobbleConfig::validateBlockName);

    static final ModConfigSpec SPEC = BUILDER.build();

    private static boolean validateBlockName(final Object obj) {
        if (!(obj instanceof String name)) return false;
        return BuiltInRegistries.BLOCK.containsKey(ResourceLocation.parse(name));
    }
}