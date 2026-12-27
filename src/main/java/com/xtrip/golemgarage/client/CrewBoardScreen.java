package com.xtrip.golemgarage.client;

import com.xtrip.golemgarage.crew.CrewBoardBlockEntity;
import com.xtrip.golemgarage.network.BoardPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** The Crew Board: which group works here, how far, at what, and who is doing what right now. */
public class CrewBoardScreen extends Screen {
    private static final int W = 280, H = 200;
    private static final int[] JOBS = {CrewBoardBlockEntity.FARM, CrewBoardBlockEntity.HAUL, CrewBoardBlockEntity.GUARD};
    private static final String[] JOB_KEYS = {"farm", "haul", "guard"};
    private final BlockPos pos;
    private int seen = -1;

    public CrewBoardScreen(BlockPos pos) {
        super(Component.translatable("block.golemgarage.crew_board"));
        this.pos = pos;
    }

    private CrewBoardBlockEntity board() {
        var level = Minecraft.getInstance().level;
        return level != null && level.getBlockEntity(pos) instanceof CrewBoardBlockEntity b ? b : null;
    }

    private void send(int action, int arg) {
        PacketDistributor.sendToServer(new BoardPayload(pos, action, arg));
    }

    @Override
    protected void init() {
        CrewBoardBlockEntity b = board();
        if (b == null) {
            return;
        }
        int x0 = (width - W) / 2, y0 = (height - H) / 2;
        for (int i = 0; i < 3; i++) {
            int job = JOBS[i];
            addRenderableWidget(Button.builder(Component.translatable("screen.golemgarage.crew." + JOB_KEYS[i],
                    Component.translatable(b.does(job) ? "options.on" : "options.off")), x -> send(CrewBoardBlockEntity.TOGGLE, job))
                    .bounds(x0 + 10, y0 + 30 + i * 22, 118, 18).tooltip(Tooltip.create(Component.translatable("screen.golemgarage.crew." + JOB_KEYS[i] + ".tip"))).build());
        }
        for (int i = 0; i < 2; i++) {
            int action = i == 0 ? CrewBoardBlockEntity.GROUP : CrewBoardBlockEntity.REACH;
            addRenderableWidget(Button.builder(Component.literal("-"), x -> send(action, -1)).bounds(x0 + 10, y0 + 100 + i * 22, 18, 18).build());
            addRenderableWidget(Button.builder(Component.literal("+"), x -> send(action, 1)).bounds(x0 + 110, y0 + 100 + i * 22, 18, 18).build());
        }
    }

    @Override
    public void tick() {
        CrewBoardBlockEntity b = board();
        if (b == null || minecraft.player.distanceToSqr(pos.getCenter()) > 100) {
            onClose();
            return;
        }
        int now = (b.does(1) ? 1 : 0) | (b.does(2) ? 2 : 0) | (b.does(4) ? 4 : 0);
        if (now != seen) {
            seen = now;
            rebuildWidgets();
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        super.renderBackground(g, mx, my, partial);
        int x0 = (width - W) / 2, y0 = (height - H) / 2;
        g.fill(x0, y0, x0 + W, y0 + H, 0xF01A1410);
        g.renderOutline(x0, y0, W, H, 0xFF8A6A40);
        g.fill(x0 + 136, y0 + 24, x0 + W - 8, y0 + H - 8, 0xFFE8DCC0);
        g.renderOutline(x0 + 136, y0 + 24, W - 144, H - 32, 0xFF8A6A40);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        CrewBoardBlockEntity b = board();
        if (b == null) {
            return;
        }
        int x0 = (width - W) / 2, y0 = (height - H) / 2;
        g.drawCenteredString(font, title, x0 + W / 2, y0 + 9, 0xFFFFC14A);
        g.drawCenteredString(font, I18n.get("screen.golemgarage.crew.group", b.group()), x0 + 69, y0 + 105, 0xFFE6ECF4);
        g.drawCenteredString(font, I18n.get("screen.golemgarage.crew.reach", b.reach()), x0 + 69, y0 + 127, 0xFFE6ECF4);
        int y = y0 + 148;
        for (var l : font.split(Component.translatable(b.problem().isEmpty() ? "screen.golemgarage.crew.help" : "screen.golemgarage.crew.problem." + b.problem(),
                b.group()), 120)) {
            g.drawString(font, l, x0 + 10, y, b.problem().isEmpty() ? 0xFF9A8A70 : 0xFFFF8A6A);
            y += 10;
        }
        y = y0 + 30;
        g.drawString(font, I18n.get("screen.golemgarage.crew.roster", b.roster().size()), x0 + 142, y, 0xFF9A3A20, false);
        for (int i = 0; i < Math.min(11, b.roster().size()); i++) {
            var t = b.roster().getCompound(i);
            y += 12;
            g.drawString(font, font.plainSubstrByWidth(t.getString("N"), 62), x0 + 142, y, 0xFF3A2A1A, false);
            g.drawString(font, I18n.get("golemgarage.crew.role." + t.getString("R")), x0 + 208, y, 0xFF5A6A2A, false);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
