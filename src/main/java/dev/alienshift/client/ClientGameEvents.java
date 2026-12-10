package dev.alienshift.client;

import dev.alienshift.AlienShift;
import dev.alienshift.Config;
import dev.alienshift.network.ShiftActionPayload;
import dev.alienshift.server.ShiftServer;
import dev.alienshift.shift.ShiftPhase;
import dev.alienshift.shift.ShiftState;
import dev.alienshift.shift.ShiftTimings;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = AlienShift.MOD_ID, value = Dist.CLIENT)
public final class ClientGameEvents {
    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;

        while (ClientKeys.TOGGLE.consumeClick()) send(ShiftActionPayload.Action.TOGGLE);
        while (ClientKeys.NEXT.consumeClick()) send(ShiftActionPayload.Action.NEXT_FORM);
        while (ClientKeys.PREVIOUS.consumeClick()) send(ShiftActionPayload.Action.PREVIOUS_FORM);
        // the ability belongs to the form, not the device: the server checks the form itself
        while (ClientKeys.ABILITY.consumeClick()) PacketDistributor.sendToServer(new ShiftActionPayload(ShiftActionPayload.Action.ABILITY));
        while (ClientKeys.ULTIMATE.consumeClick()) PacketDistributor.sendToServer(new ShiftActionPayload(ShiftActionPayload.Action.ULTIMATE));

        if (mc.isPaused()) return;
        // Predict between server syncs so timers and flashes run smoothly. Every state change resyncs.
        ShiftTimings t = Config.timings();
        for (Player player : mc.level.players()) {
            ShiftState s = ShiftServer.state(player);
            if (s.phase() != ShiftPhase.IDLE || s.rechargeTicksLeft() > 0) s.tick(t);
        }
    }

    private static void send(ShiftActionPayload.Action action) {
        if (ShiftServer.hasDevice(Minecraft.getInstance().player)) {
            PacketDistributor.sendToServer(new ShiftActionPayload(action));
        }
    }

    @SubscribeEvent
    static void onFov(ComputeFovModifierEvent event) {
        ShiftState s = ShiftServer.state(event.getPlayer());
        // a speed form would otherwise blow the view wide open: vanilla widens it with the speed attribute
        if (s.phase() == dev.alienshift.shift.ShiftPhase.TRANSFORMED
                && ShiftServer.form(s).orElse(null) == dev.alienshift.form.ShiftForms.QUICKSHIFT) {
            float cap = s.ultimateActive() ? 1.3f : 1.18f;
            event.setNewFovModifier(Math.min(event.getNewFovModifier(), cap));
        }
        float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        event.setNewFovModifier(event.getNewFovModifier() * ShiftFx.fov(s, Config.timings(), partial)
                * dev.alienshift.client.form.FormDebug.zoom);
    }

    @SubscribeEvent
    static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Player player = Minecraft.getInstance().player;
        if (player == null) return;
        ShiftState s = ShiftServer.state(player);
        event.setRoll(event.getRoll() + ShiftFx.roll(s, Config.timings(), (float) event.getPartialTick()));
    }

    private ClientGameEvents() {}
}
