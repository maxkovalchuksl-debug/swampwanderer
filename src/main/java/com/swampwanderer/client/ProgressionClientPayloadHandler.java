package com.swampwanderer.client;

import com.swampwanderer.progression.ProgressionNetwork;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client-only network payload handler isolated from common network registration.
 */
public final class ProgressionClientPayloadHandler {
    private ProgressionClientPayloadHandler() {}

    public static void handleSync(ProgressionNetwork.SyncPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> ProgressionClientState.applySync(payload.dataTag(), payload.configTag()));
    }
}
