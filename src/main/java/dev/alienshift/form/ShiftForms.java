package dev.alienshift.form;

import dev.alienshift.AlienShift;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * The forms on the device dial, in dial order. Placeholders for testing the mechanic until the real
 * roster is designed; they only change stats and size, models come later with GeckoLib.
 */
public final class ShiftForms {
    public static final ShiftForm BRUTE = new ShiftForm(AlienShift.id("brute"), 0.6, -0.15, 6.0, 10.0, 0.0, 0xD9603B);
    public static final ShiftForm QUICKSHIFT = new ShiftForm(AlienShift.id("quickshift"), -0.1, 0.8, 1.0, 0.0, 0.3, 0x83E9FF);
    public static final ShiftForm SPROUT = new ShiftForm(AlienShift.id("sprout"), -0.55, 0.2, -0.5, -6.0, 0.15, 0x7BD93B);

    private static final List<ShiftForm> ALL = List.of(BRUTE, QUICKSHIFT, SPROUT);

    public static List<ShiftForm> all() {
        return ALL;
    }

    public static int count() {
        return ALL.size();
    }

    public static ShiftForm byIndex(int index) {
        return ALL.get(Math.floorMod(index, ALL.size()));
    }

    public static Optional<ShiftForm> byId(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null) return Optional.empty();
        return ALL.stream().filter(f -> f.id().equals(rl)).findFirst();
    }

    private ShiftForms() {}
}
