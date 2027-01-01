package com.xtrip.golemgarage.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;

import java.util.ArrayList;
import java.util.List;

/** The look the workshop screens share: dark panels, flat buttons, slots, and tooltips gathered while drawing. */
abstract class WorkshopScreen<T extends AbstractContainerMenu> extends AbstractContainerScreen<T> {
    static final int BG = 0xFF171C26, PANEL = 0xFF222A38, EDGE = 0xFF3A4458, TEXT = 0xFFE8ECF2, DIM = 0xFF8C96A8, FAINT = 0xFF5E6676,
            ACCENT = 0xFF6FD3FF, GOOD = 0xFF59E07A, WARN = 0xFFFFB45E, BAD = 0xFFFF6B6B;

    private record Hot(int x, int y, int w, int h, Runnable run) {
    }

    private final List<Hot> hots = new ArrayList<>();
    protected List<Component> tip;
    protected int mx, my;

    protected WorkshopScreen(T menu, Inventory inv, Component title, int height) {
        super(menu, inv, title);
        imageWidth = 236;
        imageHeight = height;
    }

    protected abstract void draw(GuiGraphics g, int x0, int y0, float partial);

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
        hots.clear();
        tip = null;
        mx = mouseX;
        my = mouseY;
        int x0 = leftPos, y0 = topPos;
        g.fill(x0, y0, x0 + imageWidth, y0 + imageHeight, BG);
        g.renderOutline(x0, y0, imageWidth, imageHeight, EDGE);
        g.fill(x0 + 1, y0 + 1, x0 + imageWidth - 1, y0 + 2, 0xFF4F6AA0);
        g.drawString(font, title, x0 + 8, y0 + 8, TEXT, false);
        draw(g, x0, y0, partial);
        for (Slot s : menu.slots) {
            int x = x0 + s.x - 1, y = y0 + s.y - 1;
            g.fill(x, y, x + 18, y + 18, 0xFF0B0E14);
            g.renderOutline(x, y, 18, 18, 0xFF4A566E);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        if (hoveredSlot != null && hoveredSlot.hasItem()) {
            renderTooltip(g, mouseX, mouseY);
        } else if (tip != null && menu.getCarried().isEmpty()) {
            List<net.minecraft.util.FormattedCharSequence> lines = new ArrayList<>();
            tip.forEach(c -> lines.addAll(font.split(c, 190)));
            g.renderTooltip(font, lines, mouseX, mouseY);
        }
    }

    protected boolean over(int x, int y, int w, int h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    protected void button(GuiGraphics g, int x, int y, int w, int h, Component text, int color, boolean on, List<Component> tips, Runnable run) {
        boolean hover = run != null && over(x, y, w, h);
        int c = run == null ? FAINT : hover ? 0xFFFFFFFF : color;
        g.fill(x, y, x + w, y + h, on ? 0xFF1F3A2C : hover ? 0xFF2E3A50 : PANEL);
        g.renderOutline(x, y, w, h, run == null ? EDGE : on ? GOOD : hover ? 0xFFFFFFFF : color);
        fit(g, text.getString(), x + w / 2, y + (h - 8) / 2 + (h < 15 ? 1 : 0), w - 4, c);
        if (over(x, y, w, h) && tips != null) {
            tip = tips;
        }
        if (run != null) {
            hots.add(new Hot(x, y, w, h, run));
        }
    }

    protected void hot(int x, int y, int w, int h, Runnable run) {
        hots.add(new Hot(x, y, w, h, run));
    }

    /** Text centred on cx, squeezed if there's no room. */
    protected void fit(GuiGraphics g, String s, int cx, int y, int room, int color) {
        int w = font.width(s);
        float k = Math.min(1f, (float) room / Math.max(1, w));
        g.pose().pushPose();
        g.pose().translate(cx - w * k / 2f, y + (8 - 8 * k) / 2f, 0);
        g.pose().scale(k, k, 1f);
        g.drawString(font, s, 0, 0, color, false);
        g.pose().popPose();
    }

    protected void line(GuiGraphics g, String s, int x, int y, int room, int color) {
        // Shrinks a little before it cuts anything off.
        float k = Math.max(0.7f, Math.min(1f, (float) room / Math.max(1, font.width(s))));
        g.pose().pushPose();
        g.pose().translate(x, y + (8 - 8 * k) / 2f, 0);
        g.pose().scale(k, k, 1f);
        int cut = (int) (room / k) + 1;
        g.drawString(font, font.width(s) <= cut ? s : font.plainSubstrByWidth(s, cut - 6) + "...", 0, 0, color, false);
        g.pose().popPose();
    }

    /** Tells the server's copy of this menu that a button was clicked. */
    protected void press(int button) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
        }
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button == 0) {
            for (Hot h : List.copyOf(hots)) {
                if (x >= h.x && y >= h.y && x < h.x + h.w && y < h.y + h.h) {
                    Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
                    h.run.run();
                    return true;
                }
            }
        }
        return super.mouseClicked(x, y, button);
    }

    /** Repairs, Cars and Garage, along the top right. */
    protected void garageTabs(GuiGraphics g, int x0, int y0, net.minecraft.core.BlockPos pos, boolean cars) {
        int w = 46, x = x0 + imageWidth - 8 - w * 3 - 4;
        button(g, x, y0 + 5, w, 14, Component.translatable("golemgarage.tab.repairs"), DIM, !cars, null, cars ? () -> go(pos, com.xtrip.golemgarage.network.GaragePlanPayload.REPAIRS) : () -> {
        });
        button(g, x + w + 2, y0 + 5, w, 14, Component.translatable("golemgarage.tab.cars"), DIM, cars, null, cars ? () -> {
        } : () -> go(pos, com.xtrip.golemgarage.network.GaragePlanPayload.CARS));
        button(g, x + 2 * (w + 2), y0 + 5, w, 14, Component.translatable("golemgarage.tab.garage"), DIM, false, null, () -> {
            onClose();
            ClientHooks.openGaragePlanner(pos);
        });
    }

    static void go(net.minecraft.core.BlockPos pos, int page) {
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(new com.xtrip.golemgarage.network.GaragePlanPayload(pos, page, 5, 5, 4, false, 0));
    }
}
