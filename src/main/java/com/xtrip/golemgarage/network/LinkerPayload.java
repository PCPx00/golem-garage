package com.xtrip.golemgarage.network;

import com.xtrip.golemgarage.GolemGarage;
import com.xtrip.golemgarage.item.GolemLinkerItem;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server: a button on the Golem Linker's screen that changes the Linker itself. */
public record LinkerPayload(boolean offhand, int action, int arg) implements CustomPacketPayload {
    public static final int MODE = 0, GROUP = 1, CLEAR_MARKS = 2;
    public static final Type<LinkerPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(GolemGarage.MOD_ID, "linker"));
    public static final StreamCodec<ByteBuf, LinkerPayload> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, LinkerPayload::offhand,
            ByteBufCodecs.VAR_INT, LinkerPayload::action, ByteBufCodecs.VAR_INT, LinkerPayload::arg, LinkerPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(LinkerPayload p, IPayloadContext context) {
        context.enqueueWork(() -> {
            var stack = context.player().getItemInHand(p.offhand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
            if (!(stack.getItem() instanceof GolemLinkerItem)) {
                return;
            }
            GolemLinkerItem.Mode[] all = GolemLinkerItem.Mode.values();
            switch (p.action) {
                case MODE -> GolemLinkerItem.setMode(stack, all[Math.floorMod(p.arg, all.length)]);
                case GROUP -> GolemLinkerItem.setGroup(stack, p.arg);
                case CLEAR_MARKS -> GolemLinkerItem.clearMarks(stack);
                default -> {
                }
            }
        });
    }
}
