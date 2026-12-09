package dev.alienshift.shift;

/**
 * Shape of the burst over time: the glowing core, its halo, the rays, the shockwave ring and the
 * full-screen flood. Pure maths so the client renderer and the tests share it.
 */
public final class BurstProfile {
    /**
     * One sampled moment. Sizes are in blocks.
     *
     * @param device     glow on the wrist device, 0..1 (blinks before a revert)
     * @param core       radius of the white-hot core
     * @param halo       radius of the coloured halo
     * @param intensity  overall brightness of core, halo and rays, 0..1
     * @param rays       length of the light rays
     * @param rotation   ray rotation, radians
     * @param ring       radius of the shockwave ring (0 = none)
     * @param ringAlpha  shockwave opacity
     * @param fill       full-screen flood opacity, 0..1
     * @param charge     how far the charge-up has got, 0..1 (drives camera shake)
     */
    public record Frame(float device, float core, float halo, float intensity, float rays, float rotation,
                        float ring, float ringAlpha, float fill, float charge) {
        public static final Frame NONE = new Frame(0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    private static final float HALO_AT_BURST = 2.8f;
    private static final float HALO_BURST_GROWTH = 24f;
    private static final float RING_MAX = 32f;

    /**
     * @param b         burst timeline
     * @param tick      ticks since the sequence started, with partial tick
     * @param blinkLead true for the revert: the device blinks before the charge instead of glowing steadily
     */
    public static Frame sample(ShiftTimings.Burst b, float tick, boolean blinkLead) {
        if (tick < 0 || tick > b.length()) return Frame.NONE;

        // 1. Device lights up (or blinks) before anything gathers.
        if (tick < b.chargeStart()) {
            float lead = tick / b.chargeStart();
            float device = blinkLead ? (((int) (tick / 2f)) % 2 == 0 ? 1f : 0.15f) : lead;
            return new Frame(device, 0.08f * lead, 0, lead * 0.5f, 0, 0, 0, 0, 0, 0);
        }

        // 2. Energy gathers at the centre, accelerating; the last 15% implodes before the burst.
        if (tick < b.burst()) {
            float c = (tick - b.chargeStart()) / (float) (b.burst() - b.chargeStart());
            float e = (float) Math.pow(c, 1.6);
            float core = 0.18f + 0.42f * e;
            float halo = 0.6f + (HALO_AT_BURST - 0.6f) * e;
            float intensity = 0.4f + 0.6f * e;
            if (c > 0.85f) {
                float k = (c - 0.85f) / 0.15f;
                halo *= 1f - 0.45f * k;
                core *= 1f + 0.5f * k;
                intensity = 1f;
            }
            float flicker = 1f + 0.12f * (float) Math.sin(tick * 3.1f) * e;
            float device = blinkLead ? 1f : 1f - 0.5f * c;
            return new Frame(device, core * flicker, halo * flicker, intensity, 3.5f * (float) Math.pow(e, 1.5),
                    rotation(tick, b), 0, 0, 0.12f * e, c);
        }

        // 3. Burst: the halo and a shockwave tear outward, and the screen floods.
        if (tick < b.fadeStart()) {
            float burstSpan = Math.max(1f, b.fillPeak() - b.burst());
            float p = clamp01((tick - b.burst()) / burstSpan);
            float out = 1f - (1f - p) * (1f - p) * (1f - p);
            float r = clamp01((tick - b.burst()) / Math.max(1f, b.fadeStart() - b.burst()));
            float ringOut = 1f - (1f - r) * (1f - r);
            // the burst is seen tearing outward first; the flood only catches up in the second half
            float fill = smoothstep(0.45f, 1f, p);
            return new Frame(0, 0.6f + 2.4f * out, HALO_AT_BURST * 0.55f + HALO_BURST_GROWTH * out, 1f,
                    3.5f + 10f * out, rotation(tick, b), RING_MAX * ringOut, 1f - r, Math.max(0.12f, fill), 1f);
        }

        // 4. The flood fades, leaving an afterglow.
        float f = clamp01((tick - b.fadeStart()) / Math.max(1f, b.length() - b.fadeStart()));
        float fade = 1f - smoothstep(0f, 1f, f);
        return new Frame(0, 0.4f * fade, 3f * fade, fade * 0.6f, 0, rotation(tick, b), 0, 0, fade, 0);
    }

    private static float rotation(float tick, ShiftTimings.Burst b) {
        float c = clamp01((tick - b.chargeStart()) / Math.max(1f, b.burst() - b.chargeStart()));
        return tick * (0.03f + 0.1f * c);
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
