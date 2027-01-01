package com.xtrip.golemgarage.client;

import com.xtrip.golemgarage.block.entity.FabricatorBlockEntity;
import com.xtrip.golemgarage.golem.GolemMaterial;
import com.xtrip.golemgarage.golem.GolemMaterials;
import com.xtrip.golemgarage.golem.PartShape;
import com.xtrip.golemgarage.golem.PartShapes;
import com.xtrip.golemgarage.golem.PartSlot;
import com.xtrip.golemgarage.item.PartItem;
import com.xtrip.golemgarage.menu.FabricatorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** The Parts Fabricator: every part on the left, the one you're making on the right, material in and parts out below. */
public class FabricatorScreen extends WorkshopScreen<FabricatorMenu> {
    private int amount = 1;

    public FabricatorScreen(FabricatorMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, 226);
    }

    /** Material lying in the slots or in your inventory, by its place in the list. */
    private int stock(GolemMaterial m) {
        int n = 0;
        for (var s : menu.slots) {
            n += m.matches(s.getItem()) ? s.getItem().getCount() : 0;
        }
        return n;
    }

    @Override
    protected void draw(GuiGraphics g, int x0, int y0, float partial) {
        FabricatorBlockEntity fab = menu.fab();
        if (fab == null) {
            return;
        }
        GolemMaterial mat = fab.material();
        GolemMaterial look = mat == null ? GolemMaterials.IRON : mat;
        int y = y0 + 20;
        for (PartSlot slot : PartSlot.values()) {
            List<PartShape> shapes = PartShapes.forSlot(slot);
            for (int i = 0; i < shapes.size(); i++) {
                PartShape s = shapes.get(i);
                int index = PartShapes.ALL.indexOf(s), x = x0 + 8 + i * 18;
                boolean on = index == fab.shapeIndex(), hover = over(x, y, 17, 17);
                g.fill(x, y, x + 17, y + 17, on ? 0xFF1F3A2C : hover ? 0xFF2E3A50 : PANEL);
                g.renderOutline(x, y, 17, 17, on ? GOOD : hover ? 0xFFFFFFFF : EDGE);
                ItemStack icon = PartItem.create(s, look);
                g.renderItem(icon, x, y);
                if (hover) {
                    List<Component> t = new ArrayList<>(Screen.getTooltipFromItem(minecraft, icon));
                    t.add(Component.translatable("golemgarage.fab.cost", FabricatorBlockEntity.cost(slot)).withStyle(net.minecraft.ChatFormatting.GOLD));
                    tip = t;
                }
                hot(x, y, 17, 17, () -> press(FabricatorMenu.SHAPE + index));
            }
            y += 18;
        }
        // The chosen part.
        int px = x0 + 122, pw = 106, each = FabricatorBlockEntity.cost(fab.shape().slot());
        ItemStack made = PartItem.create(fab.shape(), look);
        g.fill(px, y0 + 22, px + pw, y0 + 46, PANEL);
        g.pose().pushPose();
        g.pose().translate(px + 2, y0 + 23, 0);
        g.pose().scale(1.35f, 1.35f, 1f);
        g.renderItem(made, 0, 0);
        g.pose().popPose();
        int ly = y0 + 25;
        for (var l : font.split(made.getHoverName(), pw - 30).stream().limit(2).toList()) {
            g.drawString(font, l, px + 27, ly, TEXT, false);
            ly += 9;
        }
        // Material: the arrows go through what you have.
        List<Integer> have = new ArrayList<>();
        for (int i = 0; i < GolemMaterials.CRAFTABLE.size(); i++) {
            GolemMaterial m = GolemMaterials.CRAFTABLE.get(i);
            if (m == mat || !m.isBlocked() && stock(m) > 0) {
                have.add(i);
            }
        }
        int at = mat == null ? -1 : have.indexOf(GolemMaterials.CRAFTABLE.indexOf(mat)), my0 = y0 + 50;
        List<Component> mt = List.of(Component.translatable("golemgarage.fab.material.tip"));
        Runnable prev = have.size() < 2 && at >= 0 || have.isEmpty() ? null : () -> press(FabricatorMenu.MATERIAL + 1 + have.get(Math.floorMod(at - 1, have.size())));
        Runnable next = prev == null ? null : () -> press(FabricatorMenu.MATERIAL + 1 + have.get(Math.floorMod(at + 1, have.size())));
        button(g, px, my0, 12, 16, Component.literal("<"), ACCENT, false, mt, prev);
        button(g, px + pw - 12, my0, 12, 16, Component.literal(">"), ACCENT, false, mt, next);
        g.fill(px + 13, my0, px + pw - 13, my0 + 16, 0xFF0B0E14);
        if (mat == null) {
            fit(g, Component.translatable("golemgarage.fab.no_material").getString(), px + pw / 2, my0 + 4, pw - 30, WARN);
        } else {
            ItemStack raw = raw(mat);
            g.renderItem(raw, px + 14, my0);
            fit(g, raw.getHoverName().getString(), px + 31 + (pw - 45) / 2, my0 + 4, pw - 47, TEXT);
        }
        // How many.
        int ay = y0 + 69, stock = mat == null ? 0 : stock(mat), can = stock / each;
        List<Component> at2 = List.of(Component.translatable("golemgarage.fab.amount.tip"));
        int step = hasShiftDown() ? 10 : 1;
        button(g, px, ay, 14, 14, Component.literal("-"), ACCENT, false, at2, () -> amount = Math.max(1, amount - step));
        button(g, px + 40, ay, 14, 14, Component.literal("+"), ACCENT, false, at2, () -> amount = Math.min(64, amount == 1 && step == 10 ? 10 : amount + step));
        fit(g, "x" + amount, px + 27, ay + 4, 24, TEXT);
        g.drawString(font, Component.translatable("golemgarage.fab.uses", stock, each * amount), px + 58, ay + 4, can >= amount ? GOOD : can > 0 ? WARN : BAD, false);
        int by = y0 + 87;
        boolean busy = fab.left() != 0;
        if (busy) {
            button(g, px, by, pw, 18, Component.translatable("golemgarage.fab.stop"), BAD, false, null, () -> press(FabricatorMenu.STOP));
        } else {
            button(g, px, by, 62, 18, Component.translatable("golemgarage.fab.make"), GOOD, false, List.of(Component.translatable("golemgarage.fab.make.tip")),
                    can < 1 ? null : () -> press(FabricatorMenu.MAKE + amount));
            button(g, px + 64, by, pw - 64, 18, Component.translatable("golemgarage.fab.nonstop"), DIM, false, List.of(Component.translatable("golemgarage.fab.nonstop.tip")),
                    () -> press(FabricatorMenu.NONSTOP));
        }
        // Material in, progress, parts out.
        float p = fab.progress(partial);
        g.fill(x0 + 68, y0 + 122, x0 + 112, y0 + 128, 0xFF0B0E14);
        g.fill(x0 + 68, y0 + 122, x0 + 68 + Math.round(44 * p), y0 + 128, GOOD);
        String status = fab.left() > 0 ? Component.translatable("golemgarage.fab.left", fab.left()).getString()
                : fab.left() < 0 ? Component.translatable("golemgarage.fab.nonstop").getString() : "";
        fit(g, status, x0 + 90, y0 + 130, 46, DIM);
        if (over(x0 + 9, y0 + 116, 54, 18)) {
            tip = List.of(Component.translatable("golemgarage.fab.slots.tip"));
        }
    }

    private static ItemStack raw(GolemMaterial m) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getTag(m.tagKey()).flatMap(t -> t.stream().findFirst())
                .map(h -> new ItemStack(h.value())).orElse(ItemStack.EMPTY);
    }
}
