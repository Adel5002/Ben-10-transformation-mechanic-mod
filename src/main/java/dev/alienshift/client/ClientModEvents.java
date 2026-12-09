package dev.alienshift.client;

import dev.alienshift.AlienShift;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

@EventBusSubscriber(modid = AlienShift.MOD_ID, value = Dist.CLIENT)
public final class ClientModEvents {
    @SubscribeEvent
    static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(ClientKeys.TOGGLE);
        event.register(ClientKeys.NEXT);
        event.register(ClientKeys.PREVIOUS);
    }

    @SubscribeEvent
    static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS, AlienShift.id("shift_flash"), ShiftHud::renderFlash);
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, AlienShift.id("shift_panel"), ShiftHud::renderPanel);
    }

    private ClientModEvents() {}
}
