package com.xtrip.golemgarage.story;

import com.xtrip.golemgarage.Config;
import com.xtrip.golemgarage.GolemGarage;
import com.xtrip.golemgarage.advancement.ModTriggers;
import com.xtrip.golemgarage.entity.GolemEntity;
import com.xtrip.golemgarage.golem.GolemRule;
import com.xtrip.golemgarage.golem.PartInstance;
import com.xtrip.golemgarage.item.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.List;

/**
 * The Foundry story. It opens with a golem half buried near where you first stand; wake it and it hands you a radio.
 * The radio leads through four signals, each a guarded site with a tape to play, to the Foundry and its Foreman.
 */
@EventBusSubscriber(modid = GolemGarage.MOD_ID)
public final class Story {
    /** Steps of waking the buried golem: dig it out, patch it up, power it. 0 is an ordinary golem. */
    public static final int BURIED = 1, WRECKED = 2, DEAD_CORE = 3;
    public static final int DIGS = 4, SCRAP_NEEDED = 6, DUST_NEEDED = 4;

    private Story() {
    }

    static boolean on(Level level) {
        return level.dimension() == Level.OVERWORLD && Config.get(Config.STORY::get, true)
                && !(level.getServer() instanceof net.minecraft.gametest.framework.GameTestServer);
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0 || p.isSpectator() || !on(p.level())) {
            return;
        }
        ServerLevel level = p.serverLevel();
        StoryData data = StoryData.get(level.getServer());
        StoryData.Entry e = data.of(p.getUUID());
        if (e == null) {
            if (p.tickCount > 60 && p.onGround()) {
                data.set(p.getUUID(), 0, pick(level, p.blockPosition(), 22, 34));
            }
            return;
        }
        if (e.built || e.chapter >= StoryData.DONE || horizontal(p.blockPosition(), e.site) > 72) {
            return;
        }
        build(level, data, e, p);
    }

    /** Puts the site up once its ground is loaded; if the spot is bad (water, a base, a cliff) it tries others close by. */
    private static void build(ServerLevel level, StoryData data, StoryData.Entry e, ServerPlayer p) {
        int r = Sites.radius(e.chapter);
        if (!level.hasChunksAt(e.site.offset(-r - 2, 0, -r - 2), e.site.offset(r + 2, 0, r + 2))) {
            return;
        }
        BlockPos at = Sites.ground(level, e.site, r, e.tries > 24);
        if (at == null || e.chapter == 0 && horizontal(at, p.blockPosition()) < 10) {
            e.tries++;
            double a = level.random.nextDouble() * Math.PI * 2, d = 10 + e.tries;
            e.site = e.site.offset((int) (Math.cos(a) * d), 0, (int) (Math.sin(a) * d));
            data.setDirty();
            return;
        }
        e.site = at;
        e.built = true;
        data.setDirty();
        Sites.build(level, at, e.chapter, level.random);
        if (e.chapter == 0) {
            p.sendSystemMessage(Component.translatable("golemgarage.story.smoke", heading(p.blockPosition(), at)).withStyle(ChatFormatting.GOLD));
        } else {
            title(p, Component.translatable("golemgarage.story.site." + e.chapter).withStyle(ChatFormatting.GOLD),
                    Component.translatable("golemgarage.story.chapter", e.chapter).withStyle(ChatFormatting.GRAY));
        }
    }

    /** A spot between near and far blocks away, on land if there is any. */
    static BlockPos pick(ServerLevel level, BlockPos from, int near, int far) {
        BlockPos best = null;
        for (int i = 0; i < 24; i++) {
            double a = level.random.nextDouble() * Math.PI * 2, d = near + level.random.nextDouble() * (far - near);
            BlockPos p = from.offset((int) (Math.cos(a) * d), 0, (int) (Math.sin(a) * d));
            var biome = level.getUncachedNoiseBiome(p.getX() >> 2, 16, p.getZ() >> 2);
            if (best == null) {
                best = p;
            }
            if (!biome.is(BiomeTags.IS_OCEAN) && !biome.is(BiomeTags.IS_RIVER) && level.getWorldBorder().isWithinBounds(p)) {
                return p;
            }
        }
        return best;
    }

    static double horizontal(BlockPos a, BlockPos b) {
        double dx = a.getX() - b.getX(), dz = a.getZ() - b.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    static Component heading(BlockPos from, BlockPos to) {
        return com.xtrip.golemgarage.world.Raids.dir(from, to);
    }

    static void title(ServerPlayer p, Component title, Component subtitle) {
        p.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
        p.connection.send(new ClientboundSetTitleTextPacket(title));
    }

    // =================================================================== the buried golem
    /** A player works on the buried golem: dig, patch with scrap, then feed its core. */
    public static void tinker(GolemEntity g, Player player, ItemStack held) {
        if (!(g.level() instanceof ServerLevel sl)) {
            return;
        }
        int stage = g.derelict();
        switch (stage) {
            case BURIED -> {
                int dug = g.getPersistentData().getInt("GGDug") + (held.is(ItemTags.SHOVELS) ? 2 : 1);
                g.getPersistentData().putInt("GGDug", dug);
                sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COARSE_DIRT.defaultBlockState()),
                        g.getX(), g.getY() + 0.8, g.getZ(), 30, 0.7, 0.3, 0.7, 0.1);
                g.playSound(SoundEvents.SHOVEL_FLATTEN, 1f, 0.7f);
                if (dug >= DIGS) {
                    g.setDerelict(WRECKED);
                    tell(player, "golemgarage.story.dug", SCRAP_NEEDED);
                    ModTriggers.award(player, "story_dig");
                } else {
                    player.displayClientMessage(Component.translatable("golemgarage.story.digging", DIGS - dug), true);
                }
            }
            case WRECKED -> {
                if (!pay(player, held, held.is(ModItems.SCRAP.get()), SCRAP_NEEDED)) {
                    tell(player, "golemgarage.story.needs_scrap", SCRAP_NEEDED);
                    return;
                }
                g.playSound(SoundEvents.ANVIL_USE, 0.8f, 1.1f);
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, g.getX(), g.getY() + 1.4, g.getZ(), 30, 0.5, 0.6, 0.5, 0.2);
                g.setDerelict(DEAD_CORE);
                tell(player, "golemgarage.story.patched", DUST_NEEDED);
            }
            case DEAD_CORE -> {
                if (!pay(player, held, held.is(Items.REDSTONE), DUST_NEEDED)) {
                    tell(player, "golemgarage.story.needs_dust", DUST_NEEDED);
                    return;
                }
                wake(sl, g, player);
            }
            default -> {
            }
        }
    }

    private static boolean pay(Player player, ItemStack held, boolean right, int n) {
        if (!right || held.getCount() < n && !player.getAbilities().instabuild) {
            return false;
        }
        held.consume(n, player);
        return true;
    }

    private static void tell(Player player, String key, Object... args) {
        player.displayClientMessage(Component.translatable(key, args).withStyle(ChatFormatting.YELLOW), false);
    }

    private static void wake(ServerLevel sl, GolemEntity g, Player player) {
        g.setDerelict(0);
        for (PartInstance p : g.getEquipped().values()) {
            p.repair(p.maxDurability() * 6 / 10);
        }
        g.setOwnerUuid(player.getUUID());
        g.setJobOrder(com.xtrip.golemgarage.golem.JobOrder.DEFAULT);
        g.setCustomName(Component.translatable("golemgarage.story.rusty"));
        g.refresh();
        g.addPower(g.getMaxPower());
        g.setHealth(g.getMaxHealth());
        g.memory().begin(g);
        g.memory().note(g, "woken", player.getGameProfile().getName());
        g.addXp(40, false);
        g.setDeltaMovement(0, 0.35, 0);
        sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, g.getX(), g.getY() + 1.5, g.getZ(), 60, 0.6, 0.9, 0.6, 0.3);
        g.playSound(com.xtrip.golemgarage.ModSounds.GARAGE_START.get(), 1f, 1f);
        g.playSound(com.xtrip.golemgarage.ModSounds.GARAGE_DONE.get(), 1f, 1.2f);
        ItemStack radio = new ItemStack(StoryContent.FIELD_RADIO.get());
        if (!player.getInventory().add(radio)) {
            g.spawnAtLocation(radio);
        }
        tell(player, "golemgarage.story.awake");
        ModTriggers.award(player, "story_wake");
        if (player instanceof ServerPlayer p) {
            title(p, Component.translatable("golemgarage.story.awake.title").withStyle(ChatFormatting.GOLD),
                    Component.translatable("golemgarage.story.awake.sub").withStyle(ChatFormatting.GRAY));
            StoryData data = StoryData.get(sl.getServer());
            StoryData.Entry e = data.of(p.getUUID());
            if (e == null || e.chapter == 0) {
                advance(sl, p, 1);
            }
        }
    }

    // =================================================================== signals
    static void advance(ServerLevel level, ServerPlayer p, int chapter) {
        BlockPos from = p.blockPosition();
        StoryData.get(level.getServer()).set(p.getUUID(), chapter,
                chapter >= StoryData.DONE ? from : pick(level, from, 130 + chapter * 35, 190 + chapter * 45));
    }

    /** Shows the signal in the action bar: bars, direction and distance, with a beep that quickens as you close in. */
    static void signal(ServerPlayer p) {
        if (!on(p.level())) {
            p.displayClientMessage(Component.translatable("golemgarage.story.radio.static").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        StoryData.Entry e = StoryData.get(p.getServer()).of(p.getUUID());
        if (e == null || e.chapter >= StoryData.DONE) {
            p.displayClientMessage(Component.translatable("golemgarage.story.radio.quiet").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        int d = (int) horizontal(p.blockPosition(), e.site);
        int bars = d < 16 ? 5 : d < 60 ? 4 : d < 140 ? 3 : d < 260 ? 2 : 1;
        p.displayClientMessage(Component.literal("|".repeat(bars)).withStyle(ChatFormatting.GREEN)
                .append(Component.literal("|".repeat(5 - bars)).withStyle(ChatFormatting.DARK_GRAY)).append(" ")
                .append(d < 12 ? Component.translatable("golemgarage.story.radio.here").withStyle(ChatFormatting.GOLD)
                        : Component.translatable("golemgarage.story.radio.signal", heading(p.blockPosition(), e.site), d)
                        .withStyle(ChatFormatting.GOLD)), true);
        int every = bars >= 5 ? 10 : bars == 4 ? 20 : bars == 3 ? 40 : 80;
        if (p.tickCount % every == 0) {
            p.playNotifySound(SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS, 0.35f, 0.8f + bars * 0.2f);
        }
    }

    static void briefing(ServerPlayer p) {
        StoryData.Entry e = StoryData.get(p.getServer()).of(p.getUUID());
        int c = e == null ? 0 : e.chapter;
        p.sendSystemMessage(Component.translatable("golemgarage.story.goal." + c).withStyle(ChatFormatting.YELLOW));
        p.playNotifySound(SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS, 0.5f, 0.7f);
    }

    /** Plays a black box. Raiders nearby jam it; otherwise you get its tape, and the next signal if this was yours. */
    static void play(ServerLevel level, ServerPlayer p, BlockPos pos, int chapter) {
        int guards = level.getEntitiesOfClass(GolemEntity.class, new AABB(pos).inflate(20), GolemEntity::isRogue).size();
        if (guards > 0) {
            p.displayClientMessage(Component.translatable("golemgarage.story.jammed", guards).withStyle(ChatFormatting.RED), true);
            return;
        }
        level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 1f, 0.6f);
        boolean had = false;
        for (ServerPlayer q : level.players()) {
            StoryData.Entry e = StoryData.get(level.getServer()).of(q.getUUID());
            if (q.distanceToSqr(Vec3.atCenterOf(pos)) < 48 * 48 && e != null && e.chapter == chapter) {
                finish(level, q, chapter);
                had |= q == p;
            }
        }
        if (!had) {
            give(p, tape(chapter));
        }
    }

    /** Ends a chapter for a player: the tape, the advancement and the next signal. */
    static void finish(ServerLevel level, ServerPlayer q, int chapter) {
        give(q, tape(chapter));
        q.sendSystemMessage(Component.translatable("golemgarage.story.tape." + chapter + ".1").withStyle(ChatFormatting.ITALIC, ChatFormatting.AQUA));
        ModTriggers.award(q, "story_" + chapter);
        advance(level, q, chapter + 1);
        q.sendSystemMessage(Component.translatable("golemgarage.story.goal." + (chapter + 1)).withStyle(ChatFormatting.YELLOW));
        q.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.7f, 1f);
    }

    private static void give(ServerPlayer p, ItemStack stack) {
        if (!p.getInventory().add(stack)) {
            p.drop(stack, false);
        }
    }

    static ItemStack tape(int chapter) {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        List<Filterable<Component>> pages = List.of(
                Filterable.passThrough(Component.translatable("golemgarage.story.tape." + chapter + ".1")),
                Filterable.passThrough(Component.translatable("golemgarage.story.tape." + chapter + ".2")));
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(
                Filterable.passThrough("Tape " + chapter), "Mara", 0, pages, true));
        book.set(DataComponents.ITEM_NAME, Component.translatable("golemgarage.story.tape", chapter));
        return book;
    }

    /** The Foreman is down: everyone who came along finishes the story. */
    static void foremanDown(ServerLevel level, GolemEntity boss) {
        for (ServerPlayer q : level.players()) {
            if (q.distanceToSqr(boss) > 64 * 64) {
                continue;
            }
            ModTriggers.award(q, "foreman");
            StoryData.Entry e = StoryData.get(level.getServer()).of(q.getUUID());
            if (e != null && e.chapter == 5) {
                finish(level, q, 5);
            }
            title(q, Component.translatable("golemgarage.story.end.title").withStyle(ChatFormatting.GOLD),
                    Component.translatable("golemgarage.story.end.sub").withStyle(ChatFormatting.GRAY));
        }
    }

    /** /gg story: skip to a chapter (its site is picked near you) or start over. */
    public static int jump(ServerPlayer p, int chapter) {
        ServerLevel level = p.serverLevel();
        StoryData.get(level.getServer()).set(p.getUUID(), chapter, chapter >= StoryData.DONE ? p.blockPosition()
                : pick(level, p.blockPosition(), 30, 45));
        briefing(p);
        return 1;
    }
}
