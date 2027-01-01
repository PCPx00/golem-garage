package com.xtrip.golemgarage.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.xtrip.golemgarage.block.GaragePlan;
import com.xtrip.golemgarage.block.GarageStyle;
import com.xtrip.golemgarage.block.GeneratorInfo;
import com.xtrip.golemgarage.block.ModBlocks;
import com.xtrip.golemgarage.block.entity.GarageControllerBlockEntity;
import com.xtrip.golemgarage.entity.GolemEntity;
import com.xtrip.golemgarage.golem.GolemMemory;
import com.xtrip.golemgarage.network.GaragePlanPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.function.IntConsumer;

/**
 * The Garage screen, opened by right-clicking a Garage Controller. On the left a model of the building you can turn,
 * with the four styles under it. On the right two pages: Build (size, blocks needed, auto build) and Garage (what the
 * finished building is doing).
 */
public class GaragePlannerScreen extends Screen {
    private static final int BG = 0xF2101318, PANEL = 0xFF171C23, DEEP = 0xFF0A0D11, EDGE = 0xFF2E3743, TEXT = 0xFFE8ECF2, DIM = 0xFF8F9BAB,
            GOLD = 0xFFFFC14A, GOOD = 0xFF6CE08A, BAD = 0xFFFF6A5E, CYAN = 0xFF63D8F2;
    /** The way the model was last turned; kept while the game runs. */
    private static float yaw = 145, pitch = 24;
    private static boolean turned;

    private final BlockPos pos;
    private final Map<GarageStyle, GarageShell> cards = new HashMap<>();
    private GarageShell model;
    private int w, d, h, tick;
    private boolean show, status, dragging;
    private GarageStyle style;
    private GaragePlan.Needs needs;
    private Flat build;

    // Layout, worked out in init.
    private int x0, y0, gw, gh, lx, lw, rx, rw, bodyY, modelH, cardY;

    public GaragePlannerScreen(BlockPos pos) {
        super(Component.translatable("golemgarage.garage.title"));
        this.pos = pos;
        GarageControllerBlockEntity g = garage();
        w = g == null ? 5 : g.planW();
        d = g == null ? 5 : g.planD();
        h = g == null ? 4 : g.planH();
        show = g == null || g.showPlan();
        style = g == null ? GarageStyle.WASTELAND : g.style();
        status = g != null && g.isFormed();
        takeRealSize(g);
    }

    /** A finished Garage shows its real size, whatever was planned. */
    private void takeRealSize(GarageControllerBlockEntity g) {
        if (g != null && g.isFormed() && g.getBayMin() != null && g.getBayMax() != null) {
            int sx = g.getBayMax().getX() - g.getBayMin().getX() + 1, sz = g.getBayMax().getZ() - g.getBayMin().getZ() + 1;
            boolean x = g.inward().getAxis() == net.minecraft.core.Direction.Axis.X;
            w = x ? sz : sx;
            d = x ? sx : sz;
            h = g.getBayMax().getY() - g.getBayMin().getY() + 1;
        }
    }

    private GarageControllerBlockEntity garage() {
        var level = Minecraft.getInstance().level;
        return level != null && level.getBlockEntity(pos) instanceof GarageControllerBlockEntity g ? g : null;
    }

    private static int accent(GarageStyle s) {
        return switch (s) {
            case WASTELAND -> 0xFFF08A3C;
            case SHOWROOM -> 0xFF5CCBF5;
            case BUNKER -> 0xFFD8BE4A;
            case BARN -> 0xFFE8604E;
        };
    }

