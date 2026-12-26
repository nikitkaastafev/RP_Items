package com.example.rpitems;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client -> server: OK (withdraw = false, sets the price) or "Снять" (withdraw = true). */
public record TerminalActionPayload(BlockPos pos, boolean withdraw, int price) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<TerminalActionPayload> TYPE = new CustomPacketPayload.Type<>(
            ResourceLocation.fromNamespaceAndPath(RpItemsMod.MODID, "terminal_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TerminalActionPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, TerminalActionPayload::pos,
            ByteBufCodecs.BOOL, TerminalActionPayload::withdraw,
            ByteBufCodecs.INT, TerminalActionPayload::price,
            TerminalActionPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TerminalActionPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            TerminalHandler.onAction(player, payload);
        }
    }
}
