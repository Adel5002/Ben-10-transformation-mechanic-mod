package dev.alienshift.network;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModNetwork {
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(ShiftSyncPayload.TYPE, ShiftSyncPayload.STREAM_CODEC, ShiftSyncPayload::handle);
        registrar.playToServer(ShiftActionPayload.TYPE, ShiftActionPayload.STREAM_CODEC, ShiftActionPayload::handle);
    }

    private ModNetwork() {}
}
