package dev.leivur.chesttoshulker.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** C2S: empty the full shulkers of the inventory into the open chest. */
public record UnloadPayload() implements CustomPacketPayload {
    public static final Type<UnloadPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("chesttoshulker", "unload"));
    public static final StreamCodec<RegistryFriendlyByteBuf, UnloadPayload> CODEC =
            StreamCodec.unit(new UnloadPayload());

    @Override
    public Type<UnloadPayload> type() {
        return TYPE;
    }
}
