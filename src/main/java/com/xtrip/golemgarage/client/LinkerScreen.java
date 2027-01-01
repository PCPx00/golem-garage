package com.xtrip.golemgarage.client;

import com.xtrip.golemgarage.entity.GolemEntity;
import com.xtrip.golemgarage.golem.GolemMemory;
import com.xtrip.golemgarage.item.GolemLinkerItem;
import com.xtrip.golemgarage.item.GolemLinkerItem.Mode;
import com.xtrip.golemgarage.network.GolemActionPayload;
import com.xtrip.golemgarage.network.LinkerPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The Golem Linker's screen, set in the face of a handheld controller: your golems nearby on the left, what the chosen
 * one is linked to on the right, each link with its own clear button, and the kinds of link to mark along the bottom.
 */
public class LinkerScreen extends Screen {
    private static final int W = 340, H = 206, ROWS = 7, ROW = 17;
    private static final int SHELL = 0xFF2B3140, SHELL_HI = 0xFF465068, SHELL_LO = 0xFF161A24, GLASS = 0xFF0C1216, LINE = 0xFF1E3A40, TEXT = 0xFFD8F4F0, DIM = 0xFF6E9A98,
            ON = 0xFF7CF0D8, BAD = 0xFFFF7A6B;

    private record Hot(int x, int y, int w, int h, Runnable run) {
    }

    private final InteractionHand hand;
    private final List<Hot> hots = new ArrayList<>();
    private List<GolemEntity> golems = List.of();
    private GolemEntity picked;
    private int scroll, mx, my;
    private Component tip;

    public LinkerScreen(InteractionHand hand) {
        super(Component.translatable("item.golemgarage.golem_linker"));
        this.hand = hand;
    }

    private ItemStack linker() {
        return Minecraft.getInstance().player == null ? ItemStack.EMPTY : Minecraft.getInstance().player.getItemInHand(hand);
    }

    @Override
    protected void init() {
        look();
        // Start on the golem you're facing, or the nearest.
        var p = Minecraft.getInstance().player;
        if (picked == null && p != null) {
            Vec3 eye = p.getEyePosition(), dir = p.getViewVector(1f);
            picked = golems.stream().min(Comparator.comparingDouble(g -> {
                Vec3 to = g.position().add(0, 1, 0).subtract(eye);
                return to.length() * (1.3 - to.normalize().dot(dir));
            })).orElse(null);
            scroll = Math.max(0, Math.min(golems.indexOf(picked) - 2, golems.size() - ROWS));
        }
    }

    private void look() {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        golems = mc.level.getEntitiesOfClass(GolemEntity.class, mc.player.getBoundingBox().inflate(60), g -> g.isAlive() && !g.isRogue() && g.derelict() == 0
                && mc.player.getUUID().equals(g.getOwnerUuid())).stream().sorted(Comparator.comparingDouble(mc.player::distanceToSqr)).toList();
        if (picked != null && !golems.contains(picked)) {
            picked = null;
        }
    }

    @Override
    public void tick() {
        if (!(linker().getItem() instanceof GolemLinkerItem)) {
            onClose();
            return;
        }
        if (minecraft != null && minecraft.level != null && minecraft.level.getGameTime() % 10 == 0) {
            look();
        }
    }

