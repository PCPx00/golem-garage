package com.xtrip.golemgarage.network;

import com.xtrip.golemgarage.GolemGarage;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server to client: a golem's diary, sent when its panel's Diary tab opens. */
public record DiaryPayload(int entityId, CompoundTag page) implements CustomPacketPayload {
    public static final Type<DiaryPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(GolemGarage.MOD_ID, "diary"));
    public static final StreamCodec<ByteBuf, DiaryPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DiaryPayload::entityId, ByteBufCodecs.COMPOUND_TAG, DiaryPayload::page, DiaryPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
