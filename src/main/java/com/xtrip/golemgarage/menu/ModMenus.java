package com.xtrip.golemgarage.menu;

import com.xtrip.golemgarage.GolemGarage;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, GolemGarage.MOD_ID);

    public static final DeferredHolder<MenuType<?>, MenuType<CubMenu>> CUB =
            MENUS.register("cub", () -> IMenuTypeExtension.create(CubMenu::fromNetwork));

    public static final DeferredHolder<MenuType<?>, MenuType<ShowcaseMenu>> SHOWCASE =
            MENUS.register("garage_showcase", () -> IMenuTypeExtension.create(ShowcaseMenu::fromNetwork));

    public static final DeferredHolder<MenuType<?>, MenuType<FabricatorMenu>> FABRICATOR =
            MENUS.register("fabricator", () -> IMenuTypeExtension.create(FabricatorMenu::fromNetwork));

    public static final DeferredHolder<MenuType<?>, MenuType<RepairMenu>> REPAIR =
            MENUS.register("garage_repair", () -> IMenuTypeExtension.create(RepairMenu::fromNetwork));

    public static final DeferredHolder<MenuType<?>, MenuType<CarMenu>> CAR =
            MENUS.register("garage_car", () -> IMenuTypeExtension.create(CarMenu::fromNetwork));

    private ModMenus() {
    }
}
