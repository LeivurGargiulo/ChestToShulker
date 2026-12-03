package dev.leivur.chesttoshulker.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** S2C: job progress. state: 0 scanning, 1 moving, 2 done, 3 cancelled, 4 no shulker space. */
public record ProgressPayload(int state, int itemsMoved, int containersLeft, int leftover)
        implements CustomPacketPayload {
    public static final int SCANNING = 0, MOVING = 1, DONE = 2, CANCELLED = 3, NO_SPACE = 4;

    public static final Type<ProgressPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("chesttoshulker", "progress"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ProgressPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ProgressPayload::state,
            ByteBufCodecs.VAR_INT, ProgressPayload::itemsMoved,
            ByteBufCodecs.VAR_INT, ProgressPayload::containersLeft,
            ByteBufCodecs.VAR_INT, ProgressPayload::leftover,
            ProgressPayload::new);

    @Override
    public Type<ProgressPayload> type() {
        return TYPE;
    }
}
