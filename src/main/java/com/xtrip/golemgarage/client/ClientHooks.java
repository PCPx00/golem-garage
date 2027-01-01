package com.xtrip.golemgarage.client;

import com.xtrip.golemgarage.entity.GolemEntity;
import net.minecraft.client.Minecraft;

/** Client-only entry points, kept out of common classes so servers never load Screen code. */
public final class ClientHooks {
    public static void openGolemScreen(GolemEntity golem) {
        Minecraft.getInstance().setScreen(new GolemScreen(golem));
    }

    public static void openLinker(net.minecraft.world.InteractionHand hand) {
        Minecraft.getInstance().setScreen(new LinkerScreen(hand));
    }

    public static void openTablet() {
        Minecraft.getInstance().setScreen(new TabletScreen());
    }

    public static void tabletData(com.xtrip.golemgarage.tablet.TabletPayloads.Data data) {
        TabletScreen.receive(data);
    }

    public static void openManual() {
        Minecraft.getInstance().setScreen(new com.xtrip.golemgarage.client.manual.ManualScreen());
    }

    private ClientHooks() {
    }

    public static void openGaragePlanner(net.minecraft.core.BlockPos pos) {
        net.minecraft.client.Minecraft.getInstance().setScreen(new GaragePlannerScreen(pos));
    }

    public static void openRaceBoard(net.minecraft.core.BlockPos pos) {
        Minecraft.getInstance().setScreen(new RaceBoardScreen(pos));
    }

    public static void openArena(net.minecraft.core.BlockPos pos) {
        Minecraft.getInstance().setScreen(new ArenaScreen(pos));
    }

    public static void openRival(com.xtrip.golemgarage.rival.RivalPayloads.Open info) {
        Minecraft.getInstance().setScreen(new RivalScreen(info));
    }

    public static void openCrewBoard(net.minecraft.core.BlockPos pos) {
        Minecraft.getInstance().setScreen(new CrewBoardScreen(pos));
    }

    public static void diary(com.xtrip.golemgarage.network.DiaryPayload p) {
        if (Minecraft.getInstance().screen instanceof GolemScreen s) {
            s.receiveDiary(p);
        }
    }

    public static void storm(boolean on) {
        DustFog.set(on);
    }
}
