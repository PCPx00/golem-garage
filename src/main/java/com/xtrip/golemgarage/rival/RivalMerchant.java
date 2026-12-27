package com.xtrip.golemgarage.rival;

import com.xtrip.golemgarage.golem.GolemMaterials;
import com.xtrip.golemgarage.golem.PartShapes;
import com.xtrip.golemgarage.item.ModItems;
import com.xtrip.golemgarage.item.PartItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.ItemLike;
import org.jetbrains.annotations.Nullable;

/** A rival garage's stall: they buy scrap and steel, and sell what they're known for. Friends pay less. */
final class RivalMerchant implements Merchant {
    @Nullable
    private Player customer;
    private final ServerPlayer player;
    private final RivalCrew crew;
    private MerchantOffers offers = new MerchantOffers();

    RivalMerchant(ServerPlayer player, RivalCrew crew) {
        this.player = player;
        this.crew = crew;
        int rep = RivalData.get(player.getServer()).rep(player.getUUID(), crew);
        buy(ModItems.SCRAP.get(), 12, 1);
        buy(ModItems.STEEL_INGOT.get(), 4, 1);
        var better = GolemMaterials.get(crew == RivalCrew.SAINTS ? "diamond" : "steel");
        sell(rep, PartItem.create(PartShapes.get(crew.arms), better), crew == RivalCrew.SAINTS ? 26 : 14, 2);
        sell(rep, PartItem.create(PartShapes.get(crew.legs), better), crew == RivalCrew.SAINTS ? 24 : 12, 2);
        sell(rep, new ItemStack(ModItems.SPRAY_CANS.get(crew.finish).get()), 4, 4);
        sell(rep, new ItemStack(ModItems.REPAIR_KIT.get(), 2), 5, 6);
        switch (crew) {
            case VULTURES -> {
                sell(rep, new ItemStack(ModItems.RIG_RAM.get()), 12, 1);
                sell(rep, new ItemStack(com.xtrip.golemgarage.deco.DecoBlocks.RIG_HARPOON.get()), 14, 1);
            }
            case SAINTS -> {
                sell(rep, new ItemStack(ModItems.RIG_PLATING.get()), 16, 1);
                sell(rep, new ItemStack(ModItems.MODULE_CASING.get(), 2), 10, 3);
            }
            case RATS -> {
                sell(rep, new ItemStack(ModItems.TYRE.get(), 4), 4, 4);
                sell(rep, new ItemStack(com.xtrip.golemgarage.deco.DecoBlocks.RIG_SMOKE.get()), 12, 1);
            }
        }
        if (rep >= RivalData.FRIEND) {
            sell(rep, new ItemStack(com.xtrip.golemgarage.colossus.Colossus.LINK_CORE.get()), 48, 1);
        }
    }

    private void buy(ItemLike what, int n, int emeralds) {
        offers.add(new MerchantOffer(new ItemCost(what, n), new ItemStack(Items.EMERALD, emeralds), 12, 2, 0f));
    }

    private void sell(int rep, ItemStack what, int price, int stock) {
        int p = Math.max(1, Math.round(price * (1f - rep / 250f)));
        offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, Math.min(64, p)), what, stock, 4, 0f));
    }

    void open() {
        setTradingPlayer(player);
        openTradingScreen(player, crew.title(), 1);
    }

    @Override
    public void setTradingPlayer(@Nullable Player p) {
        customer = p;
    }

    @Nullable
    @Override
    public Player getTradingPlayer() {
        return customer;
    }

    @Override
    public MerchantOffers getOffers() {
        return offers;
    }

    @Override
    public void overrideOffers(MerchantOffers o) {
        offers = o;
    }

    @Override
    public void notifyTrade(MerchantOffer offer) {
        offer.increaseUses();
        RivalData.get(player.getServer()).change(player.getUUID(), crew, 1);
    }

    @Override
    public void notifyTradeUpdated(ItemStack stack) {
    }

    @Override
    public int getVillagerXp() {
        return 0;
    }

    @Override
    public void overrideXp(int xp) {
    }

    @Override
    public boolean showProgressBar() {
        return false;
    }

    @Override
    public SoundEvent getNotifyTradeSound() {
        return SoundEvents.NOTE_BLOCK_BIT.value();
    }

    @Override
    public boolean isClientSide() {
        return false;
    }
}
