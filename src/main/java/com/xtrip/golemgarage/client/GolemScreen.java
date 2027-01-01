package com.xtrip.golemgarage.client;

import com.xtrip.golemgarage.entity.GolemEntity;
import com.xtrip.golemgarage.golem.GolemRule;
import com.xtrip.golemgarage.golem.GolemStats;
import com.xtrip.golemgarage.golem.PartInstance;
import com.xtrip.golemgarage.golem.PartSlot;
import com.xtrip.golemgarage.item.GolemLinkerItem;
import com.xtrip.golemgarage.network.GolemActionPayload;
import com.xtrip.golemgarage.network.SetGolemRulesPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The golem's panel. Job (pick one, show it where, a few switches; Advanced opens the rule editor), Body (3D
 * preview, parts, stats, log) and Diary. Rule edits are sent when the panel closes.
 */
public class GolemScreen extends Screen {
    private static final int W = 420;
    private static int H = 240;

    private static final int BG = 0xF0141820;
    private static final int PANEL = 0xFF1E2430;
    private static final int EDGE = 0xFF3A4458;
    private static final int TEXT = 0xFFE8ECF2;
    private static final int DIM = 0xFF8C96A8;
    private static final int ACCENT = 0xFF6FD3FF;

    private final GolemEntity golem;
    private final List<GolemRule> rules;
    private boolean rulesTab = true;
    private boolean diaryTab;
    private net.minecraft.nbt.CompoundTag diary;
    private int diaryScroll;
    private boolean dirty;
    /** The Job tab shows the jobs, or the rule editor after a click on Advanced. */
    private boolean advanced;
    private final JobPanel jobs;

    public GolemScreen(GolemEntity golem) {
        super(Component.translatable("entity.golemgarage.golem"));
        this.golem = golem;
        this.rules = new ArrayList<>(golem.readSyncedRules());
        this.jobs = new JobPanel(golem, () -> {
            advanced = true;
            // The editor opens on what the golem is doing now, never on some older list.
            boolean job = golem.jobOrder().job() != com.xtrip.golemgarage.golem.GolemJob.CUSTOM;
            rules.clear();
            rules.addAll(job && !golem.ownRules() ? golem.plainJobRules() : golem.readSyncedRules());
            rebuildWidgets();
        });
    }

    private int x0() {
        return (width - W) / 2;
    }

    private int y0() {
        return (height - H) / 2;
    }

    @Override
    protected void init() {
        H = Math.max(200, Math.min(256, height - 8));
        int x0 = x0();
        int y0 = y0();
        addRenderableWidget(Button.builder(Component.translatable("screen.golemgarage.golem.status_tab"), b -> setTab(false, false))
                .bounds(x0 + 74, y0 + 6, 62, 16).build()).active = rulesTab || diaryTab;
        addRenderableWidget(Button.builder(Component.translatable("screen.golemgarage.golem.job_tab"), b -> setTab(true, false))
                .bounds(x0 + 8, y0 + 6, 62, 16).build()).active = !rulesTab || advanced;
        addRenderableWidget(Button.builder(Component.translatable("screen.golemgarage.golem.diary_tab"), b -> setTab(false, true))
                .bounds(x0 + 140, y0 + 6, 62, 16).build()).active = !diaryTab;
        addRenderableWidget(Button.builder(dirty ? Component.translatable("screen.golemgarage.golem.save_close") : Component.translatable("screen.golemgarage.golem.close"), b -> onClose())
                .bounds(x0 + W - 88, y0 + 6, 80, 16).build());
        if (rulesTab && advanced) {
            initRules(x0, y0);
        } else if (!rulesTab && !diaryTab) {
            initStatus(x0, y0);
        }
    }

    private void setTab(boolean rulesTab, boolean diaryTab) {
        this.rulesTab = rulesTab;
        this.diaryTab = diaryTab;
        if (dirty) {
            PacketDistributor.sendToServer(new SetGolemRulesPayload(golem.getId(), GolemRule.toTag(rules)));
            dirty = false;
        }
        this.advanced = false;
        if (diaryTab) {
            PacketDistributor.sendToServer(new GolemActionPayload(golem.getId(), GolemActionPayload.ASK_DIARY, 0));
        }
        rebuildWidgets();
    }

