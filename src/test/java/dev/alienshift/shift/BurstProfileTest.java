package dev.alienshift.shift;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class BurstProfileTest {
    private static final ShiftTimings T = ShiftTimings.DEFAULT;

    private static BurstProfile.Frame at(ShiftTimings.Burst b, float tick) {
        return BurstProfile.sample(b, tick, false);
    }

    @Test
    void screenIsNotFloodedUntilTheBurst() {
        ShiftTimings.Burst b = T.transform();
        for (float t = 0; t < b.burst(); t += 0.25f) {
            assertTrue(at(b, t).fill() <= 0.1f + 1e-4f, "t=" + t);
        }
    }

    @Test
    void characterWhitensBeforeItSwellsAndSpikesAppearSmallFirst() {
        ShiftTimings.Burst b = T.transform();
        float span = b.burst() - b.chargeStart();
        BurstProfile.Frame early = at(b, b.chargeStart() + 0.2f * span);
        assertTrue(early.whiteness() > 0.5f);
        assertEquals(0f, early.swell(), 1e-4f);
        assertEquals(0f, early.spikes(), 1e-4f);

        BurstProfile.Frame mid = at(b, b.chargeStart() + 0.5f * span);
        BurstProfile.Frame late = at(b, b.burst() - 0.5f);
        assertEquals(1f, mid.whiteness(), 1e-4f);
        assertTrue(mid.spikes() > 0f && mid.spikes() < 0.5f, "spikes start small: " + mid.spikes());
        assertTrue(late.spikes() > 0.9f, "spikes grow: " + late.spikes());
        assertTrue(late.swell() > mid.swell());
    }

    @Test
    void screenIsFullyCoveredWhenTheFormIsSwapped() {
        for (ShiftTimings.Burst b : new ShiftTimings.Burst[] {T.transform(), T.revert()}) {
            assertEquals(1f, at(b, b.swap()).fill(), 0.02f, b.toString());
        }
    }

    @Test
    void burstThrowsSpikesOutwardThenEverythingFades() {
        ShiftTimings.Burst b = T.transform();
        BurstProfile.Frame atBurst = at(b, b.burst());
        BurstProfile.Frame peak = at(b, b.fillPeak());
        assertTrue(peak.spikeOut() > atBurst.spikeOut());
        assertTrue(peak.ring() > atBurst.ring());
        BurstProfile.Frame end = at(b, b.length());
        assertEquals(0f, end.fill(), 1e-4f);
        assertEquals(0f, end.whiteness(), 1e-4f);
        assertEquals(0f, end.spikeAlpha(), 1e-4f);
    }

    @Test
    void revertDeviceBlinksBeforeTheCharge() {
        ShiftTimings.Burst b = T.revert();
        boolean sawOn = false;
        boolean sawOff = false;
        for (float t = 0; t < b.chargeStart(); t += 0.5f) {
            float d = BurstProfile.sample(b, t, true).device();
            sawOn |= d > 0.9f;
            sawOff |= d < 0.2f;
        }
        assertTrue(sawOn && sawOff);
    }
}
