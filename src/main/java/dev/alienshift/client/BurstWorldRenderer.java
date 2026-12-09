package dev.alienshift.client;

import dev.alienshift.AlienShift;
import dev.alienshift.Config;
import dev.alienshift.server.ShiftServer;
import dev.alienshift.shift.BurstProfile;
import dev.alienshift.shift.ShiftColors;
import dev.alienshift.shift.ShiftPhase;
import dev.alienshift.shift.ShiftState;
import dev.alienshift.shift.ShiftTimings;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Draws every player's device glow, burst glow and shockwave (billboards) and spikes (3D) in the world. */
@EventBusSubscriber(modid = AlienShift.MOD_ID, value = Dist.CLIENT)
public final class BurstWorldRenderer {
    @SubscribeEvent
    static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        ShiftTimings t = Config.timings();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Camera camera = event.getCamera();
        Vec3 cam = camera.getPosition();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate();
        Vector3f up = new Vector3f(camera.getUpVector());
        Matrix4f m = event.getPoseStack().last().pose();

        for (Player player : mc.level.players()) {
            ShiftState s = ShiftServer.state(player);
            if (s.phase() == ShiftPhase.IDLE) continue;
            // The local player in first person gets the screen-space version instead (ShiftHud).
            boolean self = player == mc.player && !camera.isDetached();

            Vec3 pos = player.getPosition(partial);
            float glow = ShiftFx.deviceGlow(s, t, partial);
            if (glow > 0 && !self) {
                Vec3 wrist = wrist(player, pos, partial).subtract(cam);
                GlowRenderer.drawSpot(m, new Vector3f((float) wrist.x, (float) wrist.y, (float) wrist.z), right, up,
                        0.35f * player.getScale(), ShiftFx.deviceColor(s), glow);
            }

            BurstProfile.Frame f = ShiftFx.frame(s, t, partial);
            if (f == BurstProfile.Frame.NONE) continue;
            int color = ShiftColors.burst(s);
            float scale = player.getScale();
            Vec3 centre = pos.add(0, player.getBbHeight() * 0.5, 0).subtract(cam);
            if (!self) {
                GlowRenderer.drawGlowAndRing(m, new Vector3f((float) centre.x, (float) centre.y, (float) centre.z),
                        right, up, 0.6f * scale, f, color);
            }
            // From inside, the spikes surround the camera and point at you.
            float halfWidth = self ? 0.9f : 0.45f * scale;
            float halfHeight = self ? 1.3f : player.getBbHeight() * 0.5f;
            if (!self) {
                GlowRenderer.drawBlob(m, centre, f, halfWidth, halfHeight, player.tickCount + partial, color);
            }
            GlowRenderer.drawSpikes(m, centre, SpikeField.of(player.getId()), f, scale, halfWidth, halfHeight,
                    self ? 1.1f : 0f, color);
        }
    }

    /** Right wrist of a player with arms hanging, in world coordinates. */
    static Vec3 wrist(Player player, Vec3 pos, float partial) {
        float yaw = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot) * Mth.DEG_TO_RAD;
        float scale = player.getScale();
        Vec3 forward = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        Vec3 rightSide = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw));
        return pos.add(rightSide.scale(0.38 * scale)).add(forward.scale(0.05 * scale)).add(0, 0.72 * scale, 0);
    }

    private BurstWorldRenderer() {}
}
