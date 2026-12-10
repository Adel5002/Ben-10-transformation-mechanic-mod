package dev.alienshift.client;

import dev.alienshift.AlienShift;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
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
        event.register(ClientKeys.ABILITY);
        event.register(ClientKeys.ULTIMATE);
    }

    @SubscribeEvent
    static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS, AlienShift.id("shift_flash"), ShiftHud::renderFlash);
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, AlienShift.id("shift_panel"), ShiftHud::renderPanel);
    }

    @SubscribeEvent
    static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) {
                renderer.addLayer(new ShiftGlowLayer(renderer));
            }
        }
    }

    private ClientModEvents() {}
}
