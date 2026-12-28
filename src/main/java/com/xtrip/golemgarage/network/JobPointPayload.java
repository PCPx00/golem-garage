package com.xtrip.golemgarage.network;

import com.xtrip.golemgarage.GolemGarage;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client to server: the player pointed at a block to tell a golem where to work; {@code me} means follow me. */
public record JobPointPayload(int entityId, int kind, BlockPos pos, Direction face, boolean me) implements CustomPacketPayload {
    public static final Type<JobPointPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(GolemGarage.MOD_ID, "job_point"));
    public static final StreamCodec<ByteBuf, JobPointPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, JobPointPayload::entityId, ByteBufCodecs.VAR_INT, JobPointPayload::kind,
            BlockPos.STREAM_CODEC, JobPointPayload::pos, Direction.STREAM_CODEC, JobPointPayload::face,
            ByteBufCodecs.BOOL, JobPointPayload::me, JobPointPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
