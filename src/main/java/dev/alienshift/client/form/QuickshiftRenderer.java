package dev.alienshift.client.form;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.alienshift.AlienShift;
import dev.alienshift.Config;
import dev.alienshift.client.ShiftFx;
import dev.alienshift.server.ShiftServer;
import dev.alienshift.shift.BurstProfile;
import dev.alienshift.shift.ShiftColors;
import dev.alienshift.shift.ShiftState;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoReplacedEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import software.bernie.geckolib.util.Color;

/** Draws a player in the Quickshift form instead of the human model. */
public class QuickshiftRenderer extends GeoReplacedEntityRenderer<AbstractClientPlayer, QuickshiftAnimatable> {
    /** Above 0 while drawing a see-through mercury copy: the phasing body or an afterimage. */
    static float tintAlpha;

    public QuickshiftRenderer(EntityRendererProvider.Context context) {
        super(context, new DefaultedEntityGeoModel<>(AlienShift.id("quickshift"), true), QuickshiftAnimatable.INSTANCE);
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
        addRenderLayer(new WhiteLayer(this));
        this.shadowRadius = 0.45f;
    }

    @Override
    public RenderType getRenderType(QuickshiftAnimatable animatable, ResourceLocation texture, MultiBufferSource buffers,
                                    float partialTick) {
        return tintAlpha > 0 ? RenderType.entityTranslucent(texture) : super.getRenderType(animatable, texture, buffers, partialTick);
    }

    @Override
    public Color getRenderColor(QuickshiftAnimatable animatable, float partialTick, int packedLight) {
        return tintAlpha > 0 ? Color.ofARGB(tintAlpha, 0.62f, 0.95f, 1f) : super.getRenderColor(animatable, partialTick, packedLight);
    }

    /** The white glow of the burst sequence on the form: right after it appears, and before it leaves. */
    static final class WhiteLayer extends GeoRenderLayer<QuickshiftAnimatable> {
        private static final ResourceLocation WHITE = AlienShift.id("textures/misc/white.png");

        WhiteLayer(QuickshiftRenderer renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack pose, QuickshiftAnimatable animatable, BakedGeoModel model, RenderType renderType,
                           MultiBufferSource buffers, VertexConsumer buffer, float partialTick, int light, int overlay) {
            AbstractClientPlayer player = ((QuickshiftRenderer) getRenderer()).getCurrentEntity();
            if (player == null) return;
            ShiftState s = ShiftServer.state(player);
            BurstProfile.Frame f = ShiftFx.frame(s, Config.timings(), partialTick);
            if (f.whiteness() <= 0.001f) return;
            RenderType white = RenderType.entityTranslucentEmissive(WHITE);
            int a = Math.round(Math.min(1f, f.whiteness()) * 255);
            getRenderer().reRender(model, pose, buffers, animatable, white, buffers.getBuffer(white), partialTick,
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color(a, 255, 255, 255));
            if (f.swell() <= 0.001f) return;
            float grow = 1f + 0.25f * f.swell();
            float centre = player.getBbHeight() * 0.5f / player.getScale();
            pose.pushPose();
            pose.translate(0, centre, 0);
            pose.scale(grow, grow, grow);
            pose.translate(0, -centre, 0);
            int rgb = ShiftColors.burst(s);
            int shellA = Math.round(Math.min(1f, f.whiteness()) * (1f - f.fill()) * 0.4f * 255);
            getRenderer().reRender(model, pose, buffers, animatable, white, buffers.getBuffer(white), partialTick,
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    FastColor.ARGB32.color(shellA, (rgb >> 16) & 0xFF | 0x80, (rgb >> 8) & 0xFF | 0x80, rgb & 0xFF | 0x80));
            pose.popPose();
        }
    }
}
