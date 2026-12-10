package dev.alienshift.shift;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Per-player transformation state machine. Plain Java with no game dependencies, so it can run
 * identically on the server (authoritative) and on the client (smooth local prediction between syncs),
 * and be unit tested.
 */
public final class ShiftState {
    private ShiftPhase phase = ShiftPhase.IDLE;
    private String formId = "";
    private int selected;
    private int phaseTick;
    private int formTicksLeft;
    private int rechargeTicksLeft;
    private boolean timedOut;
    /** Ticks left of the form's active ability, and of its cooldown. Not saved: a relog just ends them. */
    private int abilityTicks;
    private int abilityCooldown;
    /** Ticks left of the form's ultimate, and of its cooldown. Not saved either. */
    private int ultimateTicks;
    private int ultimateCooldown;

    public ShiftState() {}

    public ShiftState(ShiftPhase phase, String formId, int selected, int phaseTick,
                      int formTicksLeft, int rechargeTicksLeft, boolean timedOut) {
        this.phase = Objects.requireNonNull(phase);
        this.formId = Objects.requireNonNull(formId);
        this.selected = selected;
        this.phaseTick = phaseTick;
        this.formTicksLeft = formTicksLeft;
        this.rechargeTicksLeft = rechargeTicksLeft;
        this.timedOut = timedOut;
    }

    public ShiftState copy() {
        ShiftState c = new ShiftState(phase, formId, selected, phaseTick, formTicksLeft, rechargeTicksLeft, timedOut);
        c.setAbility(abilityTicks, abilityCooldown);
        c.setUltimate(ultimateTicks, ultimateCooldown);
        return c;
    }

    /** Restores the ability timers (network sync). */
    public void setAbility(int ticks, int cooldown) {
        abilityTicks = Math.max(0, ticks);
        abilityCooldown = Math.max(0, cooldown);
    }

    /** Restores the ultimate timers (network sync). */
    public void setUltimate(int ticks, int cooldown) {
        ultimateTicks = Math.max(0, ticks);
        ultimateCooldown = Math.max(0, cooldown);
    }

    public void copyFrom(ShiftState other) {
        phase = other.phase;
        formId = other.formId;
        selected = other.selected;
        phaseTick = other.phaseTick;
        formTicksLeft = other.formTicksLeft;
        rechargeTicksLeft = other.rechargeTicksLeft;
        timedOut = other.timedOut;
        abilityTicks = other.abilityTicks;
        abilityCooldown = other.abilityCooldown;
        ultimateTicks = other.ultimateTicks;
        ultimateCooldown = other.ultimateCooldown;
    }

    // ---- queries ----

    public ShiftPhase phase() { return phase; }
    public String formId() { return formId; }
    public int selected() { return selected; }
    public int phaseTick() { return phaseTick; }
    public int formTicksLeft() { return formTicksLeft; }
    public int rechargeTicksLeft() { return rechargeTicksLeft; }
    public boolean timedOut() { return timedOut; }
    public int abilityTicks() { return abilityTicks; }
    public int abilityCooldown() { return abilityCooldown; }

    public boolean abilityActive() {
        return phase == ShiftPhase.TRANSFORMED && abilityTicks > 0;
    }

    public int ultimateTicks() { return ultimateTicks; }
    public int ultimateCooldown() { return ultimateCooldown; }

    public boolean ultimateActive() {
        return phase == ShiftPhase.TRANSFORMED && ultimateTicks > 0;
    }

    public boolean hasForm() {
        return !formId.isEmpty();
    }

    public boolean canTransform() {
        return phase == ShiftPhase.IDLE && rechargeTicksLeft <= 0;
    }

    public boolean canRevert() {
        return phase == ShiftPhase.TRANSFORMED;
    }

    /** True while the form should be blinking a warning. */
    public boolean isWarning(ShiftTimings t) {
        return phase == ShiftPhase.TRANSFORMED && formTicksLeft <= t.warningTicks();
    }

    /** Whether the form (rather than the human) is what everyone sees right now. */
    public boolean formShown(ShiftTimings t) {
        return switch (phase) {
            case IDLE -> false;
            case TRANSFORMED -> true;
            case TRANSFORMING -> phaseTick >= t.transform().swap();
            case REVERTING -> phaseTick < t.revert().swap();
        };
    }

    /** The burst timeline of the current phase, or null when no sequence is playing. */
    public ShiftTimings.Burst burst(ShiftTimings t) {
        return switch (phase) {
            case TRANSFORMING -> t.transform();
            case REVERTING -> t.revert();
            default -> null;
        };
    }

    // ---- actions ----

    public void select(int index, int formCount) {
        if (formCount <= 0) return;
        selected = Math.floorMod(index, formCount);
    }

    public void cycle(int direction, int formCount) {
        select(selected + Integer.signum(direction), formCount);
    }

    /** Starts the transformation into {@code form}. Returns false if the device is busy or recharging. */
    public boolean startTransform(String form, List<ShiftEvent> out) {
        if (!canTransform() || form == null || form.isEmpty()) return false;
        phase = ShiftPhase.TRANSFORMING;
        formId = form;
        phaseTick = 0;
        timedOut = false;
        out.add(ShiftEvent.TRANSFORM_STARTED);
        return true;
    }

