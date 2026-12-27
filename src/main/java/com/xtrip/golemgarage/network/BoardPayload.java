package com.xtrip.golemgarage.network;

import com.xtrip.golemgarage.GolemGarage;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server: a button pressed on a board's screen (the Crew Board, the Race Board). */
public record BoardPayload(BlockPos pos, int action, int arg) implements CustomPacketPayload {
    /** A block entity with buttons. */
    public interface Board {
        void press(ServerPlayer player, int action, int arg);
    }

    public static final Type<BoardPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(GolemGarage.MOD_ID, "board"));
    public static final StreamCodec<ByteBuf, BoardPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, BoardPayload::pos, ByteBufCodecs.VAR_INT, BoardPayload::action, ByteBufCodecs.VAR_INT, BoardPayload::arg,
            BoardPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(BoardPayload p, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player && player.distanceToSqr(p.pos().getCenter()) < 10 * 10
                    && player.level().isLoaded(p.pos()) && player.level().getBlockEntity(p.pos()) instanceof Board b) {
                b.press(player, p.action(), p.arg());
            }
        });
    }
}
