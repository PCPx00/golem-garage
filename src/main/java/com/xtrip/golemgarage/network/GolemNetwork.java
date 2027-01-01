package com.xtrip.golemgarage.network;

import com.xtrip.golemgarage.GolemGarage;
import com.xtrip.golemgarage.entity.GolemEntity;
import com.xtrip.golemgarage.golem.GolemRule;
import com.xtrip.golemgarage.golem.PartSlot;
import com.xtrip.golemgarage.item.GolemLinkerItem;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

@EventBusSubscriber(modid = GolemGarage.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class GolemNetwork {
    private static final double MAX_EDIT_DISTANCE = 16.0;

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("11");
        registrar.playToClient(MaterialsPayload.TYPE, MaterialsPayload.STREAM_CODEC, (payload, context) ->
                context.enqueueWork(() -> {
                    // A singleplayer client shares the server's list already; only remote clients need this.
                    if (net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer() == null) {
                        com.xtrip.golemgarage.golem.GolemMaterials.setExtras(
                                com.xtrip.golemgarage.data.DatapackMaterials.read(payload.data()));
                    }
                }));
        registrar.playToServer(com.xtrip.golemgarage.rival.RivalPayloads.Choose.TYPE,
                com.xtrip.golemgarage.rival.RivalPayloads.Choose.STREAM_CODEC, com.xtrip.golemgarage.rival.RivalPayloads::handle);
        registrar.playToClient(com.xtrip.golemgarage.rival.RivalPayloads.Open.TYPE,
                com.xtrip.golemgarage.rival.RivalPayloads.Open.STREAM_CODEC, (payload, context) ->
                        context.enqueueWork(() -> com.xtrip.golemgarage.client.ClientHooks.openRival(payload)));
        registrar.playToServer(BoardPayload.TYPE, BoardPayload.STREAM_CODEC, BoardPayload::handle);
        registrar.playToServer(ColossusPayload.TYPE, ColossusPayload.STREAM_CODEC, ColossusPayload::handle);
        registrar.playToClient(DiaryPayload.TYPE, DiaryPayload.STREAM_CODEC, (payload, context) ->
                context.enqueueWork(() -> com.xtrip.golemgarage.client.ClientHooks.diary(payload)));
        registrar.playToServer(LinkerPayload.TYPE, LinkerPayload.STREAM_CODEC, LinkerPayload::handle);
        registrar.playToServer(LinkerScrollPayload.TYPE, LinkerScrollPayload.STREAM_CODEC, GolemNetwork::handleLinkerScroll);
        registrar.playToServer(SetGolemRulesPayload.TYPE, SetGolemRulesPayload.STREAM_CODEC, GolemNetwork::handleRules);
        registrar.playToServer(GolemActionPayload.TYPE, GolemActionPayload.STREAM_CODEC, GolemNetwork::handleAction);
        registrar.playToServer(JobPointPayload.TYPE, JobPointPayload.STREAM_CODEC, GolemNetwork::handlePoint);
        registrar.playToServer(PickUpPayload.TYPE, PickUpPayload.STREAM_CODEC, GolemNetwork::handlePickUp);
        registrar.playToServer(GaragePlanPayload.TYPE, GaragePlanPayload.STREAM_CODEC, GaragePlanPayload::handle);
        registrar.playToServer(RigActionPayload.TYPE, RigActionPayload.STREAM_CODEC, RigActionPayload::handle);
        registrar.playToClient(StormPayload.TYPE, StormPayload.STREAM_CODEC, (payload, context) ->
                context.enqueueWork(() -> com.xtrip.golemgarage.client.ClientHooks.storm(payload.on())));
        registrar.playToServer(com.xtrip.golemgarage.tablet.TabletPayloads.Action.TYPE,
                com.xtrip.golemgarage.tablet.TabletPayloads.Action.STREAM_CODEC, com.xtrip.golemgarage.tablet.TabletServer::handle);
        registrar.playToClient(com.xtrip.golemgarage.tablet.TabletPayloads.Data.TYPE,
                com.xtrip.golemgarage.tablet.TabletPayloads.Data.STREAM_CODEC, (payload, context) ->
                        context.enqueueWork(() -> com.xtrip.golemgarage.client.ClientHooks.tabletData(payload)));
    }

    /** The golem the player may edit: theirs (or unowned), and within reach. */
    private static GolemEntity editable(IPayloadContext context, int entityId) {
        return editable(context, entityId, MAX_EDIT_DISTANCE);
    }

    private static GolemEntity editable(IPayloadContext context, int entityId, double range) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return null;
        }
        if (!(player.level().getEntity(entityId) instanceof GolemEntity golem)) {
            return null;
        }
        if (!golem.canEdit(player) || golem.distanceTo(player) > range) {
            return null;
        }
        return golem;
    }

    private static void handleRules(SetGolemRulesPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            GolemEntity golem = editable(context, payload.entityId());
            if (golem != null) {
                golem.adjustRules(GolemRule.fromTag(payload.rules()));
                com.xtrip.golemgarage.advancement.ModTriggers.award(context.player(), "rules_set");
            }
        });
    }

    private static void handlePoint(JobPointPayload p, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || !(player.level().getEntity(p.entityId()) instanceof GolemEntity golem)
                    || !golem.canEdit(player) || golem.isRogue() || golem.derelict() > 0 || golem.distanceTo(player) > 48
                    || p.kind() < 0 || p.kind() >= com.xtrip.golemgarage.golem.JobPoint.Kind.values().length) {
                return;
            }
            if (!p.me() && (player.distanceToSqr(p.pos().getCenter()) > 40 * 40 || !player.level().isLoaded(p.pos()))) {
                return;
            }
            com.xtrip.golemgarage.golem.JobPoint.apply(golem, player, com.xtrip.golemgarage.golem.JobPoint.Kind.values()[p.kind()],
                    p.me() ? null : p.pos(), p.face());
        });
    }

    private static void handleAction(GolemActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            // The Linker's screen clears links from as far off as it can show them.
            boolean far = (payload.action() == GolemActionPayload.CLEAR_PLACE || payload.action() == GolemActionPayload.CLEAR_LINKS)
                    && context.player().isHolding(com.xtrip.golemgarage.item.ModItems.GOLEM_LINKER.get());
            GolemEntity golem = editable(context, payload.entityId(), far ? 64 : MAX_EDIT_DISTANCE);
            if (golem == null || !(context.player() instanceof ServerPlayer player)) {
                return;
            }
            switch (payload.action()) {
                case GolemActionPayload.EJECT_PART -> {
                    PartSlot[] slots = PartSlot.values();
                    if (payload.arg() >= 0 && payload.arg() < slots.length) {
                        golem.ejectPart(player, slots[payload.arg()]);
                    }
                }
                case GolemActionPayload.SET_POST_HERE -> golem.setLink(GolemLinkerItem.Mode.POST, golem.blockPosition());
                case GolemActionPayload.REMOVE_MODULE -> golem.removeModule(player, payload.arg());
                case GolemActionPayload.COPY_RULES_TO_GROUP -> copyRulesToGroup(golem, player);
                case GolemActionPayload.SET_JOB -> {
                    var order = com.xtrip.golemgarage.golem.JobOrder.unpack(payload.arg());
                    if (!order.job().isOff()) {
                        golem.takeJob(order);
                        com.xtrip.golemgarage.advancement.ModTriggers.award(player, "rules_set");
                    }
                }
                case GolemActionPayload.CLEAR_PLACE -> {
                    GolemLinkerItem.Mode[] all = GolemLinkerItem.Mode.values();
                    if (payload.arg() >= 0 && payload.arg() < all.length) {
                        golem.setLink(all[payload.arg()], null);
                    }
                }
                case GolemActionPayload.ASK_DIARY -> net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                        new DiaryPayload(golem.getId(), golem.memory().page()));
                case GolemActionPayload.CLEAR_LINKS -> {
                    for (GolemLinkerItem.Mode m : GolemLinkerItem.Mode.MARKS) {
                        golem.setLink(m, null);
                    }
                }
                default -> {
                }
            }
        });
    }

    /** Gives every golem in the same group (same owner, loaded, same dimension) a copy of this golem's rules. */
    private static void copyRulesToGroup(GolemEntity source, ServerPlayer player) {
        int group = source.getGroup();
        if (group == 0) {
            return;
        }
        int n = 0;
        if (player.level() instanceof net.minecraft.server.level.ServerLevel sl) {
            for (GolemEntity g : sl.getEntities(com.xtrip.golemgarage.entity.ModEntities.GOLEM.get(),
                    g -> g != source && g.getGroup() == group && java.util.Objects.equals(g.getOwnerUuid(), source.getOwnerUuid())
                            && g.canEdit(player))) {
                g.keepRules(source.getRules());
                g.takeJob(source.jobOrder());
                if (source.ownRules()) {
                    g.adjustRules(source.getRules());
                }
                n++;
            }
        }
        player.displayClientMessage(net.minecraft.network.chat.Component.translatable("golemgarage.msg.group_copied", n, group)
                .withStyle(net.minecraft.ChatFormatting.GREEN), true);
    }

    private static void handleLinkerScroll(LinkerScrollPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            var stack = player.getItemInHand(payload.offhand() ? net.minecraft.world.InteractionHand.OFF_HAND
                    : net.minecraft.world.InteractionHand.MAIN_HAND);
            if (!(stack.getItem() instanceof GolemLinkerItem) || GolemLinkerItem.mode(stack) != GolemLinkerItem.Mode.GROUP) {
                return;
            }
            GolemLinkerItem.scrollGroup(stack, payload.dir() > 0 ? 1 : -1);
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("tooltip.golemgarage.linker_group",
                    GolemLinkerItem.group(stack)).withStyle(net.minecraft.ChatFormatting.YELLOW), true);
        });
    }

    /** Hotkey pick-up: a golem or cub the player owns (or nobody owns), within 7 blocks. */
    private static void handlePickUp(PickUpPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            var entity = player.level().getEntity(payload.entityId());
            if (entity == null || entity.distanceTo(player) > 7.0) {
                return;
            }
            if (entity instanceof GolemEntity golem) {
                golem.tryPickUp(player);
            } else if (entity instanceof com.xtrip.golemgarage.entity.CubEntity cub) {
                cub.tryPickUp(player);
            }
        });
    }

    private GolemNetwork() {
    }
}
