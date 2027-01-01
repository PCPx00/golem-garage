package com.xtrip.golemgarage.client;

import com.xtrip.golemgarage.block.entity.GarageControllerBlockEntity;
import com.xtrip.golemgarage.block.entity.RepairQueue;
import com.xtrip.golemgarage.golem.GolemMaterial;
import com.xtrip.golemgarage.golem.GolemMemory;
import com.xtrip.golemgarage.golem.GolemText;
import com.xtrip.golemgarage.item.GolemItem;
import com.xtrip.golemgarage.item.ModItems;
import com.xtrip.golemgarage.menu.RepairMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Repairs, like an anvil: golems on top, ingots or scrap underneath. The Garage does the rest, one golem at a time. */
public class RepairScreen extends WorkshopScreen<RepairMenu> {
    public RepairScreen(RepairMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, 226);
    }

    @Override
    protected void draw(GuiGraphics g, int x0, int y0, float partial) {
        GarageControllerBlockEntity garage = menu.garage();
        garageTabs(g, x0, y0, menu.pos(), false);
        if (garage == null) {
            return;
        }
        // The golem on the lift.
        g.fill(x0 + 8, y0 + 24, x0 + 86, y0 + 102, 0xFF0B0E14);
        g.renderOutline(x0 + 8, y0 + 24, 78, 78, EDGE);
        var golem = garage.displayGolem();
        if (golem != null) {
            GuiPreview.render(g, x0 + 10, y0 + 26, x0 + 84, y0 + 88, 22, mx, my, golem);
            float p = garage.getProgress() / (float) Math.max(1, garage.getRequired());
            g.fill(x0 + 12, y0 + 91, x0 + 82, y0 + 97, 0xFF222A38);
            g.fill(x0 + 12, y0 + 91, x0 + 12 + Math.round(70 * p), y0 + 97, GOOD);
            int left = Math.max(0, (garage.getRequired() - garage.getProgress()) / 20);
            fit(g, GolemMemory.nameOf(golem) + "  " + left / 60 + ":" + String.format("%02d", left % 60), x0 + 47, y0 + 27, 74, TEXT);
        } else {
            int ly = y0 + 46;
            for (var l : font.split(Component.translatable("golemgarage.repair.free"), 70)) {
                g.drawString(font, l, x0 + 47 - font.width(l) / 2, ly, DIM, false);
                ly += 10;
            }
        }
        // The queue, and what each one needs.
        for (int i = 0; i < RepairQueue.GOLEMS; i++) {
            int y = y0 + 26 + i * 19;
            ItemStack s = menu.getSlot(i).getItem();
            if (s.isEmpty()) {
                line(g, Component.translatable(i == 0 ? "golemgarage.repair.put_golem" : "golemgarage.repair.empty").getString(), x0 + 114, y + 5, 114, FAINT);
                continue;
            }
            int x = x0 + 113;
            var cost = GarageControllerBlockEntity.cost(GolemItem.data(s));
            for (var e : cost.entrySet()) {
                if (x > x0 + 210) {
                    break;
                }
                ItemStack icon = raw(e.getKey(), e.getValue());
                int have = count(e.getKey());
                g.renderItem(icon, x, y + 1);
                g.pose().pushPose();
                g.pose().translate(0, 0, 200);
                g.drawString(font, String.valueOf(e.getValue()), x + 11, y + 10, have >= e.getValue() ? GOOD : WARN);
                g.pose().popPose();
                if (over(x, y, 18, 18)) {
                    tip = List.of(Component.translatable("golemgarage.repair.needs", e.getValue(), icon.getHoverName()),
                            Component.translatable("golemgarage.repair.scrap", RepairQueue.SCRAP_EACH).withStyle(net.minecraft.ChatFormatting.GRAY));
                }
                x += 22;
            }
            if (cost.isEmpty()) {
                line(g, Component.translatable("golemgarage.repair.nothing").getString(), x0 + 114, y + 5, 114, GOOD);
            }
        }
        String why = garage.queue().waiting();
        if (!why.isEmpty()) {
            line(g, GolemText.show(why).getString(), x0 + 8, y0 + 106, 220, WARN);
        } else {
            line(g, Component.translatable("golemgarage.repair.hint", RepairQueue.SCRAP_EACH).getString(), x0 + 8, y0 + 106, 220, DIM);
        }
        g.renderItem(new ItemStack(ModItems.SCRAP.get()), x0 + 12, y0 + 118);
        if (over(x0 + 8, y0 + 104, 220, 30)) {
            tip = List.of(Component.translatable("golemgarage.repair.supplies.tip", RepairQueue.REACH, RepairQueue.SCRAP_EACH));
        }
    }

    private int count(GolemMaterial m) {
        int n = 0;
        for (int i = RepairQueue.GOLEMS; i < RepairQueue.GOLEMS + RepairQueue.SUPPLIES; i++) {
            ItemStack s = menu.getSlot(i).getItem();
            n += m.matches(s) ? s.getCount() : 0;
        }
        return n;
    }

    private static ItemStack raw(GolemMaterial m, int n) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getTag(m.tagKey()).flatMap(t -> t.stream().findFirst())
                .map(h -> new ItemStack(h.value())).orElse(new ItemStack(ModItems.SCRAP.get()));
    }
}