    // =================================================================== layout
    @Override
    protected void init() {
        gw = Math.min(430, width - 8);
        gh = Math.min(236, height - 6);
        x0 = (width - gw) / 2;
        y0 = (height - gh) / 2;
        lx = x0 + 6;
        lw = Math.round(gw * 0.5f) - 8;
        rx = lx + lw + 6;
        rw = x0 + gw - 6 - rx;
        bodyY = y0 + 24;
        cardY = y0 + gh - 6 - 46;
        modelH = cardY - 4 - bodyY;
        GarageControllerBlockEntity g = garage();
        boolean formed = g != null && g.isFormed(), locked = formed || g != null && g.buildProgress() >= 0;

        int tw = Math.min(64, rw / 2 - 2);
        tab(x0 + gw - 6 - tw * 2 - 2, tw, false, "golemgarage.garage.tab.build");
        tab(x0 + gw - 6 - tw, tw, true, "golemgarage.garage.tab.status");
        if (formed) {
            addRenderableWidget(new Flat(x0 + gw - 6 - tw * 3 - 4, y0 + 4, tw, 16, Component.translatable("golemgarage.tab.repairs"), GOOD, false, () -> send(GaragePlanPayload.REPAIRS)));
        }

        int cw = (lw - 6) / 4;
        for (GarageStyle s : GarageStyle.values()) {
            addRenderableWidget(new Card(lx + s.ordinal() * (cw + 2), cardY, cw, 46, s));
        }
        build = null;
        if (status) {
            int slots = g == null ? 1 : g.showcaseSlots();
            addRenderableWidget(new Flat(rx, y0 + gh - 26, rw, 20, Component.translatable("golemgarage.garage.open_showcase", slots), accent(style), true,
                    () -> send(GaragePlanPayload.SHOWCASE))).setTooltip(tip("golemgarage.planner.showcase_tip"));
            send(GaragePlanPayload.REFRESH);
        } else {
            slider(0, "golemgarage.planner.width", GaragePlan.MIN_W, GaragePlan.MAX_W, 2, w, locked, v -> w = v);
            slider(1, "golemgarage.planner.depth", GaragePlan.MIN_D, GaragePlan.MAX_D, 1, d, locked, v -> d = v);
            slider(2, "golemgarage.planner.height", GaragePlan.MIN_H, GaragePlan.MAX_H, 1, h, locked, v -> h = v);
            int by = y0 + gh - 26, half = (rw - 3) / 2;
            addRenderableWidget(new Flat(rx, by - 21, half, 18, Component.translatable(show ? "golemgarage.planner.shown" : "golemgarage.planner.hidden"),
                    show ? CYAN : DIM, false, () -> {
                show = !show;
                send(GaragePlanPayload.SET);
                rebuildWidgets();
            })).setTooltip(tip("golemgarage.planner.show_tip"));
            addRenderableWidget(new Flat(rx + half + 3, by - 21, rw - half - 3, 18, Component.translatable("golemgarage.planner.check"), DIM, false, () -> {
                send(GaragePlanPayload.CHECK);
                onClose();
            }));
            build = addRenderableWidget(new Flat(rx, by, rw, 20, Component.translatable("golemgarage.planner.build"), accent(style), true, () -> {
                send(GaragePlanPayload.BUILD);
                onClose();
            }));
        }
        model = GarageShell.planned(style, w, d, h);
        refresh();
    }

    private void tab(int x, int width, boolean page, String key) {
        Flat f = addRenderableWidget(new Flat(x, y0 + 4, width, 16, Component.translatable(key), status == page ? accent(style) : DIM, status == page, () -> {
            status = page;
            rebuildWidgets();
        }));
        f.tab = true;
    }

    private void slider(int row, String key, int min, int max, int step, int value, boolean locked, IntConsumer set) {
        Slider s = addRenderableWidget(new Slider(rx, bodyY + row * 19, rw, 17, Component.translatable(key), min, max, step, value, v -> {
            set.accept(v);
            send(GaragePlanPayload.SET);
            model = GarageShell.planned(style, w, d, h);
            refresh();
        }));
        s.active = !locked;
    }

    private static Tooltip tip(String key, Object... args) {
        return Tooltip.create(Component.translatable(key, args));
    }

    private void send(int action) {
        PacketDistributor.sendToServer(new GaragePlanPayload(pos, action, w, d, h, show, style.ordinal()));
    }

    private void pick(GarageStyle s) {
        style = s;
        GaragePlanOverlay.previewStyle = s;
        send(GaragePlanPayload.SET);
        rebuildWidgets();
    }

    /** Re-reads the world and the inventory for the blocks list. */
    private void refresh() {
        var mc = Minecraft.getInstance();
        GarageControllerBlockEntity g = garage();
        if (g == null || mc.player == null || mc.level == null) {
            needs = null;
            return;
        }
        var f = g.getBlockState().getValue(com.xtrip.golemgarage.block.GarageControllerBlock.FACING);
        needs = GaragePlan.needs(GaragePlan.plan(mc.level, pos, f, w, d, h, style), mc.player);
        if (build != null) {
            boolean busy = g.buildProgress() >= 0;
            build.active = !g.isFormed() && !busy && needs.canBuild();
            build.setTooltip(tip(buildTip(g, busy)));
        }
    }

