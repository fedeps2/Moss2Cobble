package com.moss2cobble;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(Moss2Cobble.MODID)
public class Moss2Cobble {
    public static final String MODID = "moss2cobble";
    public static final Logger LOGGER = LoggerFactory.getLogger(MODID);

    public Moss2Cobble(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.COMMON, Moss2CobbleConfig.SPEC, "moss2cobble-common.toml");

        modEventBus.addListener(Moss2Cobble::onConfigReload);

        LOGGER.info("Moss2Cobble initialized");
    }

    private static void onConfigReload(ModConfigEvent event) {
        MossSpreader.invalidateCache();
    }
}