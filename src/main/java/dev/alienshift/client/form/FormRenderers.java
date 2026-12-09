package dev.alienshift.client.form;

import dev.alienshift.AlienShift;
import dev.alienshift.Config;
import dev.alienshift.form.ShiftForm;
import dev.alienshift.form.ShiftForms;
import dev.alienshift.server.ShiftServer;
import dev.alienshift.shift.ShiftState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderArmEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jetbrains.annotations.Nullable;

/** Swaps the player's model for the form's model, in the world and for the first-person arms. */
@EventBusSubscriber(modid = AlienShift.MOD_ID, value = Dist.CLIENT)
public final class FormRenderers {
    private static final ResourceLocation QUICKSHIFT_ARMS = AlienShift.id("textures/entity/quickshift_arms.png");
    private static final ResourceLocation QUICKSHIFT_ARMS_GLOW = AlienShift.id("textures/entity/quickshift_arms_glowmask.png");

    private static QuickshiftRenderer quickshift;

    @SubscribeEvent
    static void createRenderers(EntityRenderersEvent.AddLayers event) {
        quickshift = new QuickshiftRenderer(event.getContext());
    }

    /** The form whose model this player shows right now, if it has one. */
    @Nullable
    static ShiftForm shownForm(Player player) {
        ShiftState s = ShiftServer.state(player);
        if (!s.formShown(Config.timings())) return null;
        return ShiftServer.form(s).filter(f -> f == ShiftForms.QUICKSHIFT).orElse(null);
    }

    @SubscribeEvent
    static void onRenderPlayer(RenderPlayerEvent.Pre event) {
        if (quickshift == null || !(event.getEntity() instanceof AbstractClientPlayer player)) return;
        if (shownForm(player) == null) return;
        event.setCanceled(true);
        float partial = event.getPartialTick();
        float yaw = Mth.lerp(partial, player.yRotO, player.getYRot());
        var pose = event.getPoseStack();
        pose.pushPose();
        float debugYaw = FormDebug.yaw();
        if (debugYaw != 0) pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(debugYaw));
        ShiftState s = ShiftServer.state(player);
        // phasing: the whole body turns to see-through mercury
        QuickshiftRenderer.tintAlpha = s.abilityActive() ? 0.5f : 0f;
        quickshift.render(player, yaw, partial, pose, event.getMultiBufferSource(), event.getPackedLight());
        // afterimages along the recent path
        ArrayDeque<Vec3> trail = TRAILS.get(player.getId());
        if (trail != null) {
            Vec3 now = player.getPosition(partial);
            Vec3 eye = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            int i = 0;
            for (Vec3 at : trail) {
                i++;
                Vec3 offset = at.subtract(now);
                if (offset.lengthSqr() < 0.09) continue;
                // a ghost right in front of the camera would fill the screen: fade it out there
                double near = at.add(0, player.getBbHeight() * 0.5, 0).distanceTo(eye);
                float fade = (float) Mth.clamp((near - 1.5) / 2.0, 0, 1);
                if (fade <= 0) continue;
                pose.pushPose();
                pose.translate(offset.x, offset.y, offset.z);
                QuickshiftRenderer.tintAlpha = 0.34f * fade * (1f - (i - 1f) / TRAIL_LENGTH);
                quickshift.render(player, yaw, partial, pose, event.getMultiBufferSource(), event.getPackedLight());
                pose.popPose();
            }
        }
        QuickshiftRenderer.tintAlpha = 0f;
        pose.popPose();
    }

    private static final int TRAIL_LENGTH = 5;
    private static final Map<Integer, ArrayDeque<Vec3>> TRAILS = new HashMap<>();

    /** Records where fast-moving forms have been, for their afterimages; the trail shrinks when they slow down. */
    @SubscribeEvent
    static void recordTrails(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) return;
        for (Player player : mc.level.players()) {
            ArrayDeque<Vec3> trail = TRAILS.computeIfAbsent(player.getId(), k -> new ArrayDeque<>());
            boolean fast = shownForm(player) != null
                    && (ShiftServer.state(player).abilityActive() || (player.isSprinting() && player.getDeltaMovement().horizontalDistanceSqr() > 0.04));
            if (fast) {
                trail.addFirst(player.position());
                while (trail.size() > TRAIL_LENGTH) trail.removeLast();
            } else {
                trail.pollLast();
            }
        }
        TRAILS.entrySet().removeIf(e -> e.getValue().isEmpty());
    }

    @SubscribeEvent
    static void onRenderArm(RenderArmEvent event) {
        AbstractClientPlayer player = event.getPlayer();
        if (shownForm(player) == null) return;
        if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) return;
        event.setCanceled(true);
        PlayerModel<AbstractClientPlayer> model = renderer.getModel();
        model.attackTime = 0f;
        model.crouching = false;
        model.swimAmount = 0f;
        model.setupAnim(player, 0f, 0f, 0f, 0f, 0f);
        ModelPart arm = event.getArm() == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        arm.xRot = 0f;
        arm.render(event.getPoseStack(), event.getMultiBufferSource().getBuffer(RenderType.entityTranslucent(QUICKSHIFT_ARMS)),
                event.getPackedLight(), OverlayTexture.NO_OVERLAY);
        arm.render(event.getPoseStack(), event.getMultiBufferSource().getBuffer(RenderType.eyes(QUICKSHIFT_ARMS_GLOW)),
                event.getPackedLight(), OverlayTexture.NO_OVERLAY);
    }

    private FormRenderers() {}
}
