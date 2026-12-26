package com.example.rpitems;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server -> client: show (or refresh) the seller's screen. */
public record OpenTerminalPayload(BlockPos pos, int price, int sum) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<OpenTerminalPayload> TYPE = new CustomPacketPayload.Type<>(
            ResourceLocation.fromNamespaceAndPath(RpItemsMod.MODID, "open_terminal"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OpenTerminalPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, OpenTerminalPayload::pos,
            ByteBufCodecs.INT, OpenTerminalPayload::price,
            ByteBufCodecs.INT, OpenTerminalPayload::sum,
            OpenTerminalPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Only ever runs on a client. */
    public static void handle(OpenTerminalPayload payload, IPayloadContext context) {
        TerminalScreen.show(payload);
    }
}
