package com.xtrip.golemgarage.client;

import com.xtrip.golemgarage.network.BoardPayload;
import com.xtrip.golemgarage.race.ArenaBellBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Comparator;

/** The Arena Bell: a quick bout, or a cup with betting and a league table. */
public class ArenaScreen extends Screen {
    private static final int W = 300, H = 206;
    private final BlockPos pos;
    private int seen = -1;

    public ArenaScreen(BlockPos pos) {
        super(Component.translatable("block.golemgarage.arena_bell"));
        this.pos = pos;
    }

    private ArenaBellBlockEntity bell() {
        var level = Minecraft.getInstance().level;
        return level != null && level.getBlockEntity(pos) instanceof ArenaBellBlockEntity b ? b : null;
    }

    private void send(int action, int arg) {
        PacketDistributor.sendToServer(new BoardPayload(pos, action, arg));
    }

    @Override
    protected void init() {
        ArenaBellBlockEntity b = bell();
        if (b == null) {
            return;
        }
        int x0 = (width - W) / 2, y0 = (height - H) / 2;
        if (b.phase() == ArenaBellBlockEntity.IDLE) {
            addRenderableWidget(Button.builder(Component.translatable("screen.golemgarage.arena.spar"), x -> {
                send(ArenaBellBlockEntity.SPAR, 0);
                onClose();
            }).bounds(x0 + 10, y0 + 26, 86, 18).build());
            addRenderableWidget(Button.builder(Component.translatable("screen.golemgarage.arena.cup"), x -> send(ArenaBellBlockEntity.CUP, 0))
                    .bounds(x0 + 100, y0 + 26, 86, 18).build());
        } else if (b.phase() == ArenaBellBlockEntity.BETTING) {
            addRenderableWidget(Button.builder(Component.translatable("screen.golemgarage.arena.begin"), x -> send(ArenaBellBlockEntity.BEGIN, 0))
                    .bounds(x0 + 100, y0 + 26, 86, 18).build());
            for (int i = 0; i < b.entrants().size(); i++) {
                int on = i;
                addRenderableWidget(Button.builder(Component.translatable("screen.golemgarage.arena.bet", ArenaBellBlockEntity.BET_SIZE),
                        x -> send(ArenaBellBlockEntity.BET, on)).bounds(x0 + 140, y0 + 60 + i * 17, 46, 15).build());
            }
        }
    }

    @Override
    public void tick() {
        ArenaBellBlockEntity b = bell();
        if (b == null || minecraft.player.distanceToSqr(pos.getCenter()) > 100) {
            onClose();
            return;
        }
        int now = b.phase() * 100 + b.entrants().size();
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
        g.renderOutline(x0, y0, W, H, 0xFFC8922A);
        g.fill(x0 + 194, y0 + 24, x0 + W - 8, y0 + H - 8, 0xFF241A12);
        g.renderOutline(x0 + 194, y0 + 24, W - 202, H - 32, 0xFF6A4A20);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        ArenaBellBlockEntity b = bell();
        if (b == null) {
            return;
        }
        int x0 = (width - W) / 2, y0 = (height - H) / 2;
        g.drawCenteredString(font, title, x0 + W / 2, y0 + 9, 0xFFFFC14A);
        if (b.phase() == ArenaBellBlockEntity.IDLE) {
            int y = y0 + 54;
            for (var l : font.split(Component.translatable("screen.golemgarage.arena.help"), 174)) {
                g.drawString(font, l, x0 + 10, y, 0xFFB0A488);
                y += 10;
            }
        } else {
            g.drawString(font, b.phase() == ArenaBellBlockEntity.BETTING ? I18n.get("screen.golemgarage.arena.starts", b.timer() / 20)
                    : I18n.get("screen.golemgarage.arena.running"), x0 + 10, y0 + 31, 0xFFFFE27A);
            for (int i = 0; i < b.entrants().size(); i++) {
                var t = b.entrants().getCompound(i);
                int y = y0 + 64 + i * 17;
                boolean out = t.getBoolean("Out");
                g.drawString(font, font.plainSubstrByWidth(t.getString("N"), 74), x0 + 10, y, out ? 0xFF6A5A4A : 0xFFE6ECF4);
                g.drawString(font, String.format(java.util.Locale.ROOT, "x%.1f", b.odds(i)), x0 + 86, y, out ? 0xFF6A5A4A : 0xFF8FE39A);
                int mine = minecraft.player == null ? 0 : b.betOf(minecraft.player.getUUID(), i);
                if (mine > 0) {
                    g.drawString(font, String.valueOf(mine), x0 + 118, y, 0xFF59E07A);
                }
            }
        }
        g.drawString(font, I18n.get("screen.golemgarage.arena.table"), x0 + 200, y0 + 29, 0xFFFFC14A);
        int y = y0 + 42;
        var names = b.table().getAllKeys().stream().sorted(Comparator.comparingInt(n -> -b.table().getInt(n))).limit(10).toList();
        for (String n : names) {
            g.drawString(font, font.plainSubstrByWidth(n, 66), x0 + 200, y, 0xFFE6ECF4);
            String p = String.valueOf(b.table().getInt(n));
            g.drawString(font, p, x0 + W - 14 - font.width(p), y, 0xFFFFE27A);
            y += 13;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
