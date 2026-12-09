package dev.alienshift.registry;

import dev.alienshift.AlienShift;
import dev.alienshift.shift.ShiftState;
import dev.alienshift.shift.ShiftStateCodecs;
import java.util.function.Supplier;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, AlienShift.MOD_ID);

    /** Not copied on death: dying ends the form, and the device recharge resets. */
    public static final Supplier<AttachmentType<ShiftState>> SHIFT_STATE = ATTACHMENT_TYPES.register(
            "shift_state", () -> AttachmentType.builder(ShiftState::new).serialize(ShiftStateCodecs.CODEC).build());

    private ModAttachments() {}
}
