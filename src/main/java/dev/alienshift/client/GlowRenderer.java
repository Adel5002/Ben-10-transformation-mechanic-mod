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
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Immediate-mode drawing of the burst: soft glows and the shockwave as flat discs on a plane spanned by
 * {@code right} and {@code up} (camera-facing in the world, the screen on the HUD), and the spikes as
 * real 3D pyramids in the world.
 */
public final class GlowRenderer {
    private static final int SEGMENTS = 40;
    /** Face brightness of the four spike sides, for a faceted, crystal look. */
    private static final float[] FACE_SHADE = {1f, 0.8f, 0.66f, 0.88f};

    /** Soft light around the character and the shockwave ring. */
    public static void drawGlowAndRing(Matrix4f m, Vector3f c, Vector3f right, Vector3f up, float bodyRadius,
                                       BurstProfile.Frame f, int color) {
        begin(true, false);
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        if (f.glow() > 0) {
            disc(bb, m, c, right, up, bodyRadius * (1.6f + f.swell() * 1.5f), ShiftColors.WHITE, 0.55f * f.glow(), color, 1.6f);
        }
        if (f.ring() > 0 && f.ringAlpha() > 0) {
            float r = f.ring();
            ring(bb, m, c, right, up, r, Math.max(0.5f, r * 0.08f), color, 0.8f * f.ringAlpha());
        }
        end(bb);
    }

    /** A small glow, e.g. the device on the wrist. */
    public static void drawSpot(Matrix4f m, Vector3f c, Vector3f right, Vector3f up, float radius, int color, float alpha) {
        if (alpha <= 0.001f) return;
        begin(true, false);
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        disc(bb, m, c, right, up, radius, color, alpha, color, 2f);
        disc(bb, m, c, right, up, radius * 0.35f, ShiftColors.WHITE, alpha, color, 1.5f);
        end(bb);
    }

    /**
     * A luminous streak along {@code pts} (camera-relative, newest first): a camera-facing ribbon that thins
     * and fades toward its tail, a coloured halo around a pale core. Additive; hidden behind blocks.
     */
    public static void drawRibbon(Matrix4f m, java.util.List<Vec3> pts, float width, int color, float alpha) {
        int n = pts.size();
        if (n < 2 || alpha <= 0.001f) return;
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        ribbonPass(bb, m, pts, width, color, alpha * 0.55f);
        ribbonPass(bb, m, pts, width * 0.32f, lerp(color, ShiftColors.WHITE, 0.7f), alpha);
        end(bb);
    }

    private static void ribbonPass(BufferBuilder bb, Matrix4f m, java.util.List<Vec3> pts, float width, int rgb, float alpha) {
        int n = pts.size();
        Vec3[] left = new Vec3[n], right = new Vec3[n];
        float[] a = new float[n];
        for (int i = 0; i < n; i++) {
            Vec3 p = pts.get(i);
            Vec3 tangent = pts.get(Math.min(n - 1, i + 1)).subtract(pts.get(Math.max(0, i - 1)));
            Vec3 side = tangent.cross(p);
            double len = side.length();
            side = len < 1e-6 ? new Vec3(0, 1, 0) : side.scale(1 / len);
            float k = i / (float) (n - 1);
            double w = width * Math.pow(1 - k, 0.6) + 0.004;
            left[i] = p.add(side.scale(w));
            right[i] = p.subtract(side.scale(w));
            // near the camera a streak would fill the screen: fade it out there
            float near = (float) Math.min(1, Math.max(0, (p.length() - 1.5) / 2.5));
            a[i] = alpha * (float) Math.pow(1 - k, 1.4) * near;
        }
        for (int i = 0; i < n - 1; i++) {
            if (pts.get(i).distanceToSqr(pts.get(i + 1)) < 1e-6) continue;
            vertex(bb, m, left[i], rgb, 1f, a[i]);
            vertex(bb, m, right[i], rgb, 1f, a[i]);
            vertex(bb, m, right[i + 1], rgb, 1f, a[i + 1]);
            vertex(bb, m, left[i], rgb, 1f, a[i]);
            vertex(bb, m, right[i + 1], rgb, 1f, a[i + 1]);
            vertex(bb, m, left[i + 1], rgb, 1f, a[i + 1]);
        }
    }

