package com.xtrip.golemgarage.golem;

import com.xtrip.golemgarage.entity.GolemEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Golem jobs added in 0.26: fishing, beekeeping, smelting at a furnace and trading with villagers. Each finds its
 * spot within the golem's sight, walks there with {@link Mover}, and works at the golem's work speed.
 */
final class ExtraJobs {
    /** Walking: returns ARRIVED, WALKING or NO_PATH, like BehaviorGoal.approach. */
    interface Mover {
        int approach(Vec3 target, double reachSq);
    }

    static final int ARRIVED = 0, WALKING = 1, NO_PATH = 2;
    private final GolemEntity golem;
    private final Mover mover;
    private BlockPos spot;
    private int cooldown;
    private int nextScan;
    /** Spots it couldn't walk to, skipped for half a minute. */
    private final java.util.Map<BlockPos, Integer> noWay = new java.util.HashMap<>();
    @Nullable
    private AbstractVillager buyer;
    private int nextBuyer;

    ExtraJobs(GolemEntity golem, Mover mover) {
        this.golem = golem;
        this.mover = mover;
    }

    private int range() {
        if (golem.onJob() && golem.jobOrder().stationed()) {
            return Math.max(12, golem.jobOrder().reach()); // its whole area, from wherever in it it's standing
        }
        return (int) Math.max(8, Math.min(16, golem.stats().vision));
    }

    private int delay(int base, GolemJob skill) {
        return Math.max(8, Math.round(base / Math.max(0.3f, golem.stats().work) / (1f + 0.12f * golem.skill(skill))));
    }

    private boolean lucky(float perLevel, GolemJob skill) {
        return golem.getRandom().nextFloat() < perLevel * golem.skill(skill);
    }

    private SimpleContainer inv() {
        return golem.getInventory();
    }

