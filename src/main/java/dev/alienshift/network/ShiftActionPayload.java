package dev.alienshift.network;

import dev.alienshift.AlienShift;
import dev.alienshift.server.FormAbilities;
import dev.alienshift.server.ShiftServer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server: a key press on the device. The server validates everything. */
public record ShiftActionPayload(Action action) implements CustomPacketPayload {
    public enum Action { TOGGLE, NEXT_FORM, PREVIOUS_FORM, ABILITY, ULTIMATE }

    public static final Type<ShiftActionPayload> TYPE = new Type<>(AlienShift.id("action"));

    public static final StreamCodec<FriendlyByteBuf, ShiftActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT.map(i -> Action.values()[Math.floorMod(i, Action.values().length)], Action::ordinal),
            ShiftActionPayload::action,
            ShiftActionPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ShiftActionPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) return;
        // abilities belong to the form, not the device: each checks the current form itself
        if (payload.action() == Action.ABILITY) {
            FormAbilities.use(player);
            return;
        }
        if (payload.action() == Action.ULTIMATE) {
            FormAbilities.useUltimate(player);
            return;
        }
        if (!ShiftServer.hasDevice(player)) return;
        switch (payload.action()) {
            case TOGGLE -> ShiftServer.toggle(player);
            case NEXT_FORM -> ShiftServer.cycle(player, 1);
            case PREVIOUS_FORM -> ShiftServer.cycle(player, -1);
            case ABILITY, ULTIMATE -> { }
        }
    }
}
