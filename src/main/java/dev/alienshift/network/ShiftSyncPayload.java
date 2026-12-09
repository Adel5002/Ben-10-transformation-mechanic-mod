package dev.alienshift.network;

import dev.alienshift.AlienShift;
import dev.alienshift.registry.ModAttachments;
import dev.alienshift.shift.ShiftState;
import dev.alienshift.shift.ShiftStateCodecs;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server to client: full state of one player's device, sent on every state change. */
public record ShiftSyncPayload(int entityId, ShiftState state) implements CustomPacketPayload {
    public static final Type<ShiftSyncPayload> TYPE = new Type<>(AlienShift.id("sync"));

    public static final StreamCodec<FriendlyByteBuf, ShiftSyncPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ShiftSyncPayload::entityId,
            ShiftStateCodecs.STREAM_CODEC.cast(), ShiftSyncPayload::state,
            ShiftSyncPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Runs on the client main thread. Uses only common classes, so it is safe to reference from common code. */
    public static void handle(ShiftSyncPayload payload, IPayloadContext context) {
        Entity entity = context.player().level().getEntity(payload.entityId());
        if (entity != null) {
            entity.getData(ModAttachments.SHIFT_STATE).copyFrom(payload.state());
            entity.refreshDimensions();
        }
    }
}