    @Nullable
    private BlockPos find(java.util.function.Predicate<BlockPos> ok) {
        BlockPos c = golem.blockPosition();
        int r = range();
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-r, -3, -r), c.offset(r, 3, r))) {
            if (ok.test(p) && golem.inArea(Vec3.atCenterOf(p))) {
                double d = p.distSqr(c);
                if (d < bestD) {
                    bestD = d;
                    best = p.immutable();
                }
            }
        }
        return best;
    }

    /**
     * Keeps {@link #spot} pointing at the nearest good block. A full search looks at thousands of blocks, so it runs
     * every ten seconds while there's work, and every two while there's none.
     */
    private void look(java.util.function.Predicate<BlockPos> ok) {
        int now = golem.tickCount;
        if (now >= nextScan) {
            noWay.values().removeIf(t -> t <= now);
            spot = find(p -> ok.test(p) && !noWay.containsKey(p));
            nextScan = now + (spot == null ? 40 : 200);
        } else if (spot != null && !ok.test(spot)) {
            spot = null;
            nextScan = Math.min(nextScan, now + 10);
        }
    }

    private void cantReach() {
        noWay.put(spot, golem.tickCount + 600);
        spot = null;
        nextScan = golem.tickCount + 10;
    }

    /** Puts a stack in its pockets, within what it can carry; the rest drops at its feet. */
    private void pocket(ItemStack stack) {
        ItemStack rest = golem.store(stack);
        if (!rest.isEmpty()) {
            golem.spawnAtLocation(rest);
        }
    }

    // =================================================================== fishing
    /** Stands at the edge of water and pulls up a catch every so often, like a player with a rod. */
    String fish() {
        if (golem.isInventoryFull()) {
            return GolemText.of("fail.inventory_full");
        }
        var level = golem.level();
        look(p -> level.getFluidState(p).is(FluidTags.WATER) && level.getBlockState(p.above()).isAir()
                && level.getFluidState(p.below()).is(FluidTags.WATER));
        if (spot == null) {
            golem.setStatus(GolemText.of("no_water"));
            golem.getNavigation().stop();
            return null;
        }
        int a = mover.approach(Vec3.atCenterOf(spot), 9.0);
        if (a == NO_PATH) {
            cantReach();
            return GolemText.of("fail.no_path_water");
        }
        if (a == WALKING) {
            golem.setStatus(GolemText.of("to_water"));
            return null;
        }
        golem.getNavigation().stop();
        golem.getLookControl().setLookAt(Vec3.atCenterOf(spot));
        golem.setStatus(GolemText.of("fishing"));
        if (level instanceof ServerLevel sl && golem.tickCount % 15 == 0) {
            sl.sendParticles(ParticleTypes.FISHING, spot.getX() + 0.5, spot.getY() + 0.9, spot.getZ() + 0.5, 2, 0.1, 0, 0.1, 0);
        }
        if (--cooldown > 0) {
            return null;
        }
        cooldown = delay(320 + golem.getRandom().nextInt(220), GolemJob.FISH);
        if (!(level instanceof ServerLevel sl)) {
            return null;
        }
        LootParams params = new LootParams.Builder(sl).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(spot))
                .withParameter(LootContextParams.TOOL, new ItemStack(Items.FISHING_ROD)).withLuck(golem.skill(GolemJob.FISH))
                .create(LootContextParamSets.FISHING);
        // Masters don't reel in boots and sticks, and the better it gets the more often two bite at once.
        boolean master = golem.skill(GolemJob.FISH) >= JobSkill.MASTER;
        for (int n = lucky(0.1f, GolemJob.FISH) ? 2 : 1; n > 0; n--) {
            for (ItemStack st : sl.getServer().reloadableRegistries().getLootTable(master && golem.getRandom().nextInt(4) != 0
                    ? BuiltInLootTables.FISHING_FISH : master ? BuiltInLootTables.FISHING_TREASURE : BuiltInLootTables.FISHING).getRandomItems(params)) {
                pocket(st);
            }
        }
        golem.learn(GolemJob.FISH, JobSkill.CATCH);
        sl.sendParticles(ParticleTypes.SPLASH, spot.getX() + 0.5, spot.getY() + 1, spot.getZ() + 0.5, 12, 0.3, 0.1, 0.3, 0.1);
        sl.playSound(null, spot, SoundEvents.FISHING_BOBBER_SPLASH, SoundSource.NEUTRAL, 0.6f, 1f);
        golem.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        golem.onWorkDone();
        return null;
    }

    // =================================================================== beekeeping
    /** Fewer items than this in a modded hive aren't worth the walk, unless there's been nothing better to do for a while. */
    private static final int WORTH_IT = 8, BORED = 600;
    private int lastHive = -BORED;
    /** There's honey about, but it has nothing to collect it with. */
    private boolean noTools;

    private boolean beeTools() {
        return count(Items.GLASS_BOTTLE) > 0 || count(Items.SHEARS) > 0;
    }

    private void lookForHive() {
        var level = golem.level();
        boolean tools = beeTools();
        int enough = golem.tickCount - lastHive >= BORED ? 1 : WORTH_IT;
        if (golem.tickCount >= nextScan) {
            noTools = false;
        }
        look(p -> {
            BlockState s = level.getBlockState(p);
            if (s.isAir() || !Hives.is(level, p)) {
                return false;
            }
            int ready = Hives.produce(level, p);
            if (ready >= enough || tools && Hives.honey(s)) {
                return true;
            }
            noTools |= !tools && Hives.honey(s) && Storage.at(level, p) == null;
            return false;
        });
    }

    /**
     * Collects from hives: whatever modded ones have made, which takes no tools, then honey bottles if it carries empty
     * bottles, or honeycomb if it carries shears.
     */
    String keepBees() {
        var level = golem.level();
        if (golem.isInventoryFull()) {
            return GolemText.of("fail.inventory_full");
        }
        lookForHive();
        if (spot == null) {
            golem.getNavigation().stop();
            if (noTools) {
                return GolemText.of("fail.needs_bottles");
            }
            golem.setStatus(GolemText.of("no_honey"));
            return null;
        }
        int a = mover.approach(Vec3.atCenterOf(spot), 6.0);
        if (a == NO_PATH) {
            cantReach();
            return GolemText.of("fail.no_path");
        }
        if (a == WALKING) {
            golem.setStatus(GolemText.of("to_hive"));
            return null;
        }
        golem.getLookControl().setLookAt(Vec3.atCenterOf(spot));
        if (--cooldown > 0) {
            return null;
        }
        cooldown = delay(30, GolemJob.BEES);
        BlockState s = level.getBlockState(spot);
        int keeper = golem.skill(GolemJob.BEES), bottles = count(Items.GLASS_BOTTLE);
        int made = Hives.collect(level, spot, golem::store);
        boolean honey = Hives.honey(s) && beeTools();
        if (made > 0) {
            level.playSound(null, spot, SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 0.6f, 0.9f);
        } else if (!honey) {
            // No room for what's in it.
            noWay.put(spot, golem.tickCount + 100);
            spot = null;
            return GolemText.of("fail.inventory_full");
        }
        lastHive = golem.tickCount;
        if (honey && bottles > 0) {
            if (!lucky(0.15f, GolemJob.BEES)) {
                take(Items.GLASS_BOTTLE, 1);
            }
            pocket(new ItemStack(Items.HONEY_BOTTLE));
            level.playSound(null, spot, SoundEvents.BOTTLE_FILL, SoundSource.NEUTRAL, 1f, 1f);
        }
        if (honey && (bottles == 0 || keeper >= JobSkill.MASTER)) {
            pocket(new ItemStack(Items.HONEYCOMB, 3 + keeper));
            level.playSound(null, spot, SoundEvents.BEEHIVE_SHEAR, SoundSource.NEUTRAL, 1f, 1f);
        }
        golem.learn(GolemJob.BEES, honey ? JobSkill.HIVE : Math.min(JobSkill.HIVE, 2 + made / 4));
        if (honey) {
            // Golems smell of nothing: the bees stay calm.
            level.setBlock(spot, s.setValue(BeehiveBlock.HONEY_LEVEL, 0), 3);
        }
        golem.setStatus(GolemText.of("beekeeping"));
        golem.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        golem.onWorkDone();
        spot = null;
        nextScan = golem.tickCount + 10;
        return null;
    }

    // =================================================================== smelting
    /** Loads a furnace (or smoker, or blast furnace) with what it carries, feeds it fuel, and takes out results. */
    String smeltAtFurnace() {
        var level = golem.level();
        look(p -> level.getBlockEntity(p) instanceof AbstractFurnaceBlockEntity f && useful(level, f));
        if (spot == null && golem.tickCount + 40 == nextScan) {
            // Nothing for it to do at any of them: wait by the nearest one.
            spot = find(p -> level.getBlockEntity(p) instanceof AbstractFurnaceBlockEntity && !noWay.containsKey(p));
        }
        if (spot == null) {
            golem.setStatus(GolemText.of("no_furnace"));
            golem.getNavigation().stop();
            return null;
        }
        int a = mover.approach(Vec3.atCenterOf(spot), 6.0);
        if (a == NO_PATH) {
            cantReach();
            return GolemText.of("fail.no_path");
        }
        if (a == WALKING) {
            golem.setStatus(GolemText.of("to_furnace"));
            return null;
        }
        golem.getLookControl().setLookAt(Vec3.atCenterOf(spot));
        if (--cooldown > 0) {
            return null;
        }
        cooldown = delay(20, GolemJob.HAUL);
        AbstractFurnaceBlockEntity f = (AbstractFurnaceBlockEntity) level.getBlockEntity(spot);
        boolean did = false;
        // Results out.
        ItemStack result = f.getItem(2);
        if (!result.isEmpty()) {
            ItemStack rest = golem.store(result.copy());
            did = rest.getCount() < result.getCount();
            f.setItem(2, rest);
        }
        // Something to cook in.
        for (int i = 0; i < inv().getContainerSize() && !did; i++) {
            ItemStack st = inv().getItem(i);
            if (st.isEmpty() || !cookable(level, st, cooks(f))) {
                continue;
            }
            ItemStack in = f.getItem(0);
            if (in.isEmpty() || ItemStack.isSameItemSameComponents(in, st) && in.getCount() < in.getMaxStackSize()) {
                int n = in.isEmpty() ? st.getCount() : Math.min(st.getCount(), in.getMaxStackSize() - in.getCount());
                ItemStack put = st.split(n);
                if (in.isEmpty()) {
                    f.setItem(0, put);
                } else {
                    in.grow(put.getCount());
                }
                did = true;
            }
        }
        // Fuel.
        for (int i = 0; i < inv().getContainerSize() && f.getItem(1).getCount() < 8; i++) {
            ItemStack st = inv().getItem(i);
            if (!st.isEmpty() && st.getBurnTime(RecipeType.SMELTING) > 0 && !cookable(level, st, RecipeType.SMELTING)) {
                ItemStack fuel = f.getItem(1);
                if (fuel.isEmpty()) {
                    f.setItem(1, st.split(Math.min(st.getCount(), 16)));
                    did = true;
                } else if (ItemStack.isSameItemSameComponents(fuel, st)) {
                    int n = Math.min(st.getCount(), 16 - fuel.getCount());
                    if (n > 0) {
                        fuel.grow(n);
                        st.shrink(n);
                        did = true;
                    }
                }
            }
        }
        f.setChanged();
        if (did) {
            level.playSound(null, spot, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 0.6f, 1f);
            golem.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            golem.onWorkDone();
        }
        golem.setStatus(GolemText.of("smelting_at_furnace"));
        return null;
    }

    /** What this block cooks: a smoker only food, a blast furnace only ores and metal. */
    private static RecipeType<? extends net.minecraft.world.item.crafting.AbstractCookingRecipe> cooks(AbstractFurnaceBlockEntity f) {
        return f instanceof net.minecraft.world.level.block.entity.SmokerBlockEntity ? RecipeType.SMOKING
                : f instanceof net.minecraft.world.level.block.entity.BlastFurnaceBlockEntity ? RecipeType.BLASTING : RecipeType.SMELTING;
    }

    private static <T extends net.minecraft.world.item.crafting.AbstractCookingRecipe> boolean cookable(
            net.minecraft.world.level.Level level, ItemStack st, RecipeType<T> type) {
        return level.getRecipeManager().getRecipeFor(type, new SingleRecipeInput(st), level).isPresent();
    }

    /** Whether there's something to take out of this furnace, or the golem carries something it cooks. */
    private boolean useful(net.minecraft.world.level.Level level, AbstractFurnaceBlockEntity f) {
        if (!f.getItem(2).isEmpty()) {
            return true;
        }
        for (int i = 0; i < inv().getContainerSize(); i++) {
            if (!inv().getItem(i).isEmpty() && cookable(level, inv().getItem(i), cooks(f))) {
                return true;
            }
        }
        return false;
    }

    // =================================================================== trading
    /** Walks to a villager and sells it what it carries, for emeralds, as long as the villager still wants it. */
    String trade() {
        var level = golem.level();
        if (golem.tickCount >= nextBuyer || buyer != null && !buyer.isAlive()) {
            nextBuyer = golem.tickCount + 20;
            buyer = findBuyer();
        }
        AbstractVillager villager = buyer;
        if (villager == null) {
            golem.setStatus(GolemText.of("no_buyer"));
            golem.getNavigation().stop();
            return null;
        }
        int a = mover.approach(villager.position(), 6.0);
        if (a == NO_PATH) {
            return GolemText.of("fail.no_path");
        }
        if (a == WALKING) {
            golem.setStatus(GolemText.of("to_villager"));
            return null;
        }
        golem.getLookControl().setLookAt(villager);
        if (--cooldown > 0) {
            return null;
        }
        cooldown = delay(40, GolemJob.TRADE);
        MerchantOffer offer = sellable(villager);
        if (offer == null) {
            return null;
        }
        take(offer.getCostA().getItem(), offer.getCostA().getCount());
        if (!offer.getCostB().isEmpty()) {
            take(offer.getCostB().getItem(), offer.getCostB().getCount());
        }
        pocket(offer.assemble());
        if (lucky(0.08f, GolemJob.TRADE)) {
            pocket(new ItemStack(Items.EMERALD)); // talked up the price
        }
        golem.learn(GolemJob.TRADE, JobSkill.SALE);
        villager.notifyTrade(offer); // counts the use and gives the villager its experience
        if (golem.skill(GolemJob.TRADE) >= JobSkill.MASTER && golem.getRandom().nextInt(4) == 0) {
            offer.resetUses(); // and the villager is glad to take more
        }
        if (level instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, villager.getX(), villager.getEyeY() + 0.3, villager.getZ(), 5, 0.3, 0.2, 0.3, 0);
        }
        level.playSound(null, villager.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1f, 1f);
        golem.setStatus(GolemText.of("trading"));
        golem.onWorkDone();
        return null;
    }

    private List<AbstractVillager> villagers() {
        var area = golem.area();
        return golem.level().getEntitiesOfClass(AbstractVillager.class, area != null && golem.onJob() ? area : golem.getBoundingBox().inflate(range()),
                v -> v.isAlive() && !v.isBaby());
    }

    @Nullable
    private AbstractVillager findBuyer() {
        return villagers().stream().filter(v -> sellable(v) != null)
                .min(java.util.Comparator.comparingDouble(golem::distanceToSqr)).orElse(null);
    }

    boolean hasBuyer() {
        if (golem.tickCount >= nextBuyer || buyer != null && !buyer.isAlive()) {
            nextBuyer = golem.tickCount + 20;
            buyer = findBuyer();
        }
        return buyer != null;
    }

    /** Whether a villager around here pays emeralds for this. */
    private boolean wanted(ItemStack st) {
        for (AbstractVillager v : villagers()) {
            for (MerchantOffer o : v.getOffers()) {
                if (!o.isOutOfStock() && o.getResult().is(Items.EMERALD) && o.getCostA().is(st.getItem())) {
                    return true;
                }
            }
        }
        return false;
    }

    // =================================================================== supplies
    /** What a job needs in its pockets and so never puts in a chest. */
    boolean keeps(ItemStack st) {
        if (st.is(com.xtrip.golemgarage.item.ModItems.REPAIR_KIT.get())) {
            return true;
        }
        return switch (golem.jobOrder().job()) {
            case BEES -> st.is(Items.GLASS_BOTTLE) || st.is(Items.SHEARS);
            case TRADE -> !st.is(Items.EMERALD);
            default -> false;
        };
    }

    /** Stacks it carries that belong in a chest. */
    int goods() {
        int n = 0;
        for (int i = 0; i < inv().getContainerSize(); i++) {
            if (!inv().getItem(i).isEmpty() && !keeps(inv().getItem(i))) {
                n++;
            }
        }
        return n;
    }

    private boolean isSupply(ItemStack st) {
        return switch (golem.jobOrder().job()) {
            case BEES -> st.is(Items.GLASS_BOTTLE) || st.is(Items.SHEARS);
            case MEDIC -> st.is(com.xtrip.golemgarage.item.ModItems.REPAIR_KIT.get());
            case TRADE -> wanted(st);
            default -> false;
        };
    }

    private boolean stocked() {
        for (int i = 0; i < inv().getContainerSize(); i++) {
            ItemStack st = inv().getItem(i);
            if (!st.isEmpty() && golem.jobOrder().job() != GolemJob.TRADE && isSupply(st)) {
                return true;
            }
        }
        return golem.jobOrder().job() == GolemJob.TRADE && hasBuyer();
    }

    @Nullable
    private BlockPos supply;
    private int nextSupply;

    /** The chest to get supplies from: the one it was shown, or for all but traders any nearby that has some. */
    @Nullable
    BlockPos supplyChest() {
        if (golem.tickCount < nextSupply) {
            return supply;
        }
        nextSupply = golem.tickCount + 40;
        supply = null;
        if (golem.isInventoryFull() || stocked()) {
            return null;
        }
        BlockPos from = golem.getLink(com.xtrip.golemgarage.item.GolemLinkerItem.Mode.CHEST_A);
        if (from != null) {
            supply = from.distSqr(golem.blockPosition()) < 48 * 48 && hasSupply(from) ? from : null;
        } else if (golem.jobOrder().job() != GolemJob.TRADE) {
            supply = find(p -> golem.level().getBlockState(p).hasBlockEntity() && !(golem.jobOrder().job() == GolemJob.BEES && Hives.is(golem.level(), p)) && hasSupply(p));
        }
        return supply;
    }

    private boolean hasSupply(BlockPos p) {
        var h = Storage.at(golem.level(), p);
        if (h != null) {
            for (int i = 0; i < h.getSlots(); i++) {
                if (!h.getStackInSlot(i).isEmpty() && isSupply(h.getStackInSlot(i))) {
                    return true;
                }
            }
        }
        return false;
    }

    String fetchSupplies() {
        BlockPos from = supply;
        var h = from == null ? null : Storage.at(golem.level(), from);
        if (h == null) {
            nextSupply = 0;
            return null;
        }
        int a = mover.approach(Vec3.atCenterOf(from), 6.25);
        if (a != ARRIVED) {
            golem.setStatus(GolemText.of("fetching"));
            return a == NO_PATH ? GolemText.of("fail.no_path") : null;
        }
        golem.getLookControl().setLookAt(Vec3.atCenterOf(from));
        if (--cooldown > 0) {
            return null;
        }
        cooldown = delay(20, golem.jobOrder().job());
        for (int i = 0; i < h.getSlots(); i++) {
            ItemStack have = h.extractItem(i, golem.jobOrder().job() == GolemJob.TRADE ? 64 : 16, true);
            if (!have.isEmpty() && isSupply(have)) {
                int moved = have.getCount() - golem.store(have.copy()).getCount();
                if (moved > 0) {
                    h.extractItem(i, moved, false);
                    golem.onWorkDone();
                    break;
                }
            }
        }
        nextBuyer = 0;
        nextSupply = 0;
        return null;
    }

    boolean honeyReady() {
        lookForHive();
        return spot != null || noTools;
    }

    // =================================================================== repairing others
    @Nullable
    private GolemEntity patient;
    private int nextPatient;

    private boolean hurt(GolemEntity g) {
        return g.isAlive() && g != golem && !g.isBreakingDown() && java.util.Objects.equals(g.getOwnerUuid(), golem.getOwnerUuid())
                && !g.isRogue() && g.derelict() == 0 && (g.getHealth() < g.getMaxHealth() * 0.7f || g.worstCondition() < 0.5f);
    }

    /** The nearest of its owner's golems that could do with a Repair Kit. */
    @Nullable
    GolemEntity patient() {
        if (golem.tickCount >= nextPatient || patient != null && !hurt(patient)) {
            nextPatient = golem.tickCount + 20;
            var area = golem.area();
            patient = golem.level().getEntitiesOfClass(GolemEntity.class, area != null ? area : golem.getBoundingBox().inflate(16), this::hurt)
                    .stream().min(java.util.Comparator.comparingDouble(golem::distanceToSqr)).orElse(null);
        }
        return patient;
    }

    String repairGolems() {
        GolemEntity g = patient();
        if (g == null) {
            golem.setStatus(GolemText.of("good_shape"));
            return null;
        }
        if (count(com.xtrip.golemgarage.item.ModItems.REPAIR_KIT.get()) == 0) {
            golem.getNavigation().stop();
            return GolemText.of("fail.no_kit");
        }
        int a = mover.approach(g.position(), 9.0);
        if (a != ARRIVED) {
            golem.setStatus(GolemText.of("walking_to_golem", GolemText.name(g)));
            return a == NO_PATH ? GolemText.of("fail.no_path_golem") : null;
        }
        golem.getLookControl().setLookAt(g);
        if (--cooldown > 0) {
            return null;
        }
        cooldown = delay(40, GolemJob.MEDIC);
        int medic = golem.skill(GolemJob.MEDIC);
        if (!lucky(0.12f, GolemJob.MEDIC)) {
            golem.consumeRepairKit();
        }
        g.useRepairKit(1f + 0.25f * medic);
        if (medic >= JobSkill.MASTER) {
            // A master sees to everyone within reach while it's at it.
            golem.level().getEntitiesOfClass(GolemEntity.class, golem.getBoundingBox().inflate(6), o -> o != g && hurt(o)).forEach(o -> o.useRepairKit(1f));
        }
        golem.learn(GolemJob.MEDIC, JobSkill.PATCH);
        golem.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        golem.setStatus(GolemText.of("repairing", GolemText.name(g)));
        golem.onWorkDone();
        return null;
    }

    /** An offer the golem can pay for that pays out emeralds. */
    @Nullable
    private MerchantOffer sellable(AbstractVillager v) {
        for (MerchantOffer o : v.getOffers()) {
            if (o.isOutOfStock() || !o.getResult().is(Items.EMERALD)) {
                continue;
            }
            if (count(o.getCostA().getItem()) >= o.getCostA().getCount()
                    && (o.getCostB().isEmpty() || count(o.getCostB().getItem()) >= o.getCostB().getCount())) {
                return o;
            }
        }
        return null;
    }

    // =================================================================== inventory
    private int count(net.minecraft.world.item.Item item) {
        int n = 0;
        for (int i = 0; i < inv().getContainerSize(); i++) {
            if (inv().getItem(i).is(item)) {
                n += inv().getItem(i).getCount();
            }
        }
        return n;
    }

    private void take(net.minecraft.world.item.Item item, int n) {
        for (int i = 0; i < inv().getContainerSize() && n > 0; i++) {
            ItemStack st = inv().getItem(i);
            if (st.is(item)) {
                int k = Math.min(n, st.getCount());
                st.shrink(k);
                n -= k;
            }
        }
        inv().setChanged();
    }
}