    /** Manual revert. Returns false unless fully transformed. */
    public boolean requestRevert(List<ShiftEvent> out) {
        if (!canRevert()) return false;
        beginRevert(false, out);
        return true;
    }

    /** Starts the form's ability. Returns false unless transformed and off cooldown. */
    public boolean startAbility(int duration, int cooldown) {
        if (phase != ShiftPhase.TRANSFORMED || abilityCooldown > 0 || abilityTicks > 0) return false;
        abilityTicks = duration;
        abilityCooldown = duration + cooldown;
        return true;
    }

    /** Starts the form's ultimate. Returns false unless transformed and off cooldown. */
    public boolean startUltimate(int duration, int cooldown) {
        if (phase != ShiftPhase.TRANSFORMED || ultimateCooldown > 0 || ultimateTicks > 0) return false;
        ultimateTicks = duration;
        ultimateCooldown = duration + cooldown;
        return true;
    }

    /** Debug/command helper: sets the remaining form time. */
    public void setFormTicksLeft(int ticks) {
        if (phase == ShiftPhase.TRANSFORMED) formTicksLeft = Math.max(1, ticks);
    }

    public void clearRecharge(List<ShiftEvent> out) {
        if (rechargeTicksLeft > 0) {
            rechargeTicksLeft = 0;
            out.add(ShiftEvent.RECHARGED);
        }
    }

    /** Ends any form immediately with no sequence (death, dimension edge cases, admin reset). */
    public void forceReset() {
        phase = ShiftPhase.IDLE;
        formId = "";
        phaseTick = 0;
        formTicksLeft = 0;
        timedOut = false;
        abilityTicks = 0;
        abilityCooldown = 0;
        ultimateTicks = 0;
        ultimateCooldown = 0;
    }

    // ---- tick ----

    public List<ShiftEvent> tick(ShiftTimings t) {
        List<ShiftEvent> out = new ArrayList<>(2);
        switch (phase) {
            case IDLE -> {
                if (rechargeTicksLeft > 0 && --rechargeTicksLeft == 0) out.add(ShiftEvent.RECHARGED);
            }
            case TRANSFORMING -> {
                ShiftTimings.Burst b = t.transform();
                phaseTick++;
                if (phaseTick == b.chargeStart()) out.add(ShiftEvent.CHARGE_STARTED);
                if (phaseTick == b.burst()) out.add(ShiftEvent.BURST);
                if (phaseTick == b.swap()) out.add(ShiftEvent.FORM_APPLIED);
                if (phaseTick >= b.length()) {
                    phase = ShiftPhase.TRANSFORMED;
                    phaseTick = 0;
                    formTicksLeft = t.formDurationTicks();
                    out.add(ShiftEvent.TRANSFORM_COMPLETED);
                }
            }
            case TRANSFORMED -> {
                phaseTick++;
                if (abilityTicks > 0) abilityTicks--;
                if (abilityCooldown > 0) abilityCooldown--;
                if (ultimateTicks > 0) ultimateTicks--;
                if (ultimateCooldown > 0) ultimateCooldown--;
                formTicksLeft--;
                if (formTicksLeft <= 0) {
                    beginRevert(true, out);
                } else {
                    int interval = t.beepInterval(formTicksLeft);
                    if (interval > 0 && formTicksLeft % interval == 0) out.add(ShiftEvent.WARNING_BEEP);
                }
            }
            case REVERTING -> {
                ShiftTimings.Burst b = t.revert();
                phaseTick++;
                if (phaseTick == b.chargeStart()) out.add(ShiftEvent.CHARGE_STARTED);
                if (phaseTick == b.burst()) out.add(ShiftEvent.BURST);
                if (phaseTick == b.swap()) out.add(ShiftEvent.FORM_REMOVED);
                if (phaseTick >= b.length()) {
                    rechargeTicksLeft = timedOut ? t.rechargeTicks() : t.manualRechargeTicks();
                    phase = ShiftPhase.IDLE;
                    formId = "";
                    phaseTick = 0;
                    formTicksLeft = 0;
                    out.add(ShiftEvent.REVERT_COMPLETED);
                }
            }
        }
        return out;
    }

    private void beginRevert(boolean timeout, List<ShiftEvent> out) {
        phase = ShiftPhase.REVERTING;
        phaseTick = 0;
        abilityTicks = 0;
        abilityCooldown = 0;
        ultimateTicks = 0;
        ultimateCooldown = 0;
        formTicksLeft = 0;
        timedOut = timeout;
        out.add(ShiftEvent.REVERT_STARTED);
    }

    @Override
    public String toString() {
        return "ShiftState{" + phase + ", form=" + formId + ", sel=" + selected + ", t=" + phaseTick
                + ", left=" + formTicksLeft + ", recharge=" + rechargeTicksLeft + ", timedOut=" + timedOut + ", ability=" + abilityTicks + "/" + abilityCooldown
                + ", ultimate=" + ultimateTicks + "/" + ultimateCooldown + '}';
    }
}