    /**
     * Spikes around a character: the sharp tip sits on the (swollen) silhouette and points at the
     * character, the wide base points away. {@code c} is the body centre relative to the camera.
     *
     * @param halfWidth  half the body width, in blocks
     * @param halfHeight half the body height, in blocks
     * @param minTip     spikes never start closer than this to the centre (first person)
     */
    public static void drawSpikes(Matrix4f m, Vec3 c, SpikeField field, BurstProfile.Frame f, float scale,
                                  float halfWidth, float halfHeight, float minTip, int color) {
        if (f.spikes() <= 0 || f.spikeAlpha() <= 0.001f) return;
        begin(false, true);
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        double rx = blobRadiusX(halfWidth, f.swell()), ry = blobRadiusY(halfHeight, f.swell());
        float a = Math.min(1f, f.spikeAlpha());
        int edge = lerp(ShiftColors.WHITE, color, 0.85f);
        for (int i = 0; i < SpikeField.COUNT; i++) {
            float g = f.spikes() <= 1f ? clamp01((f.spikes() - field.delay[i]) / (1f - field.delay[i])) : f.spikes();
            if (g <= 0) continue;
            Vec3 d = field.dir[i];
            // where this direction leaves an ellipsoid hugging the silhouette
            double surface = 1.0 / Math.sqrt((d.x * d.x + d.z * d.z) / (rx * rx) + (d.y * d.y) / (ry * ry));
            double tipR = Math.max(minTip, surface * 1.02) + f.spikeOut() * field.length[i];
            double lenG = g <= 1f ? g : 1f + (g - 1f) * 0.45f;
            double len = (0.15 + 1.9 * lenG) * field.length[i] * scale;
            double w = (0.05 + 0.3 * Math.min(g, 1.15f)) * field.width[i] * scale;
            Vec3 tip = c.add(d.scale(tipR));
            Vec3 base = tip.add(d.scale(len));
            // seen from outside, a spike flying at the camera fades instead of covering the screen
            float sa = a;
            if (minTip <= 0) {
                double along = Math.max(0, Math.min(len, -tip.dot(d)));
                double near = tip.add(d.scale(along)).length() - w;
                sa *= clamp01((float) (near - 0.6) / 2.4f);
                if (sa <= 0.001f) continue;
            }
            Vec3 du = field.u[i].scale(w), dv = field.v[i].scale(w);
            Vec3[] corners = {base.add(du).add(dv), base.subtract(du).add(dv), base.subtract(du).subtract(dv), base.add(du).subtract(dv)};
            for (int k = 0; k < 4; k++) {
                float shade = FACE_SHADE[k];
                vertex(bb, m, tip, ShiftColors.WHITE, shade, sa);
                vertex(bb, m, corners[k], edge, shade, sa);
                vertex(bb, m, corners[(k + 1) % 4], edge, shade, sa);
            }
            float capA = sa * 0.7f;
            vertex(bb, m, corners[0], edge, 0.8f, capA);
            vertex(bb, m, corners[1], edge, 0.8f, capA);
            vertex(bb, m, corners[2], edge, 0.8f, capA);
            vertex(bb, m, corners[0], edge, 0.8f, capA);
            vertex(bb, m, corners[2], edge, 0.8f, capA);
            vertex(bb, m, corners[3], edge, 0.8f, capA);
        }
        end(bb);
    }

    /** Horizontal radius of the swollen shape: it widens faster than it grows tall, so it rounds off. */
    public static double blobRadiusX(float halfWidth, float swell) {
        return halfWidth * (1.05 + swell * 1.8);
    }

    public static double blobRadiusY(float halfHeight, float swell) {
        return halfHeight * (1.02 + swell * 0.75);
    }