    private String buildTip(GarageControllerBlockEntity g, boolean busy) {
        if (g.isFormed()) {
            return "golemgarage.planner.err.formed";
        }
        if (busy) {
            return "golemgarage.planner.err.busy";
        }
        if (needs.blocked() > 0) {
            return "golemgarage.planner.err.blocked";
        }
        if (needs.total() == 0) {
            return "golemgarage.planner.nothing";
        }
        return needs.canBuild() ? "golemgarage.planner.build_tip" : "golemgarage.planner.err.materials";
    }

    private boolean wasFormed;

    @Override
    public void tick() {
        GarageControllerBlockEntity g = garage();
        if (g == null) {
            onClose();
            return;
        }
        if (tick == 0) {
            wasFormed = g.isFormed();
        }
        if (++tick % 10 == 0) {
            refresh();
        }
        if (status && tick % 40 == 0) {
            send(GaragePlanPayload.REFRESH);
        }
        if (g.isFormed() != wasFormed) {
            wasFormed = g.isFormed();
            takeRealSize(g);
            rebuildWidgets();
        }
        if (!turned && !dragging) {
            yaw += 0.35f;
        }
    }

    // =================================================================== turning the model
    private boolean overModel(double mx, double my) {
        return mx >= lx && mx < lx + lw && my >= bodyY && my < bodyY + modelH;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) {
            return true;
        }
        dragging = button == 0 && overModel(mx, my);
        return dragging;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging) {
            turned = true;
            yaw += (float) dx * 0.9f;
            pitch = Mth.clamp(pitch + (float) dy * 0.6f, 4, 80);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragging = false;
        return super.mouseReleased(mx, my, button);
    }

    // =================================================================== drawing
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.renderBackground(g, mouseX, mouseY, partial);
        int acc = accent(style);
        g.fill(x0, y0, x0 + gw, y0 + gh, BG);
        g.renderOutline(x0, y0, gw, gh, EDGE);
        g.fill(x0, y0, x0 + gw, y0 + 2, acc);
        g.fill(x0 + 1, y0 + 20, x0 + gw - 1, y0 + 21, EDGE);
        g.fillGradient(lx, bodyY, lx + lw, bodyY + modelH, 0xFF26303C, 0xFF0D1116);
        g.renderOutline(lx, bodyY, lw, modelH, EDGE);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        GarageControllerBlockEntity ge = garage();
        int acc = accent(style);
        g.drawString(font, title, x0 + 8, y0 + 8, TEXT);
        if (model != null) {
            float ang = turned || dragging ? yaw : yaw + 0.35f * partial;
            draw(g, model, lx + 1, bodyY + 1, lx + lw - 1, bodyY + modelH - 1, ang, pitch);
        }
        // Over the model (which has depth of its own): what it is, and how big.
        g.pose().pushPose();
        g.pose().translate(0, 0, 320);
        int tier = ge != null && ge.isFormed() ? ge.tier() : w >= 7 && d >= 7 ? 3 : w >= 5 && d >= 5 ? 2 : 1;
        Component name = Component.translatable("golemgarage.tier." + tier);
        g.fill(lx + 4, bodyY + 4, lx + 12 + font.width(name), bodyY + 17, 0xC0101318);
        g.fill(lx + 4, bodyY + 4, lx + 6, bodyY + 17, acc);
        g.drawString(font, name, lx + 9, bodyY + 7, tier == 3 ? GOLD : TEXT);
        String size = I18n.get("golemgarage.planner.size", w, d, h);
        g.drawString(font, size, lx + lw - 5 - font.width(size), bodyY + 7, DIM);
        if (!turned) {
            Component hint = Component.translatable("golemgarage.garage.drag");
            g.drawCenteredString(font, hint, lx + lw / 2, bodyY + modelH - 11, 0xFF9AA6B6);
        }
        g.pose().popPose();
        if (status) {
            statusPage(g, ge, mouseX, mouseY);
        } else {
            buildPage(g, ge, tier);
        }
    }

    /** Draws a building model inside a box, turned by yaw and tipped by pitch. */
    private static void draw(GuiGraphics g, GarageShell m, int ax, int ay, int bx, int by, float yaw, float pitch) {
        float r = m.radius(), tilt = pitch * Mth.DEG_TO_RAD;
        float tall = (m.peak + 0.4f) * Mth.cos(tilt) + 2 * r * Mth.sin(tilt);
        float s = Math.min((bx - ax) / (2.02f * r), (by - ay) / (tall * 1.06f));
        g.flush();
        g.enableScissor(ax, ay, bx, by);
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate((ax + bx) / 2f, (ay + by) / 2f, 150);
        pose.scale(s, -s, s);
        pose.mulPose(Axis.XP.rotationDegrees(pitch));
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.translate(0, -(m.peak - 0.4f) / 2, -m.len / 2);
        Lighting.setupForEntityInInventory();
        m.draw(pose.last(), g.bufferSource().getBuffer(RenderType.entityCutoutNoCull(GarageSkin.TEX)), 0);
        g.flush();
        Lighting.setupFor3DItems();
        pose.popPose();
        g.disableScissor();
    }

    // =================================================================== the Build page
    private void buildPage(GuiGraphics g, GarageControllerBlockEntity ge, int tier) {
        int y = bodyY + 59;
        int end = y0 + gh - 50;
        if (ge != null && ge.isFormed()) {
            for (FormattedCharSequence l : font.split(Component.translatable("golemgarage.planner.working"), rw - 4)) {
                g.drawString(font, l, rx + 2, y + 4, GOOD);
                y += 10;
            }
            return;
        }
        for (FormattedCharSequence l : font.split(Component.translatable("golemgarage.planner.tier_hint." + tier), rw - 2)) {
            if (y > bodyY + 70) {
                break;
            }
            g.drawString(font, l, rx + 1, y, DIM);
            y += 9;
        }
        y = bodyY + 79;
        if (needs == null) {
            return;
        }
        Object[][] rows = {{new ItemStack(Items.STONE_BRICKS), "golemgarage.planner.walls", needs.walls(), needs.haveWalls()},
                {new ItemStack(Items.SMOOTH_STONE), "golemgarage.planner.floor", needs.solid(), needs.haveSolid()},
                {new ItemStack(Items.GLASS), "golemgarage.planner.windows", needs.windows(), needs.haveWindows()},
                {new ItemStack(ModBlocks.LASER_EMITTER.get()), "golemgarage.planner.emitters", needs.emitters(), needs.haveEmitters()},
                {new ItemStack(ModBlocks.GARAGE_DOOR.get()), "golemgarage.garage.doors", needs.doors(), needs.haveDoors()}};
        int rh = Math.min(17, Math.max(12, (end - 11 - y) / rows.length));
        for (int i = 0; i < rows.length; i++) {
            // Doors are optional: without a full set, the doorway is walled up.
            row(g, y + i * rh, rh - 1, (ItemStack) rows[i][0], (String) rows[i][1], (int) rows[i][2], (int) rows[i][3], i == 4);
        }
        y += rows.length * rh + 1;
        Component line;
        int col;
        float prog = ge == null ? -1 : ge.buildProgress();
        if (prog >= 0) {
            line = Component.translatable("golemgarage.planner.building", Math.round(prog * 100));
            col = CYAN;
            bar(g, rx, end - 2, rw, 3, prog, CYAN);
        } else if (needs.blocked() > 0) {
            line = Component.translatable("golemgarage.garage.blocked", needs.blocked());
            col = BAD;
        } else if (needs.total() == 0) {
            line = Component.translatable("golemgarage.planner.nothing");
            col = GOOD;
        } else {
            boolean creative = minecraft != null && minecraft.player != null && minecraft.player.getAbilities().instabuild;
            line = Component.translatable(creative ? "golemgarage.planner.ready_creative" : needs.canBuild() ? "golemgarage.garage.have_all"
                    : "golemgarage.garage.missing");
            col = needs.canBuild() ? GOOD : GOLD;
        }
        g.drawString(font, font.plainSubstrByWidth(line.getString(), rw), rx + 1, Math.min(y, end - 11), col);
    }

    /** One kind of block: icon, name, how many you have of what's needed, and a bar. */
    private void row(GuiGraphics g, int y, int height, ItemStack icon, String key, int need, int have, boolean optional) {
        boolean creative = minecraft != null && minecraft.player != null && minecraft.player.getAbilities().instabuild;
        boolean enough = need == 0 || creative || have >= need;
        int col = need == 0 ? DIM : enough ? GOOD : optional ? DIM : BAD;
        g.fill(rx, y, rx + rw, y + height, PANEL);
        PoseStack pose = g.pose();
        pose.pushPose();
        float s = Math.min(1f, (height - 1) / 16f);
        pose.translate(rx + 2, y + (height - 16 * s) / 2, 0);
        pose.scale(s, s, 1);
        g.renderItem(icon, 0, 0);
        pose.popPose();
        String right = need == 0 ? I18n.get("golemgarage.plan.done") : creative ? String.valueOf(need) : Math.min(have, 999) + " / " + need;
        int tw = font.width(right), ty = y + (height - 9) / 2;
        String name = I18n.get(key) + (optional && !enough ? " " + I18n.get("golemgarage.garage.optional") : "");
        g.drawString(font, font.plainSubstrByWidth(name, rw - 28 - tw), rx + 21, ty, need == 0 ? DIM : TEXT);
        g.drawString(font, right, rx + rw - 3 - tw, ty, col);
        if (need > 0) {
            bar(g, rx, y + height - 1, rw, 1, creative ? 1 : have / (float) need, col);
        }
    }

    private static void bar(GuiGraphics g, int x, int y, int width, int height, float fill, int color) {
        g.fill(x, y, x + width, y + height, DEEP);
        g.fill(x, y, x + Math.round(width * Mth.clamp(fill, 0, 1)), y + height, color);
    }

    // =================================================================== the Garage page
    private void statusPage(GuiGraphics g, GarageControllerBlockEntity ge, int mx, int my) {
        if (ge == null) {
            return;
        }
        int y = bodyY;
        boolean open = ge.isFormed(), busy = ge.isBusy();
        float pct = busy ? ge.getProgress() / (float) Math.max(1, ge.getRequired()) : 0;
        // Open, repairing or not built yet.
        int col = busy ? GOLD : open ? GOOD : BAD;
        g.fill(rx, y, rx + rw, y + 20, PANEL);
        g.fill(rx, y, rx + 3, y + 20, col);
        Component state = busy ? Component.translatable("golemgarage.sign.repairing", Math.round(pct * 100))
                : Component.translatable(open ? "golemgarage.garage.open" : "golemgarage.garage.unfinished");
        g.drawString(font, font.plainSubstrByWidth(state.getString(), rw - 12), rx + 8, y + 6, col);
        y += 23;

        if (!open) {
            for (FormattedCharSequence l : font.split(Component.translatable("golemgarage.garage.unfinished_help"), rw - 4)) {
                g.drawString(font, l, rx + 2, y + 2, DIM);
                y += 10;
            }
            return;
        }
        // The golem on the lift, or a hint about how to put one there.
        int ph = Math.max(46, Math.min(60, gh - 176));
        g.fill(rx, y, rx + rw, y + ph, PANEL);
        GolemEntity golem = busy ? ge.displayGolem() : null;
        if (golem != null) {
            g.fill(rx + 2, y + 2, rx + 44, y + ph - 2, DEEP);
            GuiPreview.render(g, rx + 2, y + 2, rx + 44, y + ph - 2, (ph - 8) / 3, mx, my, golem);
            int tx = rx + 49, tw = rw - 53;
            g.drawString(font, font.plainSubstrByWidth(golem.getCustomName() != null ? golem.getCustomName().getString() : GolemMemory.nameOf(golem), tw), tx, y + 6, TEXT);
            int left = Math.max(0, (ge.getRequired() - ge.getProgress()) / 20);
            g.drawString(font, font.plainSubstrByWidth(I18n.get("golemgarage.garage.left", left / 60, String.format("%02d", left % 60)), tw), tx, y + 18, DIM);
            bar(g, tx, y + 31, tw, 6, pct, GOLD);
        } else {
            int ly = y + 5;
            g.drawString(font, Component.translatable("golemgarage.garage.lift_free"), rx + 6, ly, TEXT);
            ly += 12;
            for (FormattedCharSequence l : font.split(Component.translatable("golemgarage.garage.lift_hint"), rw - 12)) {
                if (ly > y + ph - 9) {
                    break;
                }
                g.drawString(font, l, rx + 6, ly, DIM);
                ly += 10;
            }
        }
        y += ph + 3;
        // Numbers.
        int speed = ge.tier() >= 3 ? 150 : ge.tier() == 2 ? 125 : 100;
        boolean powered = ge.power().getEnergyStored() >= GarageControllerBlockEntity.REPAIR_FE;
        line(g, y, "golemgarage.garage.speed", (powered ? speed * 2 : speed) + "%", powered ? GOOD : TEXT);
        line(g, y + 13, "golemgarage.planner.emitters", String.valueOf(GaragePlan.emitterSpots(w, d).size()), TEXT);
        line(g, y + 26, "golemgarage.garage.fe", GeneratorInfo.fe(ge.power().getEnergyStored()) + " / " + GeneratorInfo.fe(ge.power().getMaxEnergyStored()),
                powered ? CYAN : DIM);
        bar(g, rx, y + 37, rw, 2, ge.power().getEnergyStored() / (float) Math.max(1, ge.power().getMaxEnergyStored()), CYAN);
        y += 43;
        // Showcase golems.
        int slots = ge.showcaseSlots(), cell = Math.min(20, (rw - 2) / Math.max(1, slots));
        if (y + 18 <= y0 + gh - 28) {
            for (int i = 0; i < slots; i++) {
                int x = rx + i * cell;
                g.fill(x, y, x + cell - 2, y + 18, DEEP);
                g.renderOutline(x, y, cell - 2, 18, EDGE);
                ItemStack s = ge.showcase().getItem(i);
                if (!s.isEmpty()) {
                    g.renderItem(s, x + (cell - 18) / 2, y + 1);
                    if (mx >= x && mx < x + cell - 2 && my >= y && my < y + 18) {
                        g.renderTooltip(font, s.getHoverName(), mx, my);
                    }
                }
            }
        }
    }

    private void line(GuiGraphics g, int y, String key, String value, int color) {
        g.drawString(font, font.plainSubstrByWidth(I18n.get(key), rw - font.width(value) - 8), rx + 2, y + 1, DIM);
        g.drawString(font, value, rx + rw - 2 - font.width(value), y + 1, color);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // =================================================================== widgets
    /** A flat button; filled ones are the main thing to press. */
    private final class Flat extends AbstractWidget {
        private final int color;
        private final boolean filled;
        private final Runnable action;
        boolean tab;

        Flat(int x, int y, int w, int h, Component text, int color, boolean filled, Runnable action) {
            super(x, y, w, h, text);
            this.color = color;
            this.filled = filled;
            this.action = action;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float partial) {
            boolean hot = active && isHoveredOrFocused();
            int x = getX(), y = getY(), x1 = x + width, y1 = y + height;
            int back = !active ? 0xFF1A1F26 : filled && !tab ? mix(color, 0xFF000000, hot ? 0.15f : 0.35f) : hot ? 0xFF2A323D : PANEL;
            g.fill(x, y, x1, y1, back);
            if (tab) {
                if (filled) {
                    g.fill(x, y1 - 1, x1, y1 + 1, color);
                }
            } else {
                g.renderOutline(x, y, width, height, !active ? EDGE : hot ? 0xFFFFFFFF : filled ? color : EDGE);
            }
            String s = font.plainSubstrByWidth(getMessage().getString(), width - 4);
            int text = !active ? 0xFF5E6876 : tab ? filled ? TEXT : DIM : filled ? 0xFFFFFFFF : TEXT;
            g.drawString(font, s, x + (width - font.width(s)) / 2, y + (height - 8) / 2, text);
        }

        @Override
        public void onClick(double mx, double my) {
            action.run();
        }

        @Override
        public boolean keyPressed(int key, int scan, int mods) {
            if (active && visible && (key == 257 || key == 32 || key == 335)) {
                playDownSound(Minecraft.getInstance().getSoundManager());
                action.run();
                return true;
            }
            return false;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput out) {
            defaultButtonNarrationText(out);
        }
    }

    private static int mix(int a, int b, float t) {
        int r = Math.round(Mth.lerp(t, a >> 16 & 255, b >> 16 & 255)), g = Math.round(Mth.lerp(t, a >> 8 & 255, b >> 8 & 255));
        return 0xFF000000 | r << 16 | g << 8 | Math.round(Mth.lerp(t, a & 255, b & 255));
    }

    /** A style to pick, shown as a little building. */
    private final class Card extends AbstractWidget {
        private final GarageStyle of;

        Card(int x, int y, int w, int h, GarageStyle of) {
            super(x, y, w, h, Component.translatable(of.key()));
            this.of = of;
            setTooltip(tip(of.key() + ".about"));
            GarageControllerBlockEntity g = garage();
            active = g == null || g.buildProgress() < 0;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float partial) {
            boolean on = of == style, hot = active && isHoveredOrFocused();
            int x = getX(), y = getY();
            g.fillGradient(x, y, x + width, y + height, on ? mix(accent(of), 0xFF101318, 0.65f) : hot ? 0xFF29313B : PANEL, DEEP);
            draw(g, cards.computeIfAbsent(of, s -> GarageShell.planned(s, 7, 7, 5)), x + 1, y + 1, x + width - 1, y + height - 11, 145, 22);
            // Shrink long names to fit rather than cutting them.
            String s = getMessage().getString();
            float k = Math.min(1f, (width - 5) / (float) font.width(s));
            g.pose().pushPose();
            g.pose().translate(x + (width - font.width(s) * k) / 2, y + height - 10 + (1 - k) * 4, 320);
            g.pose().scale(k, k, 1);
            g.drawString(font, s, 0, 0, on ? TEXT : DIM);
            g.pose().popPose();
            g.renderOutline(x, y, width, height, on ? accent(of) : hot ? 0xFFC8D0DA : EDGE);
        }

        @Override
        public void onClick(double mx, double my) {
            pick(of);
        }

        @Override
        public boolean keyPressed(int key, int scan, int mods) {
            if (active && (key == 257 || key == 32 || key == 335)) {
                pick(of);
                return true;
            }
            return false;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput out) {
            defaultButtonNarrationText(out);
        }
    }

    /** A size: drag it, click a notch, or scroll over it. */
    private final class Slider extends AbstractWidget {
        private final int min, max, step;
        private final IntConsumer set;
        private int value;

        Slider(int x, int y, int w, int h, Component label, int min, int max, int step, int value, IntConsumer set) {
            super(x, y, w, h, label);
            this.min = min;
            this.max = max;
            this.step = step;
            this.value = value;
            this.set = set;
        }

        private int trackX() {
            return getX() + 48;
        }

        private int trackW() {
            return width - 48 - 20;
        }

        private void to(int v) {
            v = Mth.clamp(min + Math.round((v - min) / (float) step) * step, min, max);
            if (v != value && active) {
                value = v;
                set.accept(v);
            }
        }

        private void at(double mx) {
            to(min + (int) Math.round((mx - trackX()) / trackW() * (max - min)));
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float partial) {
            boolean hot = active && isHoveredOrFocused();
            int x = getX(), y = getY(), tx = trackX(), tw = trackW(), mid = y + height / 2;
            g.fill(x, y, x + width, y + height, hot ? 0xFF1F262F : PANEL);
            g.drawString(font, font.plainSubstrByWidth(getMessage().getString(), 42), x + 4, y + 5, active ? TEXT : DIM);
            int kx = tx + Math.round(tw * (value - min) / (float) (max - min)), col = active ? accent(style) : 0xFF5E6876;
            g.fill(tx, mid - 1, tx + tw, mid + 1, 0xFF38424F);
            g.fill(tx, mid - 1, kx, mid + 1, col);
            for (int v = min; v <= max; v += step) {
                int nx = tx + Math.round(tw * (v - min) / (float) (max - min));
                g.fill(nx, mid - 3, nx + 1, mid + 3, v <= value ? col : 0xFF4A5562);
            }
            g.fill(kx - 2, mid - 5, kx + 3, mid + 5, hot ? 0xFFFFFFFF : active ? 0xFFDCE2EA : 0xFF7C8796);
            String s = String.valueOf(value);
            g.drawString(font, s, x + width - 8 - font.width(s) / 2, y + 5, active ? GOLD : DIM);
        }

        @Override
        public void onClick(double mx, double my) {
            at(mx);
        }

        @Override
        protected void onDrag(double mx, double my, double dx, double dy) {
            at(mx);
        }

        @Override
        public boolean mouseScrolled(double mx, double my, double sx, double sy) {
            if (active && sy != 0) {
                to(value + (sy > 0 ? step : -step));
                return true;
            }
            return false;
        }

        @Override
        public boolean keyPressed(int key, int scan, int mods) {
            if (active && (key == 263 || key == 262)) {
                to(value + (key == 262 ? step : -step));
                return true;
            }
            return false;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput out) {
            out.add(net.minecraft.client.gui.narration.NarratedElementType.TITLE, Component.literal(getMessage().getString() + " " + value));
        }
    }
}
