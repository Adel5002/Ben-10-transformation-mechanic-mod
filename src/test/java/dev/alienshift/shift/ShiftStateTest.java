package dev.alienshift.shift;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ShiftStateTest {
    private static final ShiftTimings T = new ShiftTimings(40, 300, 200, 60, 30, 1200, 300);

    private static List<ShiftEvent> run(ShiftState s, int ticks) {
        List<ShiftEvent> all = new ArrayList<>();
        for (int i = 0; i < ticks; i++) all.addAll(s.tick(T));
        return all;
    }

    private static ShiftState transformed() {
        ShiftState s = new ShiftState();
        s.startTransform("f", new ArrayList<>());
        run(s, 40);
        return s;
    }

    @Test
    void transformationChargesBurstsThenSwapsUnderTheFlood() {
        ShiftState s = new ShiftState();
        List<ShiftEvent> out = new ArrayList<>();
        assertTrue(s.startTransform("alienshift:brute", out));
        assertEquals(List.of(ShiftEvent.TRANSFORM_STARTED), out);

        List<ShiftEvent> events = run(s, 39);
        assertEquals(List.of(ShiftEvent.CHARGE_STARTED, ShiftEvent.BURST, ShiftEvent.FORM_APPLIED), events);
        assertEquals(ShiftPhase.TRANSFORMING, s.phase());

        assertEquals(List.of(ShiftEvent.TRANSFORM_COMPLETED), s.tick(T));
        assertEquals(ShiftPhase.TRANSFORMED, s.phase());
        assertEquals(300, s.formTicksLeft());
        assertTrue(s.formShown(T));
    }

    @Test
    void formAppearsOnlyAtTheSwapTick() {
        ShiftState s = new ShiftState();
        s.startTransform("f", new ArrayList<>());
        int swap = T.transform().swap();
        run(s, swap - 1);
        assertFalse(s.formShown(T));
        run(s, 1);
        assertTrue(s.formShown(T));
    }

    @Test
    void burstMomentsAreOrdered() {
        for (ShiftTimings.Burst b : List.of(T.transform(), T.revert(),
                new ShiftTimings(10, 300, 200, 60, 10, 0, 0).transform(),
                new ShiftTimings(10, 300, 200, 60, 10, 0, 0).revert())) {
            assertTrue(0 < b.chargeStart(), b.toString());
            assertTrue(b.chargeStart() < b.burst(), b.toString());
            assertTrue(b.burst() <= b.fillPeak(), b.toString());
            assertTrue(b.fillPeak() <= b.swap(), b.toString());
            assertTrue(b.swap() <= b.fadeStart(), b.toString());
            assertTrue(b.fadeStart() < b.length(), b.toString());
        }
    }

    @Test
    void cannotTransformWhileBusyOrRecharging() {
        ShiftState s = new ShiftState();
        List<ShiftEvent> out = new ArrayList<>();
        s.startTransform("f", out);
        assertFalse(s.startTransform("g", out));
        run(s, 40);
        assertFalse(s.startTransform("g", out));
        s.requestRevert(out);
        run(s, 30);
        assertEquals(ShiftPhase.IDLE, s.phase());
        assertTrue(s.rechargeTicksLeft() > 0);
        assertFalse(s.startTransform("g", out));
    }

    @Test
    void timeoutWarnsThenBurstsBackWithFullRecharge() {
        ShiftState s = transformed();

        List<ShiftEvent> beforeWarning = run(s, 99);
        assertFalse(beforeWarning.contains(ShiftEvent.WARNING_BEEP));
        assertFalse(s.isWarning(T));
        assertEquals(201, s.formTicksLeft());

        List<ShiftEvent> warning = run(s, 200);
        long beeps = warning.stream().filter(e -> e == ShiftEvent.WARNING_BEEP).count();
        // slow beeps every 20 ticks at 200..80, fast every 8 ticks at 56..8
        assertEquals(7 + 7, beeps);
        assertTrue(s.isWarning(T));

        assertEquals(List.of(ShiftEvent.REVERT_STARTED), s.tick(T));
        assertEquals(ShiftPhase.REVERTING, s.phase());
        assertTrue(s.timedOut());

        List<ShiftEvent> revert = run(s, 30);
        assertEquals(List.of(ShiftEvent.CHARGE_STARTED, ShiftEvent.BURST, ShiftEvent.FORM_REMOVED,
                ShiftEvent.REVERT_COMPLETED), revert);
        assertEquals(ShiftPhase.IDLE, s.phase());
        assertFalse(s.hasForm());
        assertEquals(1200, s.rechargeTicksLeft());
    }

    @Test
    void humanReturnsOnlyAtTheRevertSwapTick() {
        ShiftState s = transformed();
        s.requestRevert(new ArrayList<>());
        run(s, T.revert().swap() - 1);
        assertTrue(s.formShown(T));
        assertEquals(List.of(ShiftEvent.FORM_REMOVED), s.tick(T));
        assertFalse(s.formShown(T));
    }

    @Test
    void manualRevertUsesShortRecharge() {
        ShiftState s = transformed();
        assertTrue(s.requestRevert(new ArrayList<>()));
        assertFalse(s.timedOut());
        run(s, 30);
        assertEquals(300, s.rechargeTicksLeft());
        assertEquals(List.of(ShiftEvent.RECHARGED), run(s, 300));
        assertTrue(s.canTransform());
    }

    @Test
    void revertOnlyFromTransformed() {
        ShiftState s = new ShiftState();
        assertFalse(s.requestRevert(new ArrayList<>()));
        s.startTransform("f", new ArrayList<>());
        assertFalse(s.requestRevert(new ArrayList<>()));
    }

    @Test
    void cycleWrapsAround() {
        ShiftState s = new ShiftState();
        s.cycle(-1, 3);
        assertEquals(2, s.selected());
        s.cycle(1, 3);
        assertEquals(0, s.selected());
        s.select(7, 3);
        assertEquals(1, s.selected());
    }

    @Test
    void clientCopyStaysInStepWithServer() {
        ShiftState server = new ShiftState();
        server.startTransform("f", new ArrayList<>());
        run(server, 17);
        ShiftState client = server.copy();
        for (int i = 0; i < 500; i++) {
            assertEquals(server.tick(T), client.tick(T));
            assertEquals(server.toString(), client.toString());
        }
    }

    @Test
    void abilityRunsThenCoolsDownOnlyWhileTransformed() {
        ShiftState idle = new ShiftState();
        assertFalse(idle.startAbility(8, 50));

        ShiftState s = transformed();
        assertTrue(s.startAbility(8, 50));
        assertFalse(s.startAbility(8, 50), "no second start while active");
        assertTrue(s.abilityActive());
        run(s, 8);
        assertFalse(s.abilityActive());
        assertEquals(50, s.abilityCooldown());
        assertFalse(s.startAbility(8, 50), "on cooldown");
        run(s, 50);
        assertEquals(0, s.abilityCooldown());
        assertTrue(s.startAbility(8, 50));
    }

    @Test
    void revertEndsTheAbility() {
        ShiftState s = transformed();
        s.startAbility(8, 50);
        s.requestRevert(new ArrayList<>());
        assertFalse(s.abilityActive());
        assertEquals(0, s.abilityCooldown());
        assertEquals(s.abilityTicks(), s.copy().abilityTicks());
    }

    @Test
    void ultimateRunsIndependentlyOfTheAbility() {
        assertFalse(new ShiftState().startUltimate(200, 900));
        ShiftState s = transformed();
        assertTrue(s.startAbility(8, 50));
        assertTrue(s.startUltimate(200, 900), "the ultimate has its own timer");
        assertFalse(s.startUltimate(200, 900));
        run(s, 199);
        assertTrue(s.ultimateActive());
        run(s, 1);
        assertFalse(s.ultimateActive());
        assertEquals(900, s.ultimateCooldown());
        ShiftState c = s.copy();
        assertEquals(900, c.ultimateCooldown());
    }

    @Test
    void revertEndsTheUltimate() {
        ShiftState s = transformed();
        s.startUltimate(200, 900);
        s.requestRevert(new ArrayList<>());
        assertFalse(s.ultimateActive());
        assertEquals(0, s.ultimateCooldown());
    }
}
