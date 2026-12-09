package dev.alienshift.form;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * A form the device can turn the player into. Stats are deltas applied as attribute modifiers.
 *
 * @param scale       added to the base size (0.5 = 1.5x)
 * @param speed       movement speed multiplier delta (0.3 = +30%)
 * @param attack      flat attack damage bonus
 * @param health      flat max health bonus
 * @param jump        jump strength multiplier delta
 * @param color       accent colour for HUD and particles
 */
public record ShiftForm(ResourceLocation id, double scale, double speed, double attack, double health,
                        double jump, int color) {

    public Component displayName() {
        return Component.translatable("form." + id.getNamespace() + "." + id.getPath());
    }
}
