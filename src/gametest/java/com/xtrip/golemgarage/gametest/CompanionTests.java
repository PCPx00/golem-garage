package com.xtrip.golemgarage.gametest;

import com.xtrip.golemgarage.GolemGarage;
import com.xtrip.golemgarage.companion.CubRegistry;
import com.xtrip.golemgarage.companion.LostCubs;
import com.xtrip.golemgarage.entity.CubEntity;
import com.xtrip.golemgarage.entity.GolemEntity;
import com.xtrip.golemgarage.entity.ModEntities;
import com.xtrip.golemgarage.golem.JobOrder;
import com.xtrip.golemgarage.golem.GolemRule;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/** Cubs and following golems keep up with teleports and dimension changes. */
@GameTestHolder(GolemGarage.MOD_ID)
@PrefixGameTestTemplate(false)
public class CompanionTests {
    private static ServerPlayer player(GameTestHelper h, UUID id, Vec3 at) {
        MinecraftServer server = h.getLevel().getServer();
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(
                new com.mojang.authlib.GameProfile(id, "walker" + h.getLevel().random.nextInt(9999)), false);
        ServerPlayer p = new ServerPlayer(server, h.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, p, cookie);
        p.setGameMode(GameType.CREATIVE);
        p.setInvulnerable(true);
        p.teleportTo(h.getLevel(), at.x, at.y, at.z, 0, 0);
        return p;
    }

    /** Teleports and loads the ground there, as a real client's answer would. */
    private static void go(ServerPlayer p, ServerLevel to, double x, double y, double z) {
        p.teleportTo(to, x, y, z, 0, 0);
        to.getChunkSource().move(p);
    }

    private static CubEntity cub(ServerLevel level, UUID owner, Vec3 at) {
        CubEntity c = ModEntities.CUB.get().create(level);
        c.setOwnerUuid(owner);
        c.getStorage().setItem(0, new ItemStack(Items.DIAMOND, 7));
        c.moveTo(at.x, at.y, at.z, 0, 0);
        level.addFreshEntity(c);
        return c;
    }

    private static Entity find(MinecraftServer server, UUID id) {
        for (ServerLevel l : server.getAllLevels()) {
            Entity e = l.getEntity(id);
            if (e != null && !e.isRemoved()) {
                return e;
            }
        }
        return null;
    }

    private static boolean with(MinecraftServer server, UUID id, ServerPlayer p) {
        Entity e = find(server, id);
        return e != null && e.level() == p.level() && e.distanceTo(p) < 16;
    }

