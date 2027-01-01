package com.xtrip.golemgarage.client;

import com.xtrip.golemgarage.entity.GolemEntity;
import com.xtrip.golemgarage.rival.RivalCrew;
import com.xtrip.golemgarage.rival.RivalData;
import com.xtrip.golemgarage.rival.RivalPayloads;
import com.xtrip.golemgarage.rival.Rivals;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Talking to a rival crew's boss: what they think of you, and what you can do about it. */
public class RivalScreen extends Screen {
    private static final int W = 260, H = 184;
    private static final String[] KEYS = {"trade", "race", "duel", "insult", "raceway"};
    private final RivalPayloads.Open info;
    private final RivalCrew crew;

    public RivalScreen(RivalPayloads.Open info) {
        super(RivalCrew.of(info.crew()).title());
        this.info = info;
        this.crew = RivalCrew.of(info.crew());
    }

    @Override
    protected void init() {
        int x0 = (width - W) / 2, y0 = (height - H) / 2;
        for (int i = 0; i < 5; i++) {
            int a = new int[]{Rivals.TRADE, Rivals.RACE, Rivals.RACEWAY, Rivals.DUEL, Rivals.INSULT}[i];
            addRenderableWidget(Button.builder(Component.translatable("screen.golemgarage.rival." + KEYS[a], Rivals.STAKE), x -> {
                onClose();
                PacketDistributor.sendToServer(new RivalPayloads.Choose(info.entity(), a));
            }).bounds(x0 + 122, y0 + 50 + i * 24, 128, 20).tooltip(Tooltip.create(Component.translatable("screen.golemgarage.rival." + KEYS[a] + ".tip", Rivals.STAKE))).build());
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        super.renderBackground(g, mx, my, partial);
        int x0 = (width - W) / 2, y0 = (height - H) / 2;
        g.fill(x0, y0, x0 + W, y0 + H, 0xF0141210);
        g.renderOutline(x0, y0, W, H, 0xFF000000 | crew.color);
        g.fill(x0 + 8, y0 + 26, x0 + 114, y0 + H - 8, 0xFF0B0C10);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        int x0 = (width - W) / 2, y0 = (height - H) / 2;
        g.drawCenteredString(font, title, x0 + W / 2, y0 + 9, 0xFFFFFFFF);
        if (minecraft != null && minecraft.level != null && minecraft.level.getEntity(info.entity()) instanceof GolemEntity boss) {
            GuiPreview.render(g, x0 + 10, y0 + 28, x0 + 112, y0 + H - 34, 26, mx, my, boss);
        }
        int rep = info.rep();
        String mood = rep <= RivalData.FOE ? "foe" : rep >= RivalData.FRIEND ? "friend" : rep < 0 ? "cold" : "fair";
        g.drawCenteredString(font, I18n.get("screen.golemgarage.rival.mood." + mood), x0 + 61, y0 + H - 30, 0xFFE6ECF4);
        g.fill(x0 + 16, y0 + H - 18, x0 + 106, y0 + H - 14, 0xFF2A2A30);
        int mid = x0 + 61, w = Math.round(45f * rep / 100);
        g.fill(Math.min(mid, mid + w), y0 + H - 18, Math.max(mid, mid + w), y0 + H - 14, rep < 0 ? 0xFFFF5A4A : 0xFF59E07A);
        g.fill(mid, y0 + H - 20, mid + 1, y0 + H - 12, 0xFFFFFFFF);
        int y = y0 + 28;
        for (var l : font.split(Component.translatable("golemgarage.rival." + crew.id() + ".hello"), 130)) {
            g.drawString(font, l, x0 + 122, y, 0xFFC8C0B0);
            y += 10;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
