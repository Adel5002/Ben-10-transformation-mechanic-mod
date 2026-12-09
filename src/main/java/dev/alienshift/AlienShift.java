package dev.alienshift;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import org.slf4j.Logger;

@Mod(AlienShift.MOD_ID)
public final class AlienShift {
    public static final String MOD_ID = "alienshift";
    public static final Logger LOGGER = LogUtils.getLogger();

    public AlienShift(IEventBus modEventBus, ModContainer modContainer) {
        modEventBus.addListener(this::commonSetup);
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        LOGGER.info("AlienShift loaded: transform {} ticks, revert {} ticks, cinematic mode {}",
                Config.TRANSFORM_TICKS.get(), Config.REVERT_TICKS.get(), Config.CINEMATIC_MODE.get());
    }
}
