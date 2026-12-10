package dev.alienshift.client.form;

import dev.alienshift.AlienShift;
import dev.alienshift.client.GlowRenderer;
import dev.alienshift.server.ShiftServer;
import dev.alienshift.shift.ShiftState;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * Quickshift's luminous streaks: at speed, light trails stream back from the head, hands, feet and tail tip.
 * Each tick records where those points were; the streak is drawn through them, newest first, fading out.
 */
@EventBusSubscriber(modid = AlienShift.MOD_ID, value = Dist.CLIENT)
public final class SpeedStreaks {
    /** Anchor points in the body frame (x to the side, y up, z forward), in blocks for a scale-1 body. */
    private static final double[][] ANCHORS = {
            {0, 1.62, 0.12},        // head (crest)
            {0.40, 0.95, 0.0},      // hands
            {-0.40, 0.95, 0.0},
            {0.14, 0.15, 0.0},      // feet
            {-0.14, 0.15, 0.0},
            {0, 0.55, -0.85},       // tail tip
    };
    private static final int HEAD = 0, TAIL = 5;
    private static final int LENGTH = 9, OVERDRIVE_LENGTH = 16;
    private static final int COLOR = 0x83E9FF;

    private static final Map<Integer, List<ArrayDeque<Vec3>>> STREAKS = new HashMap<>();

    /** Moving fast enough to stream light: sprinting at speed, dashing, or in Overdrive. */
    static boolean fast(Player player) {
        if (FormRenderers.shownForm(player) == null) return false;
        ShiftState s = ShiftServer.state(player);
        if (s.abilityActive() || s.ultimateActive()) return true;
        double dx = player.getX() - player.xo, dz = player.getZ() - player.zo;
        return player.isSprinting() && dx * dx + dz * dz > 0.09;
    }

    @SubscribeEvent
    static void record(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) return;
        for (Player player : mc.level.players()) {
            boolean fast = fast(player);
            List<ArrayDeque<Vec3>> lines = STREAKS.get(player.getId());
            if (fast && lines == null) {
                lines = new ArrayList<>();
                for (int i = 0; i < ANCHORS.length; i++) lines.add(new ArrayDeque<>());
                STREAKS.put(player.getId(), lines);
            }
            if (lines == null) continue;
            int max = ShiftServer.state(player).ultimateActive() ? OVERDRIVE_LENGTH : LENGTH;
            for (int i = 0; i < ANCHORS.length; i++) {
                ArrayDeque<Vec3> line = lines.get(i);
                if (fast) {
                    line.addFirst(anchor(player, i, 1f));
                    while (line.size() > max) line.removeLast();
                } else {
                    // a stopped streak drains from its tail
                    line.pollLast();
                    line.pollLast();
                }
            }
        }
        for (Iterator<List<ArrayDeque<Vec3>>> it = STREAKS.values().iterator(); it.hasNext(); ) {
            if (it.next().stream().allMatch(ArrayDeque::isEmpty)) it.remove();
        }
    }

    @SubscribeEvent
    static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER || STREAKS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Camera camera = event.getCamera();
        Vec3 cam = camera.getPosition();
        Matrix4f m = event.getPoseStack().last().pose();
        for (Map.Entry<Integer, List<ArrayDeque<Vec3>>> e : STREAKS.entrySet()) {
            if (!(mc.level.getEntity(e.getKey()) instanceof Player player)) continue;
            boolean overdrive = ShiftServer.state(player).ultimateActive();
            boolean self = player == mc.player && !camera.isDetached();
            float width = (overdrive ? 0.13f : 0.09f) * player.getScale();
            float alpha = overdrive ? 0.95f : 0.7f;
            List<ArrayDeque<Vec3>> lines = e.getValue();
            for (int i = 0; i < ANCHORS.length; i++) {
                // seen from inside the head, its own head and tail streaks would only cover the view
                if (self && (i == HEAD || i == TAIL)) continue;
                ArrayDeque<Vec3> line = lines.get(i);
                if (line.isEmpty()) continue;
                List<Vec3> pts = new ArrayList<>(line.size() + 1);
                if (fast(player)) pts.add(anchor(player, i, partial).subtract(cam));
                for (Vec3 p : line) pts.add(p.subtract(cam));
                GlowRenderer.drawRibbon(m, pts, width, COLOR, alpha);
            }
        }
    }

    /** Where anchor {@code i} of this player is, in world coordinates. */
    private static Vec3 anchor(Player player, int i, float partial) {
        double[] a = ANCHORS[i];
        float s = player.getScale();
        float yaw = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot) * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yaw), fz = Mth.cos(yaw);   // forward
        double rx = -fz, rz = fx;                        // to the side
        Vec3 pos = player.getPosition(partial);
        return new Vec3(pos.x + (rx * a[0] + fx * a[2]) * s, pos.y + a[1] * s, pos.z + (rz * a[0] + fz * a[2]) * s);
    }

    private SpeedStreaks() {}
}