    // ================================================================= diary tab
    void receiveDiary(com.xtrip.golemgarage.network.DiaryPayload p) {
        if (p.entityId() == golem.getId()) {
            diary = p.page();
            diaryScroll = 0;
        }
    }

    private void renderDiary(GuiGraphics g, int x0, int y0) {
        g.fill(x0 + 8, y0 + 28, x0 + 148, y0 + H - 8, PANEL);
        g.renderOutline(x0 + 8, y0 + 28, 140, H - 36, EDGE);
        g.drawCenteredString(font, com.xtrip.golemgarage.golem.GolemMemory.nameOf(golem), x0 + 78, y0 + 33, 0xFFFFC14A);
        if (diary == null) {
            return;
        }
        int y = y0 + 48;
        g.drawString(font, I18n.get("screen.golemgarage.diary.life"), x0 + 14, y, ACCENT);
        var counts = diary.getCompound("Counts");
        for (String k : new String[]{"kills", "finishers", "breakdowns", "repairs", "trips"}) {
            y += 10;
            g.drawString(font, I18n.get("screen.golemgarage.diary." + k, counts.getInt(k)), x0 + 14, y, TEXT);
        }
        y += 10;
        g.drawString(font, I18n.get("screen.golemgarage.diary.scars", diary.getInt("Scars")), x0 + 14, y, TEXT);
        y += 16;
        g.drawString(font, I18n.get("screen.golemgarage.diary.friends"), x0 + 14, y, ACCENT);
        var bonds = diary.getList("Bonds", 10);
        if (bonds.isEmpty()) {
            for (var l : font.split(Component.translatable("screen.golemgarage.diary.no_friends"), 128)) {
                y += 10;
                g.drawString(font, l, x0 + 14, y, DIM);
            }
        }
        for (int i = 0; i < bonds.size(); i++) {
            y += 10;
            int n = bonds.getCompound(i).getInt("N");
            String name = bonds.getCompound(i).getString("Name");
            String text = n >= com.xtrip.golemgarage.golem.GolemMemory.FRIEND ? I18n.get("screen.golemgarage.diary.friend", name)
                    : n <= com.xtrip.golemgarage.golem.GolemMemory.RIVAL ? I18n.get("screen.golemgarage.diary.rival", name) : name;
            g.drawString(font, fit(text, 92), x0 + 14, y, n > 0 ? 0xFF8FE39A : 0xFFFF8A7A);
            int bar = Math.round(30f * Math.min(100, Math.abs(n)) / 100);
            g.fill(x0 + 110, y + 2, x0 + 140, y + 6, 0xFF0B0E14);
            g.fill(x0 + 110, y + 2, x0 + 110 + bar, y + 6, n > 0 ? 0xFF59E07A : 0xFFFF4D4D);
        }
        // The pages, newest first.
        int px = x0 + 156, w = W - 168;
        g.fill(px, y0 + 28, x0 + W - 8, y0 + H - 8, 0xFFE8DCC0);
        g.renderOutline(px, y0 + 28, W - 164, H - 36, 0xFF8A6A40);
        g.enableScissor(px + 1, y0 + 30, x0 + W - 9, y0 + H - 10);
        var lines = diary.getList("Diary", 10);
        int ly = y0 + 34 - diaryScroll;
        for (int i = lines.size() - 1; i >= 0; i--) {
            var t = lines.getCompound(i);
            g.drawString(font, I18n.get("screen.golemgarage.diary.day", t.getInt("D")), px + 6, ly, 0xFF9A3A20, false);
            for (var l : font.split(com.xtrip.golemgarage.golem.GolemMemory.line(t), w - 52)) {
                g.drawString(font, l, px + 48, ly, 0xFF3A2A1A, false);
                ly += 10;
            }
            ly += 4;
        }
        if (lines.isEmpty()) {
            g.drawString(font, I18n.get("screen.golemgarage.diary.empty"), px + 6, ly, 0xFF7A6A50, false);
        }
        g.disableScissor();
        diaryMax = Math.max(0, ly + diaryScroll - (y0 + H - 12));
    }

