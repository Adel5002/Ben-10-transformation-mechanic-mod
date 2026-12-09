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
import org.jetbrains.annotations.Nullable;

/** Swaps the player's model for the form's model, in the world and for the first-person arms. */
@EventBusSubscriber(modid = AlienShift.MOD_ID, value = Dist.CLIENT)
public final class FormRenderers {
    private static final ResourceLocation SPRINTER_ARMS = AlienShift.id("textures/entity/sprinter_arms.png");
    private static final ResourceLocation SPRINTER_ARMS_GLOW = AlienShift.id("textures/entity/sprinter_arms_glowmask.png");

    private static SprinterRenderer sprinter;

    @SubscribeEvent
    static void createRenderers(EntityRenderersEvent.AddLayers event) {
        sprinter = new SprinterRenderer(event.getContext());
    }

    /** The form whose model this player shows right now, if it has one. */
    @Nullable
    static ShiftForm shownForm(Player player) {
        ShiftState s = ShiftServer.state(player);
        if (!s.formShown(Config.timings())) return null;
        return ShiftServer.form(s).filter(f -> f == ShiftForms.SPRINTER).orElse(null);
    }

    @SubscribeEvent
    static void onRenderPlayer(RenderPlayerEvent.Pre event) {
        if (sprinter == null || !(event.getEntity() instanceof AbstractClientPlayer player)) return;
        if (shownForm(player) == null) return;
        event.setCanceled(true);
        float partial = event.getPartialTick();
        float yaw = Mth.lerp(partial, player.yRotO, player.getYRot());
        var pose = event.getPoseStack();
        pose.pushPose();
        float debugYaw = FormDebug.yaw();
        if (debugYaw != 0) pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(debugYaw));
        sprinter.render(player, yaw, partial, pose, event.getMultiBufferSource(), event.getPackedLight());
        pose.popPose();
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
        arm.render(event.getPoseStack(), event.getMultiBufferSource().getBuffer(RenderType.entityTranslucent(SPRINTER_ARMS)),
                event.getPackedLight(), OverlayTexture.NO_OVERLAY);
        arm.render(event.getPoseStack(), event.getMultiBufferSource().getBuffer(RenderType.eyes(SPRINTER_ARMS_GLOW)),
                event.getPackedLight(), OverlayTexture.NO_OVERLAY);
    }

    private FormRenderers() {}
}