    /** A far teleport, then the Nether, then home: the cub and the following golem come each time, the worker never does. */
    @GameTest(template = "yard", timeoutTicks = 3000, batch = "companions1")
    public static void companionsJumpWithTheirOwner(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        UUID me = UUID.randomUUID();
        Vec3 home = h.absoluteVec(new Vec3(8.5, 2, 8.5));
        ServerPlayer p = player(h, me, home);
        UUID cub = cub(h.getLevel(), me, h.absoluteVec(new Vec3(10.5, 2, 8.5))).getUUID();
        GolemEntity g = CombatTests.golem(h, "hammer_arms", new BlockPos(6, 2, 6), GolemRule.Action.WAIT);
        g.setOwnerUuid(me);
        g.setJobOrder(JobOrder.DEFAULT);
        GolemEntity pal = CombatTests.golem(h, "golem_fists", new BlockPos(12, 2, 5), GolemRule.Action.FOLLOW_OWNER);
        pal.setOwnerUuid(me);
        UUID buddy = pal.getUUID();
        GolemEntity worker = CombatTests.golem(h, "hammer_arms", new BlockPos(4, 2, 12), GolemRule.Action.WAIT);
        worker.setOwnerUuid(me);
        UUID golem = g.getUUID(), stays = worker.getUUID();
        Vec3 post = worker.position();
        ServerLevel nether = server.getLevel(Level.NETHER);
        // Each time they get as long as the new place takes to load.
        h.startSequence().thenIdle(60)
                .thenExecute(() -> go(p, h.getLevel(), home.x + 3000, home.y, home.z + 1000))
                .thenWaitUntil(() -> {
                    h.assertTrue(with(server, cub, p), "the cub missed the teleport");
                    h.assertTrue(with(server, golem, p), "the golem missed the teleport");
                    h.assertTrue(with(server, buddy, p), "the golem with a follow rule missed the teleport");
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    BlockPos.betweenClosed(14, 99, 14, 26, 99, 26).forEach(q -> nether.setBlockAndUpdate(q, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()));
                    BlockPos.betweenClosed(14, 100, 14, 26, 105, 26).forEach(q -> nether.setBlockAndUpdate(q, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()));
                    go(p, nether, 20, 100, 20);
                })
                .thenWaitUntil(() -> {
                    h.assertTrue(p.level() == nether && with(server, cub, p), "the cub didn't come to the Nether: " + find(server, cub));
                    h.assertTrue(with(server, golem, p), "the golem didn't come to the Nether: " + find(server, golem));
                    h.assertTrue(with(server, buddy, p), "the golem with a follow rule didn't come to the Nether");
                    h.assertTrue(((CubEntity) find(server, cub)).getStorage().getItem(0).getCount() == 7, "the cub lost what it carried");
                })
                .thenIdle(20)
                .thenExecute(() -> go(p, h.getLevel(), home.x, home.y, home.z))
                .thenWaitUntil(() -> h.assertTrue(with(server, cub, p) && with(server, golem, p) && with(server, buddy, p), "they didn't come home"))
                .thenExecute(() -> {
                    h.assertTrue(find(server, stays) == worker && worker.distanceToSqr(post) < 9, "the worker left its post");
                    find(server, cub).discard();
                    find(server, golem).discard();
                    find(server, buddy).discard();
                    h.assertFalse(CubRegistry.get(server).has(cub), "a cub that's gone is still on the list");
                    server.getPlayerList().remove(p);
                })
                .thenSucceed();
    }

    /** A cub left in an unloaded chunk from before there was a list: the search finds it and it comes back. */
    @GameTest(template = "yard", timeoutTicks = 6000, batch = "companions2")
    public static void aLostCubIsFoundAndFetched(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        MinecraftServer server = level.getServer();
        UUID me = UUID.randomUUID();
        BlockPos far = h.absolutePos(new BlockPos(4000, 2, 4000));
        ChunkPos cp = new ChunkPos(far);
        level.setChunkForced(cp.x, cp.z, true);
        UUID[] id = new UUID[1];
        boolean[] looking = new boolean[1];
        ServerPlayer[] p = new ServerPlayer[1];
        int[] stage = new int[1];
        for (int t = 20; t < 5900; t += 20) {
            h.runAfterDelay(t, () -> {
                if (p[0] == null) {
                    try {
                        Thread.sleep(25); // tests run faster than real time, but making, saving and searching chunks don't
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }
                if (stage[0] < 2) { // the cub needs a finished chunk to stand in before that chunk can be unloaded
                    if (stage[0] == 1) {
                        level.setChunkForced(cp.x, cp.z, false);
                        stage[0] = 2;
                    } else if (level.isPositionEntityTicking(far) && level.areEntitiesLoaded(cp.toLong())) {
                        id[0] = cub(level, me, Vec3.atBottomCenterOf(far)).getUUID();
                        stage[0] = 1;
                    }
                    return;
                }
                if (p[0] == null && find(server, id[0]) == null) {
                    CubRegistry list = CubRegistry.get(server);
                    if (list.of(me).isEmpty() || !looking[0]) {
                        list.remove(id[0]); // as if it was lost before the list existed
                        looking[0] = true;
                        LostCubs.search(server, n -> {
                        });
                    } else {
                        p[0] = player(h, me, h.absoluteVec(new Vec3(8.5, 2, 8.5)));
                    }
                }
            });
        }
        h.succeedWhen(() -> {
            h.assertTrue(p[0] != null, "the search didn't find it, stage " + stage[0] + ", still loaded " + (id[0] != null && find(server, id[0]) != null));
            h.assertTrue(with(server, id[0], p[0]), "it was found but never fetched");
            h.assertFalse(level.getForcedChunks().contains(cp.toLong()), "its chunk was left loaded");
            find(server, id[0]).discard();
            server.getPlayerList().remove(p[0]);
        });
    }
}
