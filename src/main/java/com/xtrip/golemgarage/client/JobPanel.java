package com.xtrip.golemgarage.client;

import com.xtrip.golemgarage.entity.GolemEntity;
import com.xtrip.golemgarage.golem.GolemJob;
import com.xtrip.golemgarage.golem.GolemText;
import com.xtrip.golemgarage.golem.JobOrder;
import com.xtrip.golemgarage.golem.JobPoint;
import com.xtrip.golemgarage.golem.JobSkill;
import com.xtrip.golemgarage.golem.JobSwitch;
import com.xtrip.golemgarage.item.GolemLinkerItem.Mode;
import com.xtrip.golemgarage.item.ModItems;
import com.xtrip.golemgarage.network.GolemActionPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * The Job tab: nine big job buttons on the left; on the right the chosen job, the places it uses (each with a "Show it"
 * button), the size of its work area and a few switches. Every click takes effect at once.
 */
final class JobPanel {
    private static final int CARD = 0xFF222A38, EDGE = 0xFF34405A, TEXT = 0xFFE8ECF2, DIM = 0xFF8C96A8, FAINT = 0xFF5E6676;
    private static final int GOLD = 0xFFFFC14A, ACCENT = 0xFF6FD3FF, GOOD = 0xFF59E07A, WARN = 0xFFFFB45E;
    private static final int TILE_W = 54, TILE_H = 43, GAP = 4;

    private record Hot(int x, int y, int w, int h, Runnable run) {
        boolean in(double mx, double my) {
            return mx >= x && my >= y && mx < x + w && my < y + h;
        }
    }

    private final GolemEntity golem;
    private final Runnable advanced;
    private final List<Hot> hots = new ArrayList<>();
    /** What was just clicked, shown until the server answers. */
    private JobOrder shown;
    private long shownUntil;
    /** Showing the less common switches. */
    private boolean more;
    private List<net.minecraft.util.FormattedCharSequence> tip;

    JobPanel(GolemEntity golem, Runnable advanced) {
        this.golem = golem;
        this.advanced = advanced;
    }

    static ItemStack icon(GolemJob job) {
        return new ItemStack(switch (job) {
            case FOLLOW -> Items.LEAD;
            case GUARD -> Items.IRON_SWORD;
            case STAY -> Items.ARMOR_STAND;
            case FARM -> Items.WHEAT;
            case HAUL -> Items.CHEST;
            case FISH -> Items.FISHING_ROD;
            case BEES -> Items.HONEY_BOTTLE;
            case TRADE -> Items.EMERALD;
            case MEDIC -> ModItems.REPAIR_KIT.get();
            case CUSTOM -> Items.COMPARATOR;
        });
    }

    JobOrder order() {
        JobOrder real = golem.jobOrder();
        if (shown != null && (shown.equals(real) || System.currentTimeMillis() > shownUntil)) {
            shown = null;
        }
        return shown != null ? shown : real;
    }

    private void send(JobOrder o) {
        shown = o;
        shownUntil = System.currentTimeMillis() + 1500;
        PacketDistributor.sendToServer(new GolemActionPayload(golem.getId(), GolemActionPayload.SET_JOB, o.pack()));
    }

    /** What keeps this golem from doing a job, or null. */
    private Component missing(GolemJob job) {
        if (job.isOff()) {
            return Component.translatable("golemgarage.job.off");
        }
        return job == GolemJob.FARM && !golem.stats().harvest ? Component.translatable("golemgarage.job.needs_arms") : null;
    }

