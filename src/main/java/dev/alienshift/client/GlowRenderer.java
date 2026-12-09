package dev.alienshift.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.alienshift.shift.BurstProfile;
import dev.alienshift.shift.ShiftColors;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Draws the energy burst as flat glowing shapes on a plane spanned by {@code right} and {@code up}:
 * a soft halo, a white-hot core, rotating light rays and a shockwave ring. The same code draws it in
 * the world (camera-facing billboard, sizes in blocks) and on the HUD (screen plane, sizes in pixels).
 */
public final class GlowRenderer {
    private static final int SEGMENTS = 48;
    private static final int RAYS = 12;
    private static final float[] RAY_LENGTH = {1f, 0.62f, 0.85f, 0.7f, 0.95f, 0.58f, 0.9f, 0.66f, 1f, 0.6f, 0.8f, 0.72f};

    /** Draws a whole burst frame. {@code scale} converts blocks to plane units. */
    public static void drawBurst(Matrix4f m, Vector3f c, Vector3f right, Vector3f up, float scale,
                                 BurstProfile.Frame f, int color, int core) {
        if (f.intensity() <= 0.001f && f.ringAlpha() <= 0.001f && f.device() <= 0.001f) return;
        float i = f.intensity();

        // Halo: normal blending so the colour reads strongly even against a bright sky.
        begin(false);
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        disc(bb, m, c, right, up, f.halo() * scale, lighten(color, 0.35f), 0.95f * i, color, 1.3f);
        if (f.ring() > 0 && f.ringAlpha() > 0) {
            float r = f.ring() * scale;
            ring(bb, m, c, right, up, r, Math.max(0.6f * scale, r * 0.07f), color, 0.7f * f.ringAlpha());
        }
        end(bb);

        // Core and rays: additive, so they burn white-hot.
        begin(true);
        bb = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        disc(bb, m, c, right, up, f.halo() * scale * 0.7f, color, 0.6f * i, color, 1.5f);
        if (f.rays() > 0) rays(bb, m, c, right, up, f.rays() * scale, f.core() * scale, f.rotation(), core, 0.75f * i);
        disc(bb, m, c, right, up, f.core() * scale * 2.2f, core, i, color, 1.6f);
        disc(bb, m, c, right, up, f.core() * scale, ShiftColors.WHITE, i, core, 1.2f);
        end(bb);
    }

    /** A small glow, e.g. the device on the wrist. */
    public static void drawSpot(Matrix4f m, Vector3f c, Vector3f right, Vector3f up, float radius, int color, float alpha) {
        if (alpha <= 0.001f) return;
        begin(true);
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        disc(bb, m, c, right, up, radius, color, alpha, color, 2f);
        disc(bb, m, c, right, up, radius * 0.35f, ShiftColors.WHITE, alpha, color, 1.5f);
        end(bb);
    }

    // ---- shapes ----

    /** Disc fading from {@code inner} at the centre to transparent {@code outer} at the rim: alpha * (1-r)^power. */
    private static void disc(BufferBuilder bb, Matrix4f m, Vector3f c, Vector3f right, Vector3f up, float radius,
                             int inner, float alpha, int outer, float power) {
        if (radius <= 0) return;
        final int bands = 6;
        for (int k = 0; k < bands; k++) {
            float t0 = k / (float) bands, t1 = (k + 1) / (float) bands;
            float a0 = alpha * (float) Math.pow(1 - t0, power), a1 = alpha * (float) Math.pow(1 - t1, power);
            int c0 = lerp(inner, outer, (float) Math.sqrt(t0)), c1 = lerp(inner, outer, (float) Math.sqrt(t1));
            band(bb, m, c, right, up, radius * t0, radius * t1, c0, a0, c1, a1);
        }
    }

    /** Thin shockwave ring: transparent, bright at {@code radius}, transparent again. */
    private static void ring(BufferBuilder bb, Matrix4f m, Vector3f c, Vector3f right, Vector3f up, float radius,
                             float width, int color, float alpha) {
        band(bb, m, c, right, up, Math.max(0, radius - width), radius, color, 0f, color, alpha);
        band(bb, m, c, right, up, radius, radius + width * 0.5f, color, alpha, color, 0f);
    }

    private static void band(BufferBuilder bb, Matrix4f m, Vector3f c, Vector3f right, Vector3f up,
                             float r0, float r1, int c0, float a0, int c1, float a1) {
        for (int s = 0; s < SEGMENTS; s++) {
            double t0 = s * Math.PI * 2 / SEGMENTS, t1 = (s + 1) * Math.PI * 2 / SEGMENTS;
            float x0 = (float) Math.cos(t0), y0 = (float) Math.sin(t0), x1 = (float) Math.cos(t1), y1 = (float) Math.sin(t1);
            vertex(bb, m, c, right, up, x0 * r0, y0 * r0, c0, a0);
            vertex(bb, m, c, right, up, x0 * r1, y0 * r1, c1, a1);
            vertex(bb, m, c, right, up, x1 * r1, y1 * r1, c1, a1);
            vertex(bb, m, c, right, up, x0 * r0, y0 * r0, c0, a0);
            vertex(bb, m, c, right, up, x1 * r1, y1 * r1, c1, a1);
            vertex(bb, m, c, right, up, x1 * r0, y1 * r0, c0, a0);
        }
    }

    private static void rays(BufferBuilder bb, Matrix4f m, Vector3f c, Vector3f right, Vector3f up, float length,
                             float base, float rotation, int color, float alpha) {
        for (int i = 0; i < RAYS; i++) {
            double a = rotation + i * Math.PI * 2 / RAYS;
            double half = 0.09;
            float len = length * RAY_LENGTH[i];
            float bx0 = (float) Math.cos(a - half) * base, by0 = (float) Math.sin(a - half) * base;
            float bx1 = (float) Math.cos(a + half) * base, by1 = (float) Math.sin(a + half) * base;
            float tx = (float) Math.cos(a) * len, ty = (float) Math.sin(a) * len;
            vertex(bb, m, c, right, up, bx0, by0, color, alpha);
            vertex(bb, m, c, right, up, tx, ty, color, 0f);
            vertex(bb, m, c, right, up, bx1, by1, color, alpha);
        }
    }

    private static void vertex(BufferBuilder bb, Matrix4f m, Vector3f c, Vector3f right, Vector3f up,
                               float x, float y, int rgb, float a) {
        bb.addVertex(m, c.x + right.x * x + up.x * y, c.y + right.y * x + up.y * y, c.z + right.z * x + up.z * y)
                .setColor(ShiftColors.r(rgb), ShiftColors.g(rgb), ShiftColors.b(rgb), Math.max(0f, Math.min(1f, a)));
    }

    // ---- render state ----

    private static void begin(boolean additive) {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.enableBlend();
        if (additive) {
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        } else {
            RenderSystem.defaultBlendFunc();
        }
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
    }

    private static void end(BufferBuilder bb) {
        MeshData mesh = bb.build();
        if (mesh != null) BufferUploader.drawWithShader(mesh);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
    }

    private static int lighten(int rgb, float t) {
        return lerp(rgb, ShiftColors.WHITE, t);
    }

    private static int lerp(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
        int g = Math.round(((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
        int bl = Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return (r << 16) | (g << 8) | bl;
    }

    private GlowRenderer() {}
}
