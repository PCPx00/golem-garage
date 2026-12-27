package com.xtrip.golemgarage.colossus;

import com.xtrip.golemgarage.entity.ModEntities;
import com.xtrip.golemgarage.item.ModItems;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/** Registration for the Colossus and the Link Core that makes one. */
public final class Colossus {
    public static final DeferredHolder<EntityType<?>, EntityType<ColossusEntity>> ENTITY = ModEntities.ENTITIES.register("colossus",
            () -> EntityType.Builder.of(ColossusEntity::new, MobCategory.MISC).sized(3.0f, 7.0f).clientTrackingRange(12).fireImmune().build("colossus"));
    public static final DeferredItem<LinkCoreItem> LINK_CORE = ModItems.addExtra(ModItems.ITEMS.registerItem("link_core", LinkCoreItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant()));

    private Colossus() {
    }

    public static void init(IEventBus bus) {
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(ENTITY.get(), ColossusEntity.createAttributes().build()));
    }
}
