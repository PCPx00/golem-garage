package com.xtrip.golemgarage.client;

import com.xtrip.golemgarage.network.BoardPayload;
import com.xtrip.golemgarage.race.Race;
import com.xtrip.golemgarage.race.RaceBoardBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** The Race Board: laps, rivals and stake, a map of the track, and the best time. */
public class RaceBoardScreen extends Screen {
    private static final int W = 290, H = 180;
    private final BlockPos pos;

    public RaceBoardScreen(BlockPos pos) {
        super(Component.translatable("block.golemgarage.race_board"));
        this.pos = pos;
    }

    private RaceBoardBlockEntity board() {
        var level = Minecraft.getInstance().level;
        return level != null && level.getBlockEntity(pos) instanceof RaceBoardBlockEntity b ? b : null;
    }

    private void send(int action, int arg) {
        PacketDistributor.sendToServer(new BoardPayload(pos, action, arg));
    }

    @Override
    protected void init() {
        int x0 = (width - W) / 2, y0 = (height - H) / 2;
        for (int i = 0; i < 3; i++) {
            int a = i;
            addRenderableWidget(Button.builder(Component.literal("-"), x -> send(a, -1)).bounds(x0 + 10, y0 + 28 + i * 22, 18, 18).build());
            addRenderableWidget(Button.builder(Component.literal("+"), x -> send(a, 1)).bounds(x0 + 112, y0 + 28 + i * 22, 18, 18).build());
        }
        addRenderableWidget(Button.builder(Component.translatable("screen.golemgarage.race.start"), x -> {
            send(RaceBoardBlockEntity.START, 0);
            onClose();
        }).bounds(x0 + 10, y0 + 98, 120, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.golemgarage.race.clear"), x -> send(RaceBoardBlockEntity.CLEAR, 0))
                .bounds(x0 + 10, y0 + H - 26, 120, 16).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.golemgarage.race.raceway"), x -> {
            send(RaceBoardBlockEntity.RACEWAY, 0);
            onClose();
        }).bounds(x0 + W - 128, y0 + 4, 120, 16).tooltip(net.minecraft.client.gui.components.Tooltip.create(
                Component.translatable("screen.golemgarage.race.raceway.tip"))).build());
    }

    @Override
    public void tick() {
        if (board() == null || minecraft.player.distanceToSqr(pos.getCenter()) > 100) {
            onClose();
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        super.renderBackground(g, mx, my, partial);
        int x0 = (width - W) / 2, y0 = (height - H) / 2;
        g.fill(x0, y0, x0 + W, y0 + H, 0xF0141A22);
        g.renderOutline(x0, y0, W, H, 0xFFE0A030);
        g.fill(x0 + 140, y0 + 24, x0 + W - 8, y0 + H - 24, 0xFF2A2620);
        g.renderOutline(x0 + 140, y0 + 24, W - 148, H - 48, 0xFF6A5A40);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        RaceBoardBlockEntity b = board();
        if (b == null) {
            return;
        }
        int x0 = (width - W) / 2, y0 = (height - H) / 2;
        g.drawCenteredString(font, title, x0 + 70, y0 + 9, 0xFFFFC14A);
        g.drawCenteredString(font, I18n.get("screen.golemgarage.race.laps", b.laps()), x0 + 70, y0 + 33, 0xFFE6ECF4);
        g.drawCenteredString(font, I18n.get("screen.golemgarage.race.rivals", b.rivals()), x0 + 70, y0 + 55, 0xFFE6ECF4);
        g.drawCenteredString(font, I18n.get("screen.golemgarage.race.stake", b.stake()), x0 + 70, y0 + 77, 0xFFE6ECF4);
        int y = y0 + 122;
        for (var l : font.split(Component.translatable(b.flags().size() < 3 ? "screen.golemgarage.race.help" : "screen.golemgarage.race.ready"), 122)) {
            g.drawString(font, l, x0 + 10, y, 0xFF9A9080);
            y += 9;
        }
        g.drawString(font, b.best() > 0 ? I18n.get("screen.golemgarage.race.best", Race.time(b.best()), b.bestName())
                : I18n.get("screen.golemgarage.race.no_best"), x0 + 142, y0 + H - 18, 0xFF5FE8FF);
        // The track from above.
        int cx = x0 + 140 + (W - 148) / 2, cy = y0 + 24 + (H - 48) / 2;
        int x1 = pos.getX(), x2 = x1, z1 = pos.getZ(), z2 = z1;
        for (BlockPos p : b.flags()) {
            x1 = Math.min(x1, p.getX());
            x2 = Math.max(x2, p.getX());
            z1 = Math.min(z1, p.getZ());
            z2 = Math.max(z2, p.getZ());
        }
        double far = Math.max(8, Math.max(x2 - x1, z2 - z1) / 2.0), mx0 = (x1 + x2) / 2.0, mz0 = (z1 + z2) / 2.0;
        double s = 56 / far;
        BlockPos from = pos;
        for (int i = 0; i <= b.flags().size() && !b.flags().isEmpty(); i++) {
            BlockPos to = i < b.flags().size() ? b.flags().get(i) : b.flags().get(0);
            for (int k = 0; k <= 24; k++) {
                double t = k / 24.0;
                int x = cx + (int) ((from.getX() + (to.getX() - from.getX()) * t - mx0) * s);
                int z = cy + (int) ((from.getZ() + (to.getZ() - from.getZ()) * t - mz0) * s);
                g.fill(x, z, x + 2, z + 2, i == 0 ? 0xFF5A5040 : 0xFFB8A070);
            }
            from = to;
        }
        for (int i = 0; i < b.flags().size(); i++) {
            BlockPos p = b.flags().get(i);
            int x = cx + (int) ((p.getX() - mx0) * s), z = cy + (int) ((p.getZ() - mz0) * s);
            g.fill(x - 2, z - 2, x + 3, z + 3, 0xFFFF7A2A);
            g.drawString(font, String.valueOf(i + 1), x + 4, z - 4, 0xFFFFE27A);
        }
        int hx = cx + (int) ((pos.getX() - mx0) * s), hz = cy + (int) ((pos.getZ() - mz0) * s);
        g.fill(hx - 2, hz - 2, hx + 3, hz + 3, 0xFF6CFF8A);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
