package com.xtrip.golemgarage.golem;

import net.minecraft.network.chat.Component;

import java.util.Locale;

/** The on/off switches a job can have. Each job offers a few of them. */
public enum JobSwitch {
    PROTECT, FIGHT, PICK_UP, NIGHT, PATROL, WITH_ME, RAIN, REPAIR;

    public int bit() {
        return 1 << ordinal();
    }

    public Component title() {
        return Component.translatable("golemgarage.switch." + name().toLowerCase(Locale.ROOT));
    }

    public Component help() {
        return Component.translatable("golemgarage.switch." + name().toLowerCase(Locale.ROOT) + ".help");
    }
}