    private int diaryMax;

    // ================================================================= status tab
    private void initStatus(int x0, int y0) {
        int px = x0 + 146;
        for (int i = 0; i < PartSlot.values().length; i++) {
            PartSlot slot = PartSlot.values()[i];
            int y = y0 + 32 + i * 30;
            if (golem.getPart(slot) != null) {
                final int idx = i;
                addRenderableWidget(Button.builder(Component.literal("x"), b -> {
                    PacketDistributor.sendToServer(new GolemActionPayload(golem.getId(), GolemActionPayload.EJECT_PART, idx));
                }).bounds(px + 132, y + 2, 12, 12).tooltip(net.minecraft.client.gui.components.Tooltip.create(
                        Component.translatable("screen.golemgarage.golem.remove_part"))).build());
            }
        }
        // Module sockets: a remove button on each filled one.
        var mods = golem.getModules();
        for (int i = 0; i < mods.size(); i++) {
            final int idx = i;
            addRenderableWidget(Button.builder(Component.literal("x"), b ->
                    PacketDistributor.sendToServer(new GolemActionPayload(golem.getId(), GolemActionPayload.REMOVE_MODULE, idx)))
                    .bounds(x0 + 146 + i * 75 + 60, y0 + 198, 12, 12)
                    .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("screen.golemgarage.golem.remove_module")))
                    .build());
        }
        if (golem.jobOrder().job() != com.xtrip.golemgarage.golem.GolemJob.CUSTOM) {
            return; // jobs have their places on the Job tab
        }
        int bx = x0 + 300;
        addRenderableWidget(Button.builder(Component.translatable("screen.golemgarage.golem.post_here"), b ->
                PacketDistributor.sendToServer(new GolemActionPayload(golem.getId(), GolemActionPayload.SET_POST_HERE, 0)))
                .bounds(bx, y0 + H - 26, 52, 16).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.golemgarage.golem.clear_links"), b ->
                PacketDistributor.sendToServer(new GolemActionPayload(golem.getId(), GolemActionPayload.CLEAR_LINKS, 0)))
                .bounds(bx + 54, y0 + H - 26, 60, 16).build());
    }

    private void renderStatus(GuiGraphics g, int x0, int y0, int mouseX, int mouseY) {
        // 3D preview.
        g.fill(x0 + 8, y0 + 28, x0 + 138, y0 + H - 8, PANEL);
        g.renderOutline(x0 + 8, y0 + 28, 130, H - 36, EDGE);
        GuiPreview.render(g, x0 + 10, y0 + 30, x0 + 136, y0 + H - 60, 30, mouseX, mouseY, golem);
        String name = com.xtrip.golemgarage.golem.GolemMemory.nameOf(golem);
        if (!golem.ownerName().isEmpty()) {
            g.drawCenteredString(font, fit(I18n.get("golemgarage.owner", golem.ownerName()), 126), x0 + 73, y0 + (golem.getGroup() > 0 ? 52 : 42), DIM);
        }
        g.drawCenteredString(font, name, x0 + 73, y0 + 32, TEXT);
        if (golem.getGroup() > 0) {
            g.drawCenteredString(font, I18n.get("screen.golemgarage.golem.group", golem.getGroup()), x0 + 73, y0 + 42, 0xFFFFE27A);
        }
        // Rank, experience to the next rank, and traits.
        int xp = golem.getXp();
        int rank = com.xtrip.golemgarage.entity.Veterancy.rank(xp);
        int next = com.xtrip.golemgarage.entity.Veterancy.next(xp);
        int ry = y0 + H - 46;
        String rankLine = I18n.get(com.xtrip.golemgarage.entity.Veterancy.rankKey(rank)) + "  " + "^".repeat(rank);
        g.drawCenteredString(font, rankLine, x0 + 73, ry - 10, 0xFFFFC14A);
        g.fill(x0 + 18, ry, x0 + 128, ry + 3, 0xFF0B0E14);
        if (next > 0) {
            int lo = com.xtrip.golemgarage.entity.Veterancy.THRESHOLDS[rank];
            g.fill(x0 + 18, ry, x0 + 18 + Math.round(110f * (xp - lo) / (next - lo)), ry + 3, 0xFFFFC14A);
        } else {
            g.fill(x0 + 18, ry, x0 + 128, ry + 3, 0xFFFFC14A);
        }
        StringBuilder traits = new StringBuilder(I18n.get(golem.getPersonality().key()));
        for (var t : com.xtrip.golemgarage.entity.Veterancy.traits(golem)) {
            traits.append(traits.length() > 0 ? ", " : "").append(I18n.get(com.xtrip.golemgarage.entity.Veterancy.traitKey(t)));
        }
        if (traits.length() > 0) {
            g.drawCenteredString(font, fit(traits.toString(), 126), x0 + 73, ry + 6, 0xFFB8E0A0);
        }

        // Parts.
        int px = x0 + 146;
        g.drawString(font, I18n.get("screen.golemgarage.golem.parts"), px, y0 + 22, ACCENT);
        for (int i = 0; i < PartSlot.values().length; i++) {
            PartSlot slot = PartSlot.values()[i];
            int y = y0 + 32 + i * 30;
            g.fill(px, y, px + 148, y + 26, PANEL);
            PartInstance p = golem.getPart(slot);
            String slotName = I18n.get("golemgarage.slot." + slot.id());
            if (p == null) {
                g.drawString(font, I18n.get("screen.golemgarage.golem.slot_empty", slotName), px + 22, y + 4, DIM);
                g.drawString(font, fit(I18n.get("screen.golemgarage.golem.fit_hint"), 124), px + 22, y + 14, 0xFF5E6676);
                continue;
            }
            ItemStack stack = p.toStack();
            g.renderItem(stack, px + 3, y + 5);
            String label = fit(stack.getHoverName().getString(), 106);
            g.drawString(font, label, px + 22, y + 4, p.isBroken() ? 0xFFFF6B6B : TEXT);
            int barW = 98;
            int fill = Math.round(barW * p.condition());
            int col = p.isBroken() ? 0xFFFF4D4D : p.condition() < 0.5f ? 0xFFFFB13B : 0xFF59E07A;
            g.fill(px + 22, y + 16, px + 22 + barW, y + 19, 0xFF0B0E14);
            g.fill(px + 22, y + 16, px + 22 + fill, y + 19, col);
            if (p.oxidation() > 0 || p.waxed()) {
                g.drawString(font, p.waxed() ? I18n.get("screen.golemgarage.golem.wax") : I18n.get("screen.golemgarage.golem.ox", p.oxidation()), px + 124, y + 14, 0xFF5BC9A8);
            }
        }

        // Stats, status, log, links.
        int sx = x0 + 300;
        GolemStats st = golem.stats();
        g.drawString(font, I18n.get("screen.golemgarage.golem.stats"), sx, y0 + 22, ACCENT);
        int y = y0 + 32;
        bar(g, sx, y, I18n.get("screen.golemgarage.golem.health"), golem.getHealth(), golem.getMaxHealth(), 0xFFE0505A);
        y += 18;
        int cap = golem.readSyncedCapacity();
        if (cap > 0) {
            bar(g, sx, y, I18n.get("screen.golemgarage.golem.power"), golem.readSyncedPower(), cap, 0xFF5AB4FF);
        } else {
            g.drawString(font, I18n.get("screen.golemgarage.golem.no_core"), sx, y, DIM);
        }
        y += 18;
        line(g, sx, y, I18n.get("screen.golemgarage.golem.armor_dmg", golem.getArmorValue(), String.format("%.0f", st.attack)));
        y += 10;
        line(g, sx, y, I18n.get("screen.golemgarage.golem.speed_sight", Math.round(st.speed / GolemStats.BASE_SPEED * 100), Math.round(st.vision)));
        y += 10;
        line(g, sx, y, I18n.get("screen.golemgarage.golem.carry", golem.readUsedSlots(), st.carry) + (st.matchedSet ? "   " + I18n.get("screen.golemgarage.golem.set") : ""));
        y += 14;

        String status = golem.readSyncedStatus();
        boolean stuck = com.xtrip.golemgarage.golem.GolemText.isProblem(status);
        g.drawString(font, I18n.get("screen.golemgarage.golem.now"), sx, y, ACCENT);
        y += 10;
        for (var l : font.split(com.xtrip.golemgarage.golem.GolemText.show(status), 112)) {
            g.drawString(font, l, sx, y, stuck ? 0xFFFF7A6B : TEXT);
            y += 9;
            if (y > y0 + 150) {
                break;
            }
        }
        int active = golem.jobOrder().job() == com.xtrip.golemgarage.golem.GolemJob.CUSTOM ? golem.readActiveRule() : -1;
        if (active >= 0 && active < rules.size()) {
            g.drawString(font, font.plainSubstrByWidth(I18n.get("screen.golemgarage.golem.rule_active", active + 1), 112), sx, y, 0xFF8FE39A);
            y += 10;
        }
        List<String> log = golem.readSyncedLog();
        for (int i = log.size() - 1, n = 0; i >= 0 && n < 3 && y < y0 + 178; i--, n++) {
            g.drawString(font, font.plainSubstrByWidth("- " + com.xtrip.golemgarage.golem.GolemText.show(log.get(i)).getString(), 112), sx, y, 0xFF6E7890);
            y += 9;
        }
        // Modules.
        g.drawString(font, I18n.get("screen.golemgarage.golem.modules"), px, y0 + 184, ACCENT);
        var mods = golem.getModules();
        for (int i = 0; i < com.xtrip.golemgarage.golem.GolemModule.SOCKETS; i++) {
            int mx = px + i * 75;
            int my = y0 + 194;
            g.fill(mx, my, mx + 72, my + 20, PANEL);
            if (i < mods.size()) {
                var m = mods.get(i);
                ItemStack icon = new ItemStack(com.xtrip.golemgarage.item.ModItems.MODULES.get(m).get());
                g.renderItem(icon, mx + 2, my + 2);
                g.drawString(font, fit(I18n.get("module.golemgarage." + m.id), 38), mx + 20, my + 6,
                        0xFF000000 | m.color);
            } else {
                g.drawString(font, fit(I18n.get("screen.golemgarage.golem.empty_socket"), 64), mx + 6, my + 6, 0xFF5E6676);
            }
        }
        if (golem.jobOrder().job() != com.xtrip.golemgarage.golem.GolemJob.CUSTOM) {
            return; // a job's places are on the Job tab
        }
        int linkCount = 0;
        for (GolemLinkerItem.Mode m : GolemLinkerItem.Mode.MARKS) {
            if (golem.readSyncedLink(m) != null) {
                linkCount++;
            }
        }
        int ly = y0 + H - 30 - Math.max(2, linkCount) * 8;
        int lyStart = ly;
        for (GolemLinkerItem.Mode m : GolemLinkerItem.Mode.MARKS) {
            BlockPos p = golem.readSyncedLink(m);
            if (p != null) {
                g.drawString(font, fit(m.title().getString() + " " + p.toShortString(), 112), sx, ly, 0xFF000000 | m.color);
                ly += 8;
            }
        }
        if (ly == lyStart) {
            g.drawString(font, I18n.get("screen.golemgarage.golem.no_links"), sx, ly, 0xFF5E6676);
            g.drawString(font, I18n.get("screen.golemgarage.golem.use_linker"), sx, ly + 9, 0xFF5E6676);
        }
    }

    private String fit(String text, int width) {
        if (font.width(text) <= width) {
            return text;
        }
        return font.plainSubstrByWidth(text, width - font.width("...")) + "...";
    }

    private void bar(GuiGraphics g, int x, int y, String label, float value, float max, int color) {
        g.drawString(font, label + " " + Math.round(value) + "/" + Math.round(max), x, y, TEXT);
        int w = 112;
        int fill = max <= 0 ? 0 : Math.round(w * Math.min(1f, value / max));
        g.fill(x, y + 10, x + w, y + 14, 0xFF0B0E14);
        g.fill(x, y + 10, x + fill, y + 14, color);
    }

    private void line(GuiGraphics g, int x, int y, String text) {
        g.drawString(font, text, x, y, DIM);
    }

    // ================================================================= rules tab
    private RuleEditor editor;

    private RuleEditor editor() {
        if (editor == null) {
            editor = new RuleEditor(rules, () -> {
                dirty = true;
                rebuildWidgets();
            });
        }
        editor.onJob = golem.jobOrder().job() != com.xtrip.golemgarage.golem.GolemJob.CUSTOM;
        return editor;
    }

    private void initRules(int x0, int y0) {
        editor();
        int group = golem.getGroup();
        if (group > 0) {
            addRenderableWidget(Button.builder(Component.translatable("screen.golemgarage.golem.copy_group", group), b -> {
                PacketDistributor.sendToServer(new SetGolemRulesPayload(golem.getId(), GolemRule.toTag(rules)));
                PacketDistributor.sendToServer(new GolemActionPayload(golem.getId(), GolemActionPayload.COPY_RULES_TO_GROUP, 0));
                dirty = false;
                rebuildWidgets();
            }).bounds(x0 + W - 200, y0 + 6, 108, 16).tooltip(net.minecraft.client.gui.components.Tooltip.create(
                    Component.translatable("screen.golemgarage.golem.copy_group_tip", group))).build());
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (rulesTab && !advanced) {
            return super.mouseClicked(mx, my, button) || button == 0 && jobs.click(mx, my);
        }
        if (rulesTab && editor().pickerOpen()) {
            return editor().click(mx, my, button);
        }
        if (super.mouseClicked(mx, my, button)) {
            return true;
        }
        return rulesTab && editor().click(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (diaryTab && sy != 0) {
            diaryScroll = Math.max(0, Math.min(diaryMax, diaryScroll - (int) (sy * 14)));
            return true;
        }
        if (rulesTab && advanced && sy != 0) {
            return editor().scroll(mx, my, sy);
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE && rulesTab && advanced && editor().escape()) {
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    // ================================================================= frame
    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int x0 = x0();
        int y0 = y0();
        if (diaryTab) {
            renderDiary(g, x0, y0);
        } else if (!rulesTab) {
            renderStatus(g, x0, y0, mouseX, mouseY);
        }
        // Widgets on top of the panel contents.
        for (var child : children()) {
            if (child instanceof net.minecraft.client.gui.components.Renderable r) {
                r.render(g, mouseX, mouseY, partialTick);
            }
        }
        if (rulesTab && !advanced) {
            jobs.render(g, font, x0, y0, W, H, mouseX, mouseY);
        } else if (rulesTab) {
            boolean running = golem.jobOrder().job() == com.xtrip.golemgarage.golem.GolemJob.CUSTOM;
            editor().render(g, font, x0, y0, W, H, mouseX, mouseY, running || golem.ownRules() ? golem.readActiveRule() : -1, dirty);
            if (!running && !editor().pickerOpen() && rules.size() < 5) {
                var lines = font.split(Component.translatable("screen.golemgarage.job.rules_on_job", golem.jobOrder().job().title()), W - 40);
                int by = y0 + H - 30 - lines.size() * 10;
                g.fill(x0 + 10, by - 4, x0 + W - 10, by + lines.size() * 10 + 2, 0xF0302010);
                g.renderOutline(x0 + 10, by - 4, W - 20, lines.size() * 10 + 6, 0xFFFFC14A);
                for (int i = 0; i < lines.size(); i++) {
                    g.drawString(font, lines.get(i), x0 + 18, by + i * 10, 0xFFFFE27A);
                }
            }
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        int x0 = x0();
        int y0 = y0();
        g.fill(x0, y0, x0 + W, y0 + H, BG);
        g.renderOutline(x0, y0, W, H, EDGE);
        g.fill(x0 + 1, y0 + 1, x0 + W - 1, y0 + 2, 0xFF4F6AA0);
    }

    @Override
    public void onClose() {
        if (dirty) {
            PacketDistributor.sendToServer(new SetGolemRulesPayload(golem.getId(), GolemRule.toTag(rules)));
        }
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        if (!golem.isAlive() || minecraft == null || minecraft.player == null
                || golem.distanceToSqr(minecraft.player) > 20 * 20) {
            onClose();
        }
    }
}
