package com.xtrip.golemgarage.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.math.Axis;
import com.xtrip.golemgarage.block.entity.CarLift;
import com.xtrip.golemgarage.block.entity.CarLift.Step;
import com.xtrip.golemgarage.block.entity.GarageControllerBlockEntity;
import com.xtrip.golemgarage.entity.CarEngine;
import com.xtrip.golemgarage.entity.CarWheels;
import com.xtrip.golemgarage.entity.RigEntity;
import com.xtrip.golemgarage.menu.CarMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The car lift: the rig as far as it's built on the left, its parts on the right. One click builds a piece, x takes it off. */
public class CarScreen extends WorkshopScreen<CarMenu> {
    private static final int[] PAINT_COLORS = {0xFF4A443E, 0xFF6F7A4A, 0xFFD8E4F0, 0xFFF0782A, 0xFFF2C22E, 0xFF9A5A34, 0xFFE8963C};
    private int engine = -1, wheels = -1;
    private boolean painting;

    public CarScreen(CarMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, 232);
    }

    private static Component t(String key, Object... args) {
        return Component.translatable("golemgarage.car." + key, args);
    }

    private List<Component> price(List<CarLift.Need> cost, Component head, Component... more) {
        List<Component> out = new ArrayList<>(List.of(head));
        for (CarLift.Need n : cost) {
            int have = 0;
            for (var s : menu.slots) {
                have += n.what().test(s.getItem()) ? s.getItem().getCount() : 0;
            }
            out.add(Component.literal(" " + n.count() + "x ").append(n.icon().getHoverName()).withStyle(have >= n.count() ? ChatFormatting.GREEN : ChatFormatting.GRAY));
        }
        for (Component c : more) {
            out.add(c.copy().withStyle(ChatFormatting.DARK_GRAY));
        }
        return out;
    }

    @Override
    protected void draw(GuiGraphics g, int x0, int y0, float partial) {
        garageTabs(g, x0, y0, menu.pos(), true);
        GarageControllerBlockEntity garage = menu.garage();
        if (garage == null) {
            return;
        }
        CarLift car = garage.car();
        if (!car.installed()) {
            g.fill(x0 + 8, y0 + 24, x0 + 228, y0 + 120, PANEL);
            int y = y0 + 32;
            for (var l : font.split(t(garage.roomyEnough() ? "install.help" : "too_small"), 204)) {
                g.drawString(font, l, x0 + 16, y, TEXT, false);
                y += 10;
            }
            button(g, x0 + 58, y0 + 94, 120, 18, t("install"), GOOD, false, price(CarLift.installCost(), t("install")),
                    garage.roomyEnough() ? () -> press(CarMenu.INSTALL) : null);
            return;
        }
        if (engine < 0) {
            engine = car.engine() == null ? 0 : car.engine().ordinal();
            wheels = car.wheelKind().ordinal();
        }
        // The rig.
        g.fill(x0 + 8, y0 + 24, x0 + 102, y0 + 105, 0xFF0B0E14);
        g.renderOutline(x0 + 8, y0 + 24, 94, 81, EDGE);
        model(g, car, x0 + 55, y0 + 74, partial);
        Component type = Component.translatable("item.golemgarage.rig" + (car.type().ordinal() == 0 ? "" : "_" + car.type().id()));
        boolean free = !car.hasFrame();
        if (free) {
            button(g, x0 + 10, y0 + 91, 12, 12, Component.literal("<"), ACCENT, false, null, () -> press(CarMenu.PREV));
            button(g, x0 + 88, y0 + 91, 12, 12, Component.literal(">"), ACCENT, false, null, () -> press(CarMenu.NEXT));
        }
        fit(g, type.getString(), x0 + 55, y0 + 93, free ? 62 : 88, free ? ACCENT : TEXT);

        button(g, x0 + 10, y0 + 26, 90, 12, t(painting ? "paint.back" : "paint"), ACCENT, painting, List.of(t("paint.shop")), () -> painting = !painting);

        int x = x0 + 106, w = 122, need = CarLift.wheelCount(car.type());
        if (painting) {
            paints(g, car, x, y0 + 24);
        } else {
            row(g, x, y0 + 24, w, Step.FRAME, t("frame").getString(), null, car.hasFrame(), car.hasFrame(), car, 0);
            CarEngine e = CarEngine.of(engine);
            row(g, x, y0 + 38, w, Step.ENGINE, t("engine." + e.id()).getString(), () -> engine = (engine + 1) % CarEngine.values().length,
                    car.engine() == e, car.engine() != null, car, engine);
            CarWheels k = CarWheels.of(wheels);
            String gear = need == 4 ? "wheels." : need == 2 ? "tracks." : "skirt.";
            row(g, x, y0 + 52, w, Step.WHEELS, t(gear + k.id()).getString() + (need > 1 ? " " + (k == car.wheelKind() ? car.wheels() : 0) + "/" + need : ""),
                    () -> wheels = (wheels + 1) % CarWheels.values().length, k == car.wheelKind() && car.wheels() >= need, car.wheels() > 0, car, wheels);
            row(g, x, y0 + 66, w, Step.BODY, t("body").getString(), null, car.hasBody(), car.hasBody(), car, 0);
            // Gadgets.
            int[] bits = RigEntity.upgradeBits();
            for (int i = 0; i < bits.length; i++) {
                int gx = x + i * 17 + 1, gy = y0 + 81, index = i;
                boolean on = (car.upgrades() & bits[i]) != 0, hover = over(gx, gy, 16, 16);
                ItemStack icon = new ItemStack(RigEntity.upgradeItem(bits[i]));
                g.fill(gx, gy, gx + 16, gy + 16, on ? 0xFF1F3A2C : hover ? 0xFF2E3A50 : PANEL);
                g.renderItem(icon, gx, gy);
                if (!on) {
                    g.pose().pushPose();
                    g.pose().translate(0, 0, 200);
                    g.fill(gx, gy, gx + 16, gy + 16, car.hasBody() ? 0x60171C26 : 0xB0171C26);
                    g.pose().popPose();
                }
                g.renderOutline(gx - 1, gy - 1, 18, 18, on ? GOOD : hover ? 0xFFFFFFFF : EDGE);
                if (hover) {
                    tip = List.of(icon.getHoverName(), t(on ? "gadget.off" : "gadget.on").copy().withStyle(ChatFormatting.GRAY));
                }
                hot(gx, gy, 16, 16, () -> press(CarMenu.GADGET + index));
            }
        }
        boolean done = car.complete();
        button(g, x0 + 8, y0 + 108, 72, 14, t("raise"), ACCENT, false, List.of(t("raise.tip")), free ? () -> press(CarMenu.RAISE) : null);
        button(g, x0 + 82, y0 + 108, 72, 14, t("out"), GOOD, false, List.of(t("out.tip")), done ? () -> press(CarMenu.OUT) : null);
        button(g, x0 + 156, y0 + 108, 72, 14, t("park"), ACCENT, false, List.of(t("park.tip")), done ? () -> press(CarMenu.PARK) : null);
        fit(g, t("parked").getString(), x0 + 20, y0 + 137, 30, DIM);
        if (over(x0 + 36, y0 + 125, 162, 18)) {
            tip = List.of(t("supplies.tip"));
        } else if (over(x0 + 10, y0 + 146, 20, 60)) {
            tip = List.of(t("parked.tip"));
        }
    }

    private static final int HUES = 23, SHADES = 7;

    /** The paint shop: seven ready-made jobs, and every color there is. */
    private void paints(GuiGraphics g, CarLift car, int x, int y) {
        g.fill(x, y, x + 122, y + 81, PANEL);
        for (int i = 0; i < CarLift.PAINTS.length; i++) {
            int px = x + 2 + i * 17, py = y + 2, index = i;
            boolean on = car.hasBody() && CarLift.PAINTS[i].equals(car.finish()), hover = over(px, py, 16, 11);
            g.fill(px, py, px + 16, py + 11, PAINT_COLORS[i]);
            g.renderOutline(px, py, 16, 11, on ? 0xFFFFFFFF : hover ? ACCENT : 0xFF0B0E14);
            if (hover) {
                tip = List.of(t("paint." + (CarLift.PAINTS[i].isEmpty() ? "plain" : CarLift.PAINTS[i])), t(i == 0 ? "paint.free" : "paint.tip").copy().withStyle(ChatFormatting.GRAY));
            }
            hot(px, py, 16, 11, () -> press(CarMenu.PAINT + index));
        }
        // Greys down the left, then round the color wheel; light at the top, dark at the bottom.
        for (int h = 0; h <= HUES; h++) {
            for (int k = 0; k < SHADES; k++) {
                int px = x + 1 + h * 5, py = y + 16 + k * 7, rgb = swatch(h, k);
                g.fill(px, py, px + 5, py + 7, 0xFF000000 | rgb);
                boolean on = car.hasBody() && car.finish().equals(String.format(Locale.ROOT, "#%06x", rgb)), hover = over(px, py, 5, 7);
                if (on || hover) {
                    g.pose().pushPose();
                    g.pose().translate(0, 0, 10);
                    g.renderOutline(px - 1, py - 1, 7, 9, 0xFFFFFFFF);
                    g.pose().popPose();
                }
                if (hover) {
                    tip = List.of(Component.literal("\u2588 ").withColor(rgb).append(Component.literal(String.format(Locale.ROOT, "#%06X", rgb)).withStyle(ChatFormatting.WHITE)),
                            t("paint.free").copy().withStyle(ChatFormatting.GRAY));
                }
                hot(px, py, 5, 7, () -> press(CarMenu.COLOR | rgb));
            }
        }
        line(g, t("paint.pick").getString(), x + 3, y + 70, 116, DIM);
    }

    private static int swatch(int h, int k) {
        if (h == 0) {
            int v = new int[]{238, 200, 160, 122, 86, 54, 26}[k];
            return v << 16 | v << 8 | v;
        }
        float s = new float[]{0.32f, 0.55f, 0.78f, 0.9f, 0.9f, 0.88f, 0.8f}[k], b = new float[]{0.96f, 0.95f, 0.92f, 0.78f, 0.58f, 0.4f, 0.24f}[k];
        return net.minecraft.util.Mth.hsvToRgb((h - 1f) / HUES, s, b) & 0xFFFFFF;
    }

    /** One part: its name (click it for another kind), a button to build it and one to take it off. */
    private void row(GuiGraphics g, int x, int y, int w, Step step, String name, Runnable other, boolean done, boolean some, CarLift car, int kind) {
        int bw = 34, nw = w - bw - 15;
        List<Component> tips = price(CarLift.cost(step, car.type(), CarEngine.of(kind), CarWheels.of(kind)), t("cost." + step.name().toLowerCase(Locale.ROOT)));
        if (step == Step.ENGINE) {
            tips.add(t("engine." + CarEngine.of(kind).id() + ".tip").copy().withStyle(ChatFormatting.AQUA));
        } else if (step == Step.WHEELS) {
            tips.add(t("wheels." + CarWheels.of(kind).id() + ".tip").copy().withStyle(ChatFormatting.AQUA));
        }
        boolean hover = other != null && over(x, y, nw, 13);
        g.fill(x, y, x + nw, y + 13, done ? 0xFF1F3A2C : hover ? 0xFF2E3A50 : PANEL);
        line(g, (other != null ? "\u21C4 " : "") + name, x + 3, y + 3, nw - 5, done ? GOOD : hover ? 0xFFFFFFFF : TEXT);
        if (over(x, y, nw, 13)) {
            tip = tips;
            if (other != null) {
                tips.add(t("other").copy().withStyle(ChatFormatting.DARK_GRAY));
            }
        }
        if (other != null) {
            hot(x, y, nw, 13, other);
        }
        button(g, x + nw + 1, y, bw, 13, t(done ? "fitted" : some && step != Step.WHEELS ? "swap" : step == Step.WHEELS ? "add" : "build"), done ? GOOD : ACCENT, false, tips,
                done ? null : () -> press(CarMenu.BUILD + step.ordinal() * 10 + kind));
        button(g, x + w - 13, y, 13, 13, Component.literal("x"), BAD, false, List.of(t("strip")), some ? () -> press(CarMenu.STRIP + step.ordinal()) : null);
    }

    private void model(GuiGraphics g, CarLift car, int cx, int cy, float partial) {
        if (!car.hasFrame()) {
            fit(g, t("empty").getString(), cx, cy - 16, 84, DIM);
            return;
        }
        float time = minecraft != null && minecraft.level != null ? minecraft.level.getGameTime() + partial : 0;
        var pose = g.pose();
        pose.pushPose();
        pose.translate(cx, cy, 150);
        pose.scale(26, -26, 26);
        pose.mulPose(Axis.XP.rotationDegrees(18));
        pose.mulPose(Axis.YP.rotationDegrees(-35 + time * 0.8f));
        Lighting.setupForEntityInInventory();
        GarageProps.draw(car, Minecraft.getInstance().getBlockRenderer(), time, pose, g.bufferSource(), 0xF000F0);
        g.flush();
        Lighting.setupFor3DItems();
        pose.popPose();
    }
}
