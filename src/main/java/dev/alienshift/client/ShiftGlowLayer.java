package dev.alienshift.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.alienshift.AlienShift;
import dev.alienshift.Config;
import dev.alienshift.server.ShiftServer;
import dev.alienshift.shift.BurstProfile;
import dev.alienshift.shift.ShiftColors;
import dev.alienshift.shift.ShiftState;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;

/**
 * Turns the character white, then draws swollen, wobbling glowing copies of its silhouette, so the body
 * looks like it warps and grows outward from its own edges.
 */
public class ShiftGlowLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation WHITE = AlienShift.id("textures/misc/white.png");
    private static final int SHELLS = 2;
    /** Model-space centre of the body (model units are blocks, y grows downward from the neck). */
    private static final float CENTRE_Y = 0.5f;

    public ShiftGlowLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        ShiftState s = ShiftServer.state(player);
        BurstProfile.Frame f = ShiftFx.frame(s, Config.timings(), partialTick);
        if (f.whiteness() <= 0.001f) return;

        var model = getParentModel();
        var consumer = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
        int color = ShiftColors.burst(s);
        float hide = 1f - f.fill();

        // the body itself turns white
        model.renderToBuffer(pose, consumer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                argb(f.whiteness(), ShiftColors.WHITE));

        // swollen, warped copies of the silhouette
        if (f.swell() <= 0.001f) return;
        for (int k = 1; k <= SHELLS; k++) {
            float grow = 1f + 0.35f * f.swell() * k / SHELLS;
            float wobble = 0.14f * f.warp();
            float t = ageInTicks * 0.55f + k * 1.9f;
            float sx = grow * (1f + wobble * (float) Math.sin(t));
            float sy = grow * (1f + wobble * (float) Math.sin(t * 1.3f + 2.1f));
            float sz = grow * (1f + wobble * (float) Math.sin(t * 0.8f + 4.2f));
            pose.pushPose();
            pose.translate(0, CENTRE_Y, 0);
            pose.scale(sx, sy, sz);
            pose.translate(0, -CENTRE_Y, 0);
            float alpha = f.whiteness() * hide * (0.6f - 0.2f * k);
            model.renderToBuffer(pose, consumer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    argb(alpha, GlowRenderer.lerp(ShiftColors.WHITE, color, 0.2f * k)));
            pose.popPose();
        }
    }

    private static int argb(float alpha, int rgb) {
        int a = Math.round(Math.max(0f, Math.min(1f, alpha)) * 255);
        return FastColor.ARGB32.color(a, (rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF);
    }
}
