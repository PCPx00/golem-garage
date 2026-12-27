package com.xtrip.golemgarage.network;

import com.xtrip.golemgarage.GolemGarage;
import com.xtrip.golemgarage.colossus.ColossusEntity;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server: the driver of a Colossus punches, stomps or fires. */
public record ColossusPayload(int action) implements CustomPacketPayload {
    public static final Type<ColossusPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(GolemGarage.MOD_ID, "colossus"));
    public static final StreamCodec<ByteBuf, ColossusPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ColossusPayload::action, ColossusPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(ColossusPayload p, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player && player.getVehicle() instanceof ColossusEntity c && c.getControllingPassenger() == player) {
                c.act(p.action(), player.getLookAngle());
            }
        });
    }
}