    /**
     * The character's swollen, wobbling shape: a rounded shell grown out of the silhouette. White and
     * see-through where it faces the camera, tinted at its rim, so it reads as a glowing volume.
     */
    public static void drawBlob(Matrix4f m, Vec3 c, BurstProfile.Frame f, float halfWidth, float halfHeight,
                                float time, int color) {
        float grow = Math.min(1f, f.swell() / 0.2f);
        float burstFade = clamp01(1f - (f.swell() - BurstProfile.MAX_SWELL) / 1.2f);
        float alpha = f.whiteness() * grow * burstFade * (1f - f.fill());
        if (alpha <= 0.002f) return;
        double rx = blobRadiusX(halfWidth, f.swell()), ry = blobRadiusY(halfHeight, f.swell());
        float warp = f.warp();
        final int rings = 14, slices = 24;
        Vec3[][] pos = new Vec3[rings + 1][slices + 1];
        float[][] rim = new float[rings + 1][slices + 1];
        for (int i = 0; i <= rings; i++) {
            double phi = Math.PI * i / rings;
            for (int j = 0; j <= slices; j++) {
                double theta = Math.PI * 2 * j / slices;
                Vec3 d = new Vec3(Math.sin(phi) * Math.cos(theta), Math.cos(phi), Math.sin(phi) * Math.sin(theta));
                double bump = 1 + warp * 0.13 * (Math.sin(3 * theta + time * 0.7) * Math.sin(2 * phi + time * 0.45)
                        + 0.6 * Math.sin(5 * theta - time * 1.1 + 3 * phi));
                Vec3 p = c.add(d.x * rx * bump, d.y * ry * bump, d.z * rx * bump);
                pos[i][j] = p;
                Vec3 n = new Vec3(d.x / rx, d.y / ry, d.z / rx).normalize();
                double facing = Math.abs(n.dot(p.normalize()));
                rim[i][j] = (float) (1 - facing);
            }
        }
        begin(false, true);
        RenderSystem.depthMask(false);
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < rings; i++) {
            for (int j = 0; j < slices; j++) {
                blobVertex(bb, m, pos[i][j], rim[i][j], color, alpha);
                blobVertex(bb, m, pos[i + 1][j], rim[i + 1][j], color, alpha);
                blobVertex(bb, m, pos[i + 1][j + 1], rim[i + 1][j + 1], color, alpha);
                blobVertex(bb, m, pos[i][j], rim[i][j], color, alpha);
                blobVertex(bb, m, pos[i + 1][j + 1], rim[i + 1][j + 1], color, alpha);
                blobVertex(bb, m, pos[i][j + 1], rim[i][j + 1], color, alpha);
            }
        }
        end(bb);
    }

    private static void blobVertex(BufferBuilder bb, Matrix4f m, Vec3 p, float rim, int color, float alpha) {
        int rgb = lerp(ShiftColors.WHITE, color, Math.min(1f, rim * 1.3f));
        float a = alpha * (0.18f + 0.6f * rim * rim);
        bb.addVertex(m, (float) p.x, (float) p.y, (float) p.z)
                .setColor(ShiftColors.r(rgb), ShiftColors.g(rgb), ShiftColors.b(rgb), clamp01(a));
    }

    /** Screen-space glow from the body for first person, rising from the bottom of the screen. */
    public static void drawFirstPersonBody(Matrix4f m, float w, float h, BurstProfile.Frame f, int color) {
        if (f.whiteness() <= 0.001f) return;
        begin(false, false);
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        Vector3f c = new Vector3f(w * 0.5f, h * 1.05f, 0);
        disc(bb, m, c, new Vector3f(1, 0, 0), new Vector3f(0, -1, 0), h * (0.7f + 0.6f * f.swell()),
                ShiftColors.WHITE, 0.95f * f.whiteness(), lerp(ShiftColors.WHITE, color, 0.4f), 1.1f);
        end(bb);
    }

    // ---- shapes ----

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
            flat(bb, m, c, right, up, x0 * r0, y0 * r0, c0, a0);
            flat(bb, m, c, right, up, x0 * r1, y0 * r1, c1, a1);
            flat(bb, m, c, right, up, x1 * r1, y1 * r1, c1, a1);
            flat(bb, m, c, right, up, x0 * r0, y0 * r0, c0, a0);
            flat(bb, m, c, right, up, x1 * r1, y1 * r1, c1, a1);
            flat(bb, m, c, right, up, x1 * r0, y1 * r0, c0, a0);
        }
    }

    private static void flat(BufferBuilder bb, Matrix4f m, Vector3f c, Vector3f right, Vector3f up,
                             float x, float y, int rgb, float a) {
        bb.addVertex(m, c.x + right.x * x + up.x * y, c.y + right.y * x + up.y * y, c.z + right.z * x + up.z * y)
                .setColor(ShiftColors.r(rgb), ShiftColors.g(rgb), ShiftColors.b(rgb), clamp01(a));
    }

    private static void vertex(BufferBuilder bb, Matrix4f m, Vec3 p, int rgb, float shade, float a) {
        bb.addVertex(m, (float) p.x, (float) p.y, (float) p.z)
                .setColor(ShiftColors.r(rgb) * shade, ShiftColors.g(rgb) * shade, ShiftColors.b(rgb) * shade, clamp01(a));
    }

    // ---- render state ----

    private static void begin(boolean additive, boolean depth) {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.enableBlend();
        if (additive) {
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        } else {
            RenderSystem.defaultBlendFunc();
        }
        if (depth) {
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(true);
        } else {
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
        }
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

    static int lerp(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
        int g = Math.round(((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
        int bl = Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return (r << 16) | (g << 8) | bl;
    }

    private static float clamp01(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }

    private GlowRenderer() {}
}
