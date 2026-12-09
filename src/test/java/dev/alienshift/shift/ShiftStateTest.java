package dev.alienshift.shift;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ShiftStateTest {
    private static final ShiftTimings T = new ShiftTimings(40, 300, 200, 60, 20, 1200, 300);

    private static List<ShiftEvent> run(ShiftState s, int ticks) {
        List<ShiftEvent> all = new ArrayList<>();
        for (int i = 0; i < ticks; i++) all.addAll(s.tick(T));
        return all;
    }

    @Test
    void transformationFiresPhasesInOrderAndCompletesOnTime() {
        ShiftState s = new ShiftState();
        List<ShiftEvent> out = new ArrayList<>();
        assertTrue(s.startTransform("alienshift:brute", out));
        assertEquals(List.of(ShiftEvent.TRANSFORM_STARTED), out);

        List<ShiftEvent> events = run(s, 39);
        assertEquals(List.of(ShiftEvent.ACTIVATION_FLASH, ShiftEvent.MORPH_STARTED, ShiftEvent.EMBLEM_FLASH), events);
        assertEquals(ShiftPhase.TRANSFORMING, s.phase());

        assertEquals(List.of(ShiftEvent.TRANSFORM_COMPLETED), s.tick(T));
        assertEquals(ShiftPhase.TRANSFORMED, s.phase());
        assertEquals(300, s.formTicksLeft());
        assertEquals(1f, s.morphProgress(T));
    }

    @Test
    void morphProgressRampsBetweenMorphStartAndEmblem() {
        ShiftState s = new ShiftState();
        s.startTransform("f", new ArrayList<>());
        run(s, T.morphStartTick());
        assertEquals(0f, s.morphProgress(T));
        run(s, (T.emblemFlashTick() - T.morphStartTick()) / 2);
        assertEquals(0.5f, s.morphProgress(T), 0.06f);
        run(s, T.emblemFlashTick());
        assertEquals(1f, s.morphProgress(T));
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
        run(s, 20);
        assertEquals(ShiftPhase.IDLE, s.phase());
        assertTrue(s.rechargeTicksLeft() > 0);
        assertFalse(s.startTransform("g", out));
    }

    @Test
    void timeoutWarnsThenRevertsWithFullRecharge() {
        ShiftState s = new ShiftState();
        s.startTransform("f", new ArrayList<>());
        run(s, 40);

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

        List<ShiftEvent> revert = run(s, 20);
        assertEquals(List.of(ShiftEvent.FORM_REMOVED, ShiftEvent.REVERT_COMPLETED), revert);
        assertEquals(ShiftPhase.IDLE, s.phase());
        assertFalse(s.hasForm());
        assertEquals(1200, s.rechargeTicksLeft());
    }

    @Test
    void formIsSwappedUnderTheFlashPeak() {
        ShiftState s = new ShiftState();
        s.startTransform("f", new ArrayList<>());
        run(s, 40);
        s.requestRevert(new ArrayList<>());
        List<ShiftEvent> events = run(s, T.revertSwapTick());
        assertEquals(List.of(ShiftEvent.FORM_REMOVED), events);
        assertEquals(0f, s.morphProgress(T));
    }

    @Test
    void manualRevertUsesShortRecharge() {
        ShiftState s = new ShiftState();
        s.startTransform("f", new ArrayList<>());
        run(s, 40);
        assertTrue(s.requestRevert(new ArrayList<>()));
        assertFalse(s.timedOut());
        run(s, 20);
        assertEquals(300, s.rechargeTicksLeft());
        List<ShiftEvent> events = run(s, 300);
        assertEquals(List.of(ShiftEvent.RECHARGED), events);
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
}
