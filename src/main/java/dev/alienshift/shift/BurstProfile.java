package dev.alienshift.shift;

/**
 * Shape of a transformation or revert over time, as sketched:
 * <ol>
 *   <li>the device lights up (or blinks, before a revert);</li>
 *   <li>the character turns white;</li>
 *   <li>its silhouette swells and warps outward from its edges;</li>
 *   <li>sharp spikes of random size grow around it, tips pointing at the character, bases away from it;</li>
 *   <li>everything bursts outward with a shockwave, and only then the screen floods with colour;</li>
 *   <li>the swap happens under the flood, then the flood and the whiteness fade.</li>
 * </ol>
 * Pure maths so the renderers and the tests share it.
 */
public final class BurstProfile {
    /**
     * One sampled moment. Sizes are in blocks.
     *
     * @param device     glow of the wrist device, 0..1
     * @param whiteness  how white the character is, 0..1
     * @param swell      extra size of the glowing silhouette (0 = body size, 0.7 = 1.7x)
     * @param warp       how much the swollen silhouette wobbles out of shape, 0..1
     * @param spikes     spike growth: 0 none, 1 full size before the burst, above 1 during the burst
     * @param spikeOut   how far the spikes have been thrown outward by the burst
     * @param spikeAlpha spike opacity
     * @param glow       soft light around the character, 0..1
     * @param ring       shockwave radius (0 = none)
     * @param ringAlpha  shockwave opacity
     * @param fill       full-screen flood opacity, 0..1
     * @param charge     how far the build-up has got, 0..1 (camera shake)
     */
    public record Frame(float device, float whiteness, float swell, float warp, float spikes, float spikeOut,
                        float spikeAlpha, float glow, float ring, float ringAlpha, float fill, float charge) {
        public static final Frame NONE = new Frame(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    public static final float MAX_SWELL = 0.75f;
    private static final float RING_MAX = 28f;

    /**
     * @param b         timeline of the sequence
     * @param tick      ticks since the sequence started, with partial tick
     * @param blinkLead true for the revert: the device blinks instead of glowing steadily
     */
    public static Frame sample(ShiftTimings.Burst b, float tick, boolean blinkLead) {
        if (tick < 0 || tick > b.length()) return Frame.NONE;
        float span = b.burst() - b.chargeStart();
        float whitenEnd = b.chargeStart() + 0.3f * span;
        float spikesStart = b.chargeStart() + 0.25f * span;

        // 1. Device.
        if (tick < b.chargeStart()) {
            float lead = tick / b.chargeStart();
            float device = blinkLead ? (((int) (tick / 2f)) % 2 == 0 ? 1f : 0.15f) : lead;
            return new Frame(device, 0, 0, 0, 0, 0, 0, 0.2f * lead, 0, 0, 0, 0);
        }

        // 2-4. Whiten, swell and warp, grow spikes.
        if (tick < b.burst()) {
            float c = (tick - b.chargeStart()) / span;
            float white = smoothstep(b.chargeStart(), whitenEnd, tick);
            float g = clamp01((tick - whitenEnd) / (b.burst() - whitenEnd));
            float swell = MAX_SWELL * (float) Math.pow(g, 1.3);
            float s = clamp01((tick - spikesStart) / (b.burst() - spikesStart));
            float spikes = (float) Math.pow(s, 1.4);
            float device = blinkLead ? 1f : 1f - 0.6f * c;
            return new Frame(device, white, swell, 0.35f + 0.65f * g, spikes, 0, white,
                    0.3f + 0.5f * c, 0, 0, 0.1f * c * c, c);
        }

        // 5. Burst: spikes and silhouette thrown outward, shockwave, then the flood.
        if (tick < b.fadeStart()) {
            float p = clamp01((tick - b.burst()) / Math.max(1f, b.fillPeak() - b.burst()));
            float out = 1f - (1f - p) * (1f - p) * (1f - p);
            float r = clamp01((tick - b.burst()) / Math.max(1f, b.fadeStart() - b.burst()));
            float ringOut = 1f - (1f - r) * (1f - r);
            // the burst is seen tearing outward first; the flood only catches up in the second half
            float fill = Math.max(0.1f, smoothstep(0.45f, 1f, p));
            return new Frame(0, 1f, MAX_SWELL + 2.5f * out, 1f, 1f + 2.5f * out, 6f * out, 1f - fill,
                    1f, RING_MAX * ringOut, 1f - r, fill, 1f);
        }

        // 6. The flood and the whiteness fade off the new body.
        float f = clamp01((tick - b.fadeStart()) / Math.max(1f, b.length() - b.fadeStart()));
        float fade = 1f - smoothstep(0f, 1f, f);
        return new Frame(0, fade, 0.25f * fade, 0.3f * fade, 0, 0, 0, 0.5f * fade, 0, 0, fade, 0);
    }

    static float smoothstep(float edge0, float edge1, float x) {
        float t = clamp01((x - edge0) / (edge1 - edge0));
        return t * t * (3f - 2f * t);
    }

    static float clamp01(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }

    private BurstProfile() {}
}
