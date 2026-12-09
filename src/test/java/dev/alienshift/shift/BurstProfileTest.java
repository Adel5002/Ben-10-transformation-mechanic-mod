package dev.alienshift.shift;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class BurstProfileTest {
    private static final ShiftTimings T = ShiftTimings.DEFAULT;

    @Test
    void screenIsNotFloodedUntilTheBurst() {
        ShiftTimings.Burst b = T.transform();
        for (float t = 0; t < b.burst(); t += 0.25f) {
            assertTrue(BurstProfile.sample(b, t, false).fill() <= 0.12f + 1e-4f, "t=" + t);
        }
    }

    @Test
    void glowGrowsFromTheCentreBeforeTheBurst() {
        ShiftTimings.Burst b = T.transform();
        float early = BurstProfile.sample(b, b.chargeStart() + 1, false).halo();
        float late = BurstProfile.sample(b, b.burst() - 4, false).halo();
        assertTrue(late > early * 3, early + " -> " + late);
    }

    @Test
    void screenIsFullyCoveredWhenTheFormIsSwapped() {
        for (ShiftTimings.Burst b : new ShiftTimings.Burst[] {T.transform(), T.revert()}) {
            assertEquals(1f, BurstProfile.sample(b, b.swap(), false).fill(), 0.02f, b.toString());
        }
    }

    @Test
    void burstTearsOutwardAndFadesToNothing() {
        ShiftTimings.Burst b = T.transform();
        BurstProfile.Frame atBurst = BurstProfile.sample(b, b.burst(), false);
        BurstProfile.Frame peak = BurstProfile.sample(b, b.fillPeak(), false);
        assertTrue(peak.halo() > 15f);
        assertTrue(peak.ring() > atBurst.ring());
        BurstProfile.Frame end = BurstProfile.sample(b, b.length(), false);
        assertEquals(0f, end.fill(), 1e-4f);
        assertEquals(0f, end.halo(), 1e-4f);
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
