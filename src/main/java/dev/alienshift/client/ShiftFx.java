package dev.alienshift.client;

import dev.alienshift.shift.ShiftColors;
import dev.alienshift.shift.ShiftPhase;
import dev.alienshift.shift.ShiftState;
import dev.alienshift.shift.ShiftTimings;

/**
 * Screen-effect curves for the local player, computed from the state machine and the partial tick.
 * Shapes follow docs/reference-analysis.md: activation flash, morph, white emblem flash, then the
 * revert flash that hides the swap back to human.
 */
public final class ShiftFx {
    /** A full-screen tint: colour and alpha 0..1. */
    public record Flash(int rgb, float alpha) {
        static final Flash NONE = new Flash(0, 0f);
    }

    public static Flash flash(ShiftState s, ShiftTimings t, float partial) {
        float tick = s.phaseTick() + partial;
        return switch (s.phase()) {
            case TRANSFORMING -> {
                Flash activation = new Flash(ShiftColors.ENERGY, pulse(tick, t.activationFlashTick(), 1.5f, 6f, 0.85f));
                Flash emblem = new Flash(ShiftColors.WHITE, pulse(tick, t.emblemFlashTick(), 1.5f, 7f, 0.9f));
                Flash morph = new Flash(ShiftColors.ENERGY, tick > t.morphStartTick() && tick < t.emblemFlashTick() ? 0.12f : 0f);
                yield strongest(activation, emblem, morph);
            }
            case TRANSFORMED -> new Flash(ShiftColors.ENERGY, tick < 5 ? 0.35f * (1f - tick / 5f) : 0f);
            case REVERTING -> {
                int rgb = s.timedOut() ? ShiftColors.ALARM : ShiftColors.ENERGY;
                float swap = t.revertSwapTick();
                float a = tick <= swap ? tick / swap : 1f - (tick - swap) / (t.revertTicks() - swap);
                yield new Flash(rgb, 0.9f * clamp01(a));
            }
            case IDLE -> Flash.NONE;
        };
    }

    /** Whether the warning light is lit right now (blinks faster near the end). */
    public static boolean warningLit(ShiftState s, ShiftTimings t) {
        if (!s.isWarning(t)) return false;
        int interval = Math.max(1, t.beepInterval(s.formTicksLeft()));
        return (s.formTicksLeft() % interval) >= interval * 0.4f;
    }

    /** FOV multiplier: punch on the flashes, slight push-in during the morph. */
    public static float fov(ShiftState s, ShiftTimings t, float partial) {
        if (s.phase() != ShiftPhase.TRANSFORMING) return 1f;
        float tick = s.phaseTick() + partial;
        float punch = pulse(tick, t.activationFlashTick(), 2f, 8f, 0.12f) + pulse(tick, t.emblemFlashTick(), 2f, 8f, 0.1f);
        float pushIn = tick > t.morphStartTick() && tick < t.emblemFlashTick() ? -0.06f : 0f;
        return 1f + punch + pushIn;
    }

    /** Camera roll shake in degrees, strongest mid-morph. */
    public static float roll(ShiftState s, ShiftTimings t, float partial) {
        if (s.phase() != ShiftPhase.TRANSFORMING) return 0f;
        float p = s.morphProgress(t);
        if (p <= 0f || p >= 1f) return 0f;
        float envelope = 1f - Math.abs(2f * p - 1f);
        float tick = s.phaseTick() + partial;
        return (float) Math.sin(tick * 2.3f) * 1.8f * envelope;
    }

    /** Rises over {@code rise} ticks to {@code peak} at {@code at}, then decays to 0 over {@code fall} ticks. */
    static float pulse(float tick, float at, float rise, float fall, float peak) {
        if (tick < at - rise || tick > at + fall) return 0f;
        if (tick <= at) return peak * (1f - (at - tick) / rise);
        return peak * (1f - (tick - at) / fall);
    }

    private static Flash strongest(Flash... flashes) {
        Flash best = Flash.NONE;
        for (Flash f : flashes) if (f.alpha() > best.alpha()) best = f;
        return best;
    }

    private static float clamp01(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }

    private ShiftFx() {}
}
