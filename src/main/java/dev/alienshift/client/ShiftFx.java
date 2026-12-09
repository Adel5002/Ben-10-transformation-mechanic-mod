package dev.alienshift.client;

import dev.alienshift.shift.BurstProfile;
import dev.alienshift.shift.ShiftColors;
import dev.alienshift.shift.ShiftPhase;
import dev.alienshift.shift.ShiftState;
import dev.alienshift.shift.ShiftTimings;

/** Client-side view of a player's sequence: burst frame, device glow, camera effects. */
public final class ShiftFx {
    public static BurstProfile.Frame frame(ShiftState s, ShiftTimings t, float partial) {
        ShiftTimings.Burst b = s.burst(t);
        if (b == null) return BurstProfile.Frame.NONE;
        return BurstProfile.sample(b, s.phaseTick() + partial, s.phase() == ShiftPhase.REVERTING);
    }

    /** Wrist device glow: lit while transforming starts, blinking during the warning and before a revert. */
    public static float deviceGlow(ShiftState s, ShiftTimings t, float partial) {
        if (s.phase() == ShiftPhase.TRANSFORMED) return warningLit(s, t) ? 1f : 0f;
        return frame(s, t, partial).device();
    }

    public static int deviceColor(ShiftState s) {
        if (s.phase() == ShiftPhase.TRANSFORMED) return ShiftColors.ALARM;
        return ShiftColors.burst(s);
    }

    /** Whether the warning light is lit right now (blinks faster near the end). */
    public static boolean warningLit(ShiftState s, ShiftTimings t) {
        if (!s.isWarning(t)) return false;
        int interval = Math.max(1, t.beepInterval(s.formTicksLeft()));
        return (s.formTicksLeft() % interval) >= interval * 0.4f;
    }

    /** FOV multiplier: slow push-in while the energy gathers, a hard punch-out on the burst. */
    public static float fov(ShiftState s, ShiftTimings t, float partial) {
        ShiftTimings.Burst b = s.burst(t);
        if (b == null) return 1f;
        float tick = s.phaseTick() + partial;
        BurstProfile.Frame f = BurstProfile.sample(b, tick, s.phase() == ShiftPhase.REVERTING);
        float pushIn = tick < b.burst() ? -0.08f * f.charge() * f.charge() : 0f;
        float since = tick - b.burst();
        float punch = since >= 0 && since < 8 ? 0.2f * (1f - since / 8f) : 0f;
        return 1f + pushIn + punch;
    }

    /** Camera roll shake in degrees: builds with the charge, kicks on the burst. */
    public static float roll(ShiftState s, ShiftTimings t, float partial) {
        ShiftTimings.Burst b = s.burst(t);
        if (b == null) return 0f;
        float tick = s.phaseTick() + partial;
        float charge = tick < b.burst() ? BurstProfile.sample(b, tick, false).charge() : 0f;
        float since = tick - b.burst();
        float kick = since >= 0 && since < 10 ? 1f - since / 10f : 0f;
        return (float) Math.sin(tick * 2.7f) * (1.6f * charge * charge + 3.5f * kick);
    }

    private ShiftFx() {}
}