    // =================================================================== drawing
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.renderBackground(g, mouseX, mouseY, partial);
        hots.clear();
        tip = null;
        mx = mouseX;
        my = mouseY;
        int x0 = (width - W) / 2, y0 = (height - H) / 2;
        shell(g, x0, y0);
        int gx = x0 + 42, gy = y0 + 12, gw = W - 84;
        g.fill(gx - 2, gy - 2, gx + gw + 2, gy + 154, SHELL_LO);
        g.fill(gx, gy, gx + gw, gy + 152, GLASS);
        for (int y = gy + 1; y < gy + 152; y += 3) {
            g.fill(gx, y, gx + gw, y + 1, 0x10FFFFFF);
        }
        list(g, gx + 4, gy + 4);
        links(g, gx + 106, gy + 4, gw - 110);
        modes(g, x0, y0);
    }

    /** The controller: a body with two grips, a stick and a cross of buttons either side of the screen, and an antenna. */
    private void shell(GuiGraphics g, int x, int y) {
        g.fill(x + W - 62, y - 16, x + W - 58, y + 2, SHELL_HI);
        long t = minecraft == null || minecraft.level == null ? 0 : minecraft.level.getGameTime();
        g.fill(x + W - 64, y - 21, x + W - 56, y - 15, t % 20 < 10 ? 0xFFFF5A4A : 0xFF7A2A26);
        for (int i = 0; i < 2; i++) {
            int gx = i == 0 ? x : x + W - 44;
            g.fill(gx, y + 20, gx + 44, y + H + 6, SHELL_LO);
            g.fill(gx + 2, y + 22, gx + 42, y + H + 4, SHELL);
        }
        g.fill(x + 6, y, x + W - 6, y + H - 6, SHELL_LO);
        g.fill(x + 8, y + 2, x + W - 8, y + H - 8, SHELL);
        g.fill(x + 8, y + 2, x + W - 8, y + 4, SHELL_HI);
        // Left stick, right buttons.
        g.fill(x + 13, y + 40, x + 35, y + 62, SHELL_LO);
        g.fill(x + 17, y + 44, x + 31, y + 58, 0xFF0B0D12);
        g.fill(x + 19, y + 45, x + 29, y + 54, SHELL_HI);
        g.fill(x + 20, y + 90, x + 28, y + 114, SHELL_LO);
        g.fill(x + 12, y + 98, x + 36, y + 106, SHELL_LO);
        int[][] b = {{-15, 46, 0xFFFF6A5A}, {-25, 56, 0xFF6AA8FF}, {-15, 66, 0xFF6AE08A}, {-5, 56, 0xFFFFD35A}};
        for (int[] p : b) {
            g.fill(x + W - 12 + p[0], y + p[1], x + W - 4 + p[0], y + p[1] + 8, p[2]);
            g.fill(x + W - 12 + p[0], y + p[1] + 6, x + W - 4 + p[0], y + p[1] + 8, 0x60000000);
        }
        for (int i = 0; i < 4; i++) {
            g.fill(x + W - 34, y + 92 + i * 5, x + W - 14, y + 94 + i * 5, SHELL_LO);
        }
    }

    private void list(GuiGraphics g, int x, int y) {
        g.drawString(font, I18n.get("golemgarage.linker.golems", golems.size()), x, y, ON, false);
        if (golems.isEmpty()) {
            int ly = y + 16;
            for (var l : font.split(Component.translatable("golemgarage.linker.none"), 94)) {
                g.drawString(font, l, x, ly, DIM, false);
                ly += 10;
            }
            return;
        }
        scroll = Math.max(0, Math.min(scroll, golems.size() - ROWS));
        for (int i = 0; i < ROWS && i + scroll < golems.size(); i++) {
            GolemEntity e = golems.get(i + scroll);
            int ry = y + 12 + i * ROW;
            boolean on = e == picked, hover = over(x, ry, 96, ROW - 1);
            g.fill(x, ry, x + 96, ry + ROW - 1, on ? 0xFF1E4A4A : hover ? 0xFF16302F : 0xFF101A1E);
            g.drawString(font, font.plainSubstrByWidth(GolemMemory.nameOf(e), 72), x + 4, ry + 4, on ? 0xFFFFFFFF : TEXT, false);
            int n = 0;
            for (Mode m : Mode.MARKS) {
                n += e.readSyncedLink(m) != null ? 1 : 0;
            }
            g.drawString(font, String.valueOf(n), x + 92 - font.width(String.valueOf(n)), ry + 4, n > 0 ? ON : DIM, false);
            hots.add(new Hot(x, ry, 96, ROW - 1, () -> picked = e));
        }
    }

    private void links(GuiGraphics g, int x, int y, int w) {
        g.fill(x - 6, y - 2, x - 5, y + 146, LINE);
        if (picked == null) {
            return;
        }
        g.drawString(font, font.plainSubstrByWidth(GolemMemory.nameOf(picked), w), x, y, ON, false);
        boolean any = false;
        for (int i = 0; i < Mode.MARKS.length; i++) {
            Mode m = Mode.MARKS[i];
            BlockPos p = picked.readSyncedLink(m);
            int ry = y + 12 + i * 16;
            g.fill(x, ry + 1, x + 3, ry + 13, 0xFF000000 | (p == null ? 0x2A3A3C : m.color));
            small(g, m.title().getString(), x + 7, ry + 3, 62, p == null ? DIM : TEXT);
            if (p == null) {
                g.drawString(font, "-", x + 72, ry + 3, DIM, false);
                continue;
            }
            any = true;
            var level = Minecraft.getInstance().level;
            String what = m == Mode.POST || m == Mode.AREA_1 || m == Mode.AREA_2 || level == null || !level.isLoaded(p) ? p.toShortString()
                    : level.getBlockState(p).getBlock().getName().getString();
            small(g, what, x + 72, ry + 3, w - 88, 0xFF000000 | m.color);
            if (over(x, ry, w - 16, 14)) {
                tip = m.title().copy().append(": " + p.toShortString() + ", ").append(Component.translatable("screen.golemgarage.job.away", (int) Math.sqrt(p.distToCenterSqr(picked.position()))));
            }
            GolemEntity e = picked;
            key(g, x + w - 14, ry + 1, 13, 13, "x", BAD, true, Component.translatable("golemgarage.linker.clear_one"),
                    () -> PacketDistributor.sendToServer(new GolemActionPayload(e.getId(), GolemActionPayload.CLEAR_PLACE, m.ordinal())));
        }
        GolemEntity e = picked;
        key(g, x, y + 128, w, 16, I18n.get("golemgarage.linker.clear_all"), BAD, any, Component.translatable("golemgarage.linker.clear_all.tip"),
                () -> PacketDistributor.sendToServer(new GolemActionPayload(e.getId(), GolemActionPayload.CLEAR_LINKS, 0)));
    }

    /** The controller's own buttons: what to mark next, and forgetting the marks it holds. */
    private void modes(GuiGraphics g, int x0, int y0) {
        ItemStack s = linker();
        if (!(s.getItem() instanceof GolemLinkerItem)) {
            return;
        }
        Mode now = GolemLinkerItem.mode(s);
        Mode[] all = Mode.values();
        int y = y0 + 171, x = x0 + 42, bw = 27;
        boolean marks = false;
        for (Mode m : all) {
            BlockPos p = GolemLinkerItem.mark(s, m);
            marks |= p != null;
            boolean on = m == now, hover = over(x, y, bw - 2, 14);
            g.fill(x, y, x + bw - 2, y + 14, SHELL_LO);
            g.fill(x + 1, y + 1, x + bw - 3, y + (on ? 13 : 11), 0xFF000000 | (on || hover ? m.color : dark(m.color)));
            if (m == Mode.GROUP) {
                g.drawCenteredString(font, String.valueOf(GolemLinkerItem.group(s)), x + bw / 2 - 1, y + 3, 0xFFFFFFFF);
            } else if (p != null) {
                g.fill(x + bw / 2 - 3, y + 4, x + bw / 2 + 1, y + 8, 0xFFFFFFFF);
            }
            if (hover) {
                tip = m == Mode.GROUP ? Component.translatable("golemgarage.linker.group.tip") : Component.translatable("golemgarage.linker.mode.tip", m.title(),
                        p == null ? Component.translatable("golemgarage.linker.unmarked") : Component.literal(p.toShortString()));
            }
            hots.add(new Hot(x, y, bw - 2, 14, () -> {
                if (on && m == Mode.GROUP) {
                    send(LinkerPayload.GROUP, GolemLinkerItem.group(s) % 9 + 1);
                } else {
                    send(LinkerPayload.MODE, m.ordinal());
                }
            }));
            x += bw;
        }
        key(g, x + 2, y, x0 + W - 42 - x - 2, 14, I18n.get("golemgarage.linker.forget"), BAD, marks, Component.translatable("golemgarage.linker.forget.tip"),
                () -> send(LinkerPayload.CLEAR_MARKS, 0));
        String line = I18n.get("golemgarage.linker.marking", now.title().getString());
        g.drawString(font, line, x0 + W / 2 - font.width(line) / 2, y + 17, 0xFF000000 | now.color, false);
    }

    /** A line of text, shrunk to fit its room if it's too long. */
    private void small(GuiGraphics g, String s, int x, int y, int room, int color) {
        float k = Math.max(0.6f, Math.min(1f, (float) room / Math.max(1, font.width(s))));
        g.pose().pushPose();
        g.pose().translate(x, y + (8 - 8 * k) / 2f, 0);
        g.pose().scale(k, k, 1f);
        g.drawString(font, font.plainSubstrByWidth(s, (int) (room / k) + 1), 0, 0, color, false);
        g.pose().popPose();
    }

    private static int dark(int c) {
        return (c >> 1 & 0x7F7F7F) - (c >> 3 & 0x1F1F1F);
    }

    private void send(int action, int arg) {
        PacketDistributor.sendToServer(new LinkerPayload(hand == InteractionHand.OFF_HAND, action, arg));
    }

    private void key(GuiGraphics g, int x, int y, int w, int h, String text, int color, boolean works, Component help, Runnable run) {
        boolean hover = over(x, y, w, h);
        g.fill(x, y, x + w, y + h, works && hover ? 0xFF4A2424 : 0xFF18161A);
        g.renderOutline(x, y, w, h, works ? hover ? 0xFFFFFFFF : color : 0xFF2A3A3C);
        float k = Math.min(1f, (w - 4f) / font.width(text));
        g.pose().pushPose();
        g.pose().translate(x + (w - font.width(text) * k) / 2f + 0.5f, y + (h - 8 * k) / 2f + 0.5f, 0);
        g.pose().scale(k, k, 1f);
        g.drawString(font, text, 0, 0, works ? hover ? 0xFFFFFFFF : color : DIM, false);
        g.pose().popPose();
        if (hover && works) {
            tip = help;
        }
        if (works) {
            hots.add(new Hot(x, y, w, h, run));
        }
    }

    private boolean over(int x, int y, int w, int h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        if (tip != null) {
            g.renderTooltip(font, font.split(tip, 200), mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        for (Hot h : List.copyOf(hots)) {
            if (button == 0 && x >= h.x && y >= h.y && x < h.x + h.w && y < h.y + h.h) {
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.3f));
                h.run.run();
                return true;
            }
        }
        return super.mouseClicked(x, y, button);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        scroll -= (int) Math.signum(dy);
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