    // =================================================================== drawing
    void render(GuiGraphics g, Font font, int x0, int y0, int w, int h, int mx, int my) {
        hots.clear();
        tip = null;
        JobOrder o = order();
        int x = x0 + 8, y = y0 + 28;
        for (int i = 0; i < GolemJob.PICKS.size(); i++) {
            tile(g, font, GolemJob.PICKS.get(i), x + i % 3 * (TILE_W + GAP), y + i / 3 * (TILE_H + GAP), o, mx, my);
        }
        int by = y + 3 * (TILE_H + GAP) + 2, bw = 3 * TILE_W + 2 * GAP;
        button(g, font, x, by, bw, 20, I18n.get("screen.golemgarage.job.point"), ACCENT, mx, my,
                "screen.golemgarage.job.point.tip", () -> PointMode.start(golem, JobPoint.Kind.ANY, true));
        button(g, font, x, y0 + h - 22, 74, 14, I18n.get(more ? "screen.golemgarage.job.less" : "screen.golemgarage.job.more"), DIM, mx, my,
                more ? null : "screen.golemgarage.job.more.tip", () -> more = !more);

        details(g, font, o, x0 + 188, y0 + 28, w - 196, h - 36, mx, my);
        if (tip != null) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 400);
            g.renderTooltip(font, tip, mx, my);
            g.pose().popPose();
        }
    }

    private void tile(GuiGraphics g, Font font, GolemJob job, int x, int y, JobOrder o, int mx, int my) {
        boolean on = o.job() == job && !golem.inCrew();
        Component missing = missing(job);
        boolean hover = in(mx, my, x, y, TILE_W, TILE_H);
        g.fill(x, y, x + TILE_W, y + TILE_H, on ? 0xFF1F3A2C : hover ? 0xFF2E3A50 : CARD);
        g.renderOutline(x, y, TILE_W, TILE_H, on ? GOOD : hover ? ACCENT : EDGE);
        g.pose().pushPose();
        g.pose().translate(x + TILE_W / 2f - 12, y + 4, 0);
        g.pose().scale(1.5f, 1.5f, 1f);
        g.renderItem(icon(job), 0, 0);
        g.pose().popPose();
        fitCentered(g, font, job.title().getString(), x + TILE_W / 2, y + TILE_H - 11, TILE_W - 4, missing != null ? FAINT : on ? GOOD : TEXT);
        // How good it is at this: a mark for each level, all gold for a master.
        if (JobSkill.JOBS.contains(job)) {
            int level = golem.skill(job);
            for (int i = 0; i < JobSkill.MASTER; i++) {
                int py = y + 26 - i * 6;
                g.fill(x + 3, py, x + 7, py + 4, 0xFF0B0E14);
                if (i < level) {
                    g.fill(x + 3, py, x + 7, py + 4, level == JobSkill.MASTER ? GOLD : 0xFF7FB4E8);
                    g.fill(x + 3, py, x + 7, py + 1, 0x60FFFFFF);
                }
            }
        }
        if (missing != null) {
            g.drawString(font, "!", x + TILE_W - 7, y + 4, WARN);
        }
        if (hover && !on) {
            Component text = job.help();
            if (JobSkill.JOBS.contains(job)) {
                text = text.copy().append("\n\n").append(rating(job).copy().withStyle(net.minecraft.ChatFormatting.AQUA));
            }
            if (missing != null) {
                text = text.copy().append("\n\n").append(missing.copy().withStyle(net.minecraft.ChatFormatting.GOLD));
            }
            tip = font.split(text, 190);
        }
        if (!job.isOff()) {
            hots.add(new Hot(x, y, TILE_W, TILE_H, () -> {
                if (order().job() != job) {
                    send(order().with(job));
                }
            }));
        }
    }

    private void details(GuiGraphics g, Font font, JobOrder o, int x, int y, int w, int h, int mx, int my) {
        g.fill(x, y, x + w, y + h, 0xFF1E2430);
        g.renderOutline(x, y, w, h, 0xFF3A4458);
        int ix = x + 8, iw = w - 16, top = y;
        y += 6;
        g.drawString(font, o.job().title().copy().withStyle(net.minecraft.ChatFormatting.BOLD), ix, y, ACCENT);
        if (JobSkill.JOBS.contains(o.job()) && !golem.inCrew()) {
            skill(g, font, o.job(), ix + iw - 84, y - 1, 84, mx, my);
        }
        y += 12;
        for (var l : font.split(o.job().help(), iw)) {
            g.drawString(font, l, ix, y, DIM);
            y += 9;
        }
        Component missing = missing(o.job());
        if (missing != null) {
            for (var l : font.split(missing, iw)) {
                g.drawString(font, l, ix, y, WARN);
                y += 9;
            }
        }
        y += 4;
        if (golem.ownRules() && !golem.inCrew()) {
            for (var l : font.split(Component.translatable("screen.golemgarage.job.own_rules"), iw)) {
                g.drawString(font, l, ix, y, WARN);
                y += 9;
            }
            button(g, font, ix, y + 4, iw / 2 - 2, 15, I18n.get("screen.golemgarage.job.normal"), GOOD, mx, my, "screen.golemgarage.job.normal.tip", () -> send(order()));
            button(g, font, ix + iw / 2 + 2, y + 4, iw / 2 - 2, 15, I18n.get("screen.golemgarage.job.edit_rules"), ACCENT, mx, my, null, advanced);
        } else if (more && !golem.inCrew() && o.job() != GolemJob.CUSTOM) {
            for (JobSwitch s : o.job().extras) {
                y = toggle(g, font, o, s, ix, y, iw, mx, my);
            }
            button(g, font, ix, y + 6, 110, 14, I18n.get("screen.golemgarage.job.fine_tune"), DIM, mx, my, "screen.golemgarage.job.fine_tune.tip", advanced);
        } else if (golem.inCrew()) {
            for (var l : font.split(Component.translatable("screen.golemgarage.job.crew"), iw)) {
                g.drawString(font, l, ix, y, WARN);
                y += 9;
            }
        } else {
            if (o.job().spot) {
                y = place(g, font, "spot", Mode.POST, JobPoint.Kind.SPOT, o, ix, y, iw, mx, my);
            }
            if (o.job().takes) {
                y = place(g, font, "take", Mode.CHEST_A, JobPoint.Kind.TAKE, o, ix, y, iw, mx, my);
            }
            if (o.job().puts) {
                y = place(g, font, "put", Mode.CHEST_B, JobPoint.Kind.PUT, o, ix, y, iw, mx, my);
            }
            if (o.job().sized() && o.stationed()) {
                g.drawString(font, I18n.get("screen.golemgarage.job.area"), ix, y + 3, TEXT);
                String[] names = {"small", "medium", "large"};
                int bw = 46;
                for (int i = 0; i < 3; i++) {
                    int size = i, bx = ix + iw - (3 - i) * (bw + 2) + 2;
                    boolean on = o.size() == i, hover = in(mx, my, bx, y, bw, 13);
                    g.fill(bx, y, bx + bw, y + 13, on ? 0xFF1F3A2C : hover ? 0xFF2E3A50 : CARD);
                    g.renderOutline(bx, y, bw, 13, on ? GOOD : EDGE);
                    fitCentered(g, font, I18n.get("screen.golemgarage.job.area." + names[i]), bx + bw / 2, y + 3, bw - 4, on ? GOOD : TEXT);
                    if (hover) {
                        tip = font.split(Component.translatable("screen.golemgarage.job.area.tip", JobOrder.REACH[i]), 190);
                    }
                    hots.add(new Hot(bx, y, bw, 13, () -> send(order().sized(size))));
                }
                y += 17;
            }
            for (JobSwitch s : o.job().switches) {
                y = toggle(g, font, o, s, ix, y, iw, mx, my);
            }
            if (o.job() == GolemJob.CUSTOM) {
                button(g, font, ix, y, 110, 16, I18n.get("screen.golemgarage.job.edit_rules"), ACCENT, mx, my, null, advanced);
            }
        }
        // What it's doing right now, in plain words.
        String status = golem.readSyncedStatus();
        var lines = font.split(GolemText.show(status), iw);
        int n = Math.min(2, lines.size()), sy = top + h - 6 - n * 9;
        g.fill(x + 1, sy - 15, x + w - 1, top + h - 1, 0xFF161B24);
        g.drawString(font, I18n.get("screen.golemgarage.job.now"), ix, sy - 11, FAINT);
        for (int i = 0; i < n; i++) {
            g.drawString(font, lines.get(i), ix, sy + i * 9, GolemText.isProblem(status) ? 0xFFFF7A6B : 0xFF8FE39A);
        }
    }

    /** "Skilled, 140 / 280" */
    private Component rating(GolemJob job) {
        int p = golem.jobPoints(job), l = JobSkill.level(p);
        return l == JobSkill.MASTER ? JobSkill.title(l) : Component.translatable("golemgarage.skill.rating", JobSkill.title(l), p, JobSkill.LEVELS[l + 1]);
    }

    /** The level in this job and a bar to the next; its rewards show when you point at it. */
    private void skill(GuiGraphics g, Font font, GolemJob job, int x, int y, int w, int mx, int my) {
        int p = golem.jobPoints(job), l = JobSkill.level(p), color = l == JobSkill.MASTER ? GOLD : 0xFF9CCBF5;
        String name = JobSkill.title(l).getString();
        g.drawString(font, name, x + w - font.width(name), y, color);
        g.fill(x, y + 9, x + w, y + 12, 0xFF0B0E14);
        g.fill(x, y + 9, x + Math.round(w * JobSkill.progress(p)), y + 12, color);
        if (in(mx, my, x, y - 2, w, 16)) {
            List<net.minecraft.util.FormattedCharSequence> t = new ArrayList<>(font.split(rating(job).copy().withStyle(net.minecraft.ChatFormatting.AQUA), 200));
            // A beginner has nothing to show yet, so it says what comes next.
            List<Component> perks = JobSkill.perks(job, Math.max(1, l));
            if (l == 0) {
                t.addAll(font.split(Component.translatable("golemgarage.skill.next", JobSkill.title(1)).withStyle(net.minecraft.ChatFormatting.GRAY), 200));
            }
            for (int i = 0; i < perks.size(); i++) {
                boolean later = i == perks.size() - 1;
                t.addAll(font.split(perks.get(i).copy().withStyle(later ? net.minecraft.ChatFormatting.GRAY : net.minecraft.ChatFormatting.WHITE), 200));
            }
            int n = golem.masteries();
            t.addAll(font.split(Component.translatable("golemgarage.skill.masteries", n, JobSkill.JOBS.size()).withStyle(net.minecraft.ChatFormatting.GOLD), 200));
            tip = t;
        }
    }

    private int toggle(GuiGraphics g, Font font, JobOrder o, JobSwitch s, int ix, int y, int iw, int mx, int my) {
        boolean on = o.on(s), hover = in(mx, my, ix, y, iw, 13);
        g.fill(ix, y + 2, ix + 20, y + 11, on ? 0xFF2F7A48 : 0xFF0B0E14);
        g.renderOutline(ix, y + 2, 20, 9, on ? GOOD : EDGE);
        g.fill(on ? ix + 12 : ix + 2, y + 4, on ? ix + 18 : ix + 8, y + 9, on ? 0xFFEAFFF0 : DIM);
        g.drawString(font, s.title(), ix + 26, y + 3, hover ? 0xFFFFFFFF : TEXT);
        if (hover) {
            tip = font.split(s.help(), 190);
        }
        hots.add(new Hot(ix, y, iw, 13, () -> send(order().flip(s))));
        return y + 14;
    }

    /** One place the job uses: what it is now, "Show it" to point at another, and x to forget it. */
    private int place(GuiGraphics g, Font font, String key, Mode mode, JobPoint.Kind kind, JobOrder o, int x, int y, int w, int mx, int my) {
        BlockPos p = golem.readSyncedLink(mode);
        String label = I18n.get("screen.golemgarage.job." + key);
        g.drawString(font, label, x, y + 3, TEXT);
        String value;
        int color = 0xFF000000 | mode.color;
        var level = Minecraft.getInstance().level;
        if (mode == Mode.POST && !o.stationed()) {
            value = I18n.get("screen.golemgarage.job.with_you");
        } else if (p != null && level != null) {
            int far = (int) Math.round(Math.sqrt(p.distToCenterSqr(golem.position())));
            String what = mode == Mode.POST || !level.isLoaded(p) ? "" : level.getBlockState(p).getBlock().getName().getString() + ", ";
            value = what + (far <= 1 ? I18n.get("screen.golemgarage.job.here") : I18n.get("screen.golemgarage.job.away", far));
        } else {
            color = o.job() == GolemJob.TRADE && kind == JobPoint.Kind.TAKE ? WARN : FAINT;
            value = I18n.get("screen.golemgarage.job." + key + ".none." + (kind == JobPoint.Kind.TAKE ? o.job().id() : "any"));
        }
        int bw = 44, right = x + w - bw, lx = x + font.width(label) + 5;
        boolean clear = p != null && mode != Mode.POST;
        int room = right - lx - (clear ? 14 : 4);
        g.drawString(font, font.width(value) <= room ? value : font.plainSubstrByWidth(value, room - 6) + "...", lx, y + 3, color);
        if (in(mx, my, x, y, right - x - 14, 13)) {
            tip = font.split(Component.translatable("screen.golemgarage.job." + key + ".tip").append("\n").append(value), 200);
        }
        if (clear) {
            boolean hover = in(mx, my, right - 11, y + 1, 9, 11);
            g.drawString(font, "x", right - 9, y + 3, hover ? 0xFFFF7A6B : DIM);
            hots.add(new Hot(right - 11, y + 1, 9, 11, () -> PacketDistributor.sendToServer(
                    new GolemActionPayload(golem.getId(), GolemActionPayload.CLEAR_PLACE, mode.ordinal()))));
        }
        button(g, font, right, y, bw, 13, I18n.get("screen.golemgarage.job.show"), ACCENT, mx, my, "screen.golemgarage.job.show.tip",
                () -> PointMode.start(golem, kind, true));
        return y + 16;
    }

    private void button(GuiGraphics g, Font font, int x, int y, int w, int h, String text, int color, int mx, int my, String tipKey, Runnable run) {
        boolean hover = in(mx, my, x, y, w, h);
        g.fill(x, y, x + w, y + h, hover ? 0xFF2E3A50 : CARD);
        g.renderOutline(x, y, w, h, hover ? 0xFFFFFFFF : color);
        fitCentered(g, font, text, x + w / 2, y + (h - 8) / 2 + (h > 14 ? 0 : 1) , w - 6, hover ? 0xFFFFFFFF : color);
        if (hover && tipKey != null) {
            tip = font.split(Component.translatable(tipKey), 200);
        }
        hots.add(new Hot(x, y, w, h, run));
    }

    private static void fitCentered(GuiGraphics g, Font font, String text, int cx, int y, int room, int color) {
        int tw = font.width(text);
        if (tw <= room) {
            g.drawString(font, text, cx - tw / 2, y, color);
            return;
        }
        float s = (float) room / tw;
        g.pose().pushPose();
        g.pose().translate(cx - room / 2f, y + (8 - 8 * s) / 2f, 0);
        g.pose().scale(s, s, 1f);
        g.drawString(font, text, 0, 0, color);
        g.pose().popPose();
    }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    boolean click(double mx, double my) {
        for (Hot hot : List.copyOf(hots)) {
            if (hot.in(mx, my)) {
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
                hot.run.run();
                return true;
            }
        }
        return false;
    }
}
