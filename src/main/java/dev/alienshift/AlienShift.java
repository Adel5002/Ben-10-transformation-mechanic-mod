package dev.alienshift;

import com.mojang.logging.LogUtils;
import dev.alienshift.network.ModNetwork;
import dev.alienshift.registry.ModAttachments;
import dev.alienshift.registry.ModItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import org.slf4j.Logger;

@Mod(AlienShift.MOD_ID)
public final class AlienShift {
    public static final String MOD_ID = "alienshift";
    public static final Logger LOGGER = LogUtils.getLogger();

    public AlienShift(IEventBus modEventBus, ModContainer modContainer) {
        ModItems.ITEMS.register(modEventBus);
        ModAttachments.ATTACHMENT_TYPES.register(modEventBus);
        modEventBus.addListener(ModNetwork::register);
        modEventBus.addListener(AlienShift::addCreative);
        modContainer.registerConfig(ModConfig.Type.SERVER, Config.SPEC);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    private static void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(ModItems.SHIFT_DEVICE);
        }
    }
}
