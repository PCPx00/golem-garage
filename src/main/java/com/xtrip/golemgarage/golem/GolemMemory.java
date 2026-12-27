package com.xtrip.golemgarage.golem;

import com.xtrip.golemgarage.entity.GolemEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What a golem remembers: a nickname, a diary of the days that mattered, scars from the fights it nearly lost, and
 * which other golems it likes or can't stand. It travels with the golem in its item, its Garage and on trips.
 */
public final class GolemMemory {
    public static final int MAX_DIARY = 40, MAX_SCARS = 5, FRIEND = 30, RIVAL = -20;
    private static final String[] NICKS = {"Bolt", "Nugget", "Sprocket", "Gizmo", "Clank", "Rivet", "Cog", "Tin", "Scrap", "Dozer",
            "Widget", "Moxie", "Diesel", "Pip", "Hinge", "Ratchet", "Copper", "Gasket", "Biscuit", "Tank", "Piston", "Juno", "Brick",
            "Otto", "Fender", "Axle", "Pepper", "Smudge", "Beacon", "Crank"};

    private String nick = "";
    private int born = -1;
    private int scars;
    private final List<CompoundTag> diary = new ArrayList<>();
    private final CompoundTag counts = new CompoundTag();
    private final Map<UUID, CompoundTag> bonds = new HashMap<>();
    private int lastScar = -2400;

    private static int day(GolemEntity g) {
        return (int) (g.level().getDayTime() / 24000) + 1;
    }

    /** A golem's first day: it gets a nickname and opens its diary. */
    public void begin(GolemEntity g) {
        if (born < 0) {
            born = day(g);
            nick = NICKS[Math.floorMod(g.getUUID().hashCode(), NICKS.length)];
            note(g, "born", "");
        }
    }

    public String nick() {
        return nick;
    }

    /** Client: the nickname as synced. */
    public void setNick(String n) {
        nick = n;
    }

    public int scars() {
        return scars;
    }

    public void setScars(int n) {
        scars = n;
    }

    /** Its name: the one you gave it, or its nickname. */
    public static String nameOf(GolemEntity g) {
        return g.hasCustomName() && g.getCustomName() != null ? g.getCustomName().getString()
                : g.memory().nick.isEmpty() ? g.getName().getString() : g.memory().nick;
    }

    /** Writes a line in the diary. An argument starting with @ is a translation key. */
    public void note(GolemEntity g, String key, String arg) {
        if (g.level().isClientSide || g.isRogue()) {
            return;
        }
        CompoundTag t = new CompoundTag();
        t.putInt("D", day(g));
        t.putString("K", key);
        t.putString("A", arg);
        if (!diary.isEmpty() && diary.get(diary.size() - 1).equals(t)) {
            return;
        }
        diary.add(t);
        while (diary.size() > MAX_DIARY) {
            diary.remove(1); // the first line, its first day, stays
        }
    }

    public int count(String what) {
        return counts.getInt(what);
    }

    /** Counts something, and notes the first time and round numbers. */
    public void count(String what, GolemEntity g) {
        int n = counts.getInt(what) + 1;
        counts.putInt(what, n);
        if (n == 1 || n == 10 || n == 50 || n % 100 == 0) {
            note(g, what + (n == 1 ? "_first" : ""), n == 1 ? "" : String.valueOf(n));
        }
    }

    private static String nameKey(Entity e) {
        return e.hasCustomName() && e.getCustomName() != null ? e.getCustomName().getString() : "@" + e.getType().getDescriptionId();
    }

    public void killed(GolemEntity g, LivingEntity dead) {
        if (dead instanceof GolemEntity o && o.isBoss() || dead.getMaxHealth() >= 150) {
            note(g, "boss", nameKey(dead));
        }
        count("kills", g);
    }

    /** A hit that left it close to breaking down leaves a scar. */
    public void closeCall(GolemEntity g, @Nullable Entity attacker) {
        if (g.tickCount - lastScar < 2400) {
            return;
        }
        lastScar = g.tickCount;
        note(g, attacker == null ? "scar_alone" : "scar", attacker == null ? "" : nameKey(attacker));
        if (scars < MAX_SCARS) {
            scars++;
            g.refresh();
        }
    }

    // =================================================================== friends and rivals
    public int bond(UUID other) {
        CompoundTag t = bonds.get(other);
        return t == null ? 0 : t.getInt("N");
    }

    public void feel(GolemEntity g, GolemEntity other, int by) {
        CompoundTag t = bonds.computeIfAbsent(other.getUUID(), k -> new CompoundTag());
        int was = t.getInt("N"), now = Math.max(-100, Math.min(100, was + by));
        t.putInt("N", now);
        t.putString("Name", nameOf(other));
        if (was < FRIEND && now >= FRIEND) {
            note(g, "friend", nameOf(other));
        } else if (was > RIVAL && now <= RIVAL) {
            note(g, "rival", nameOf(other));
        }
        if (bonds.size() > 24) {
            // Forget whoever matters least.
            bonds.entrySet().stream().min(java.util.Comparator.comparingInt(e -> Math.abs(e.getValue().getInt("N"))))
                    .ifPresent(e -> bonds.remove(e.getKey()));
        }
    }

    /** Every half minute golems of one owner that stand together grow closer. Some pairs just don't get on. */
    public void socialize(GolemEntity g) {
        List<GolemEntity> near = g.level().getEntitiesOfClass(GolemEntity.class, g.getBoundingBox().inflate(7),
                o -> o != g && o.isAlive() && !o.isRogue() && java.util.Objects.equals(o.getOwnerUuid(), g.getOwnerUuid()));
        for (int i = 0; i < Math.min(3, near.size()); i++) {
            GolemEntity o = near.get(i);
            boolean clash = Math.floorMod(g.getUUID().hashCode() ^ o.getUUID().hashCode(), 7) == 0;
            boolean fight = g.getTarget() != null && g.getTarget() == o.getTarget();
            feel(g, o, fight ? 3 : clash ? -1 : 1);
        }
    }

    /** +10% damage beside a friend, and rivals won't be outdone either. */
    public float courage(GolemEntity g) {
        if (bonds.isEmpty()) {
            return 1f;
        }
        for (GolemEntity o : g.level().getEntitiesOfClass(GolemEntity.class, g.getBoundingBox().inflate(12), o -> o != g && o.isAlive() && !o.isRogue())) {
            int b = bond(o.getUUID());
            if (b >= FRIEND || b <= RIVAL) {
                return 1.1f;
            }
        }
        return 1f;
    }

    // =================================================================== the diary page
    /** What the diary tab shows: counts, the strongest bonds and every line. */
    public CompoundTag page() {
        CompoundTag t = save();
        t.remove("Bonds");
        ListTag b = new ListTag();
        bonds.values().stream().filter(x -> Math.abs(x.getInt("N")) >= 10)
                .sorted(java.util.Comparator.comparingInt((CompoundTag x) -> -Math.abs(x.getInt("N")))).limit(6).forEach(x -> b.add(x.copy()));
        t.put("Bonds", b);
        return t;
    }

    public static Component line(CompoundTag t) {
        String a = t.getString("A");
        Component arg = a.startsWith("@") ? Component.translatable(a.substring(1)) : Component.literal(a);
        return Component.translatable("golemgarage.diary." + t.getString("K"), arg);
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("Nick", nick);
        t.putInt("Born", born);
        t.putInt("Scars", scars);
        t.put("Counts", counts.copy());
        ListTag d = new ListTag();
        diary.forEach(x -> d.add(x.copy()));
        t.put("Diary", d);
        CompoundTag b = new CompoundTag();
        bonds.forEach((id, x) -> b.put(id.toString(), x.copy()));
        t.put("Bonds", b);
        return t;
    }

    public void load(CompoundTag t) {
        nick = t.getString("Nick");
        born = t.contains("Born") ? t.getInt("Born") : -1;
        scars = t.getInt("Scars");
        for (String k : new ArrayList<>(counts.getAllKeys())) {
            counts.remove(k);
        }
        counts.merge(t.getCompound("Counts"));
        diary.clear();
        for (Tag x : t.getList("Diary", Tag.TAG_COMPOUND)) {
            diary.add(((CompoundTag) x).copy());
        }
        bonds.clear();
        CompoundTag b = t.getCompound("Bonds");
        for (String k : b.getAllKeys()) {
            bonds.put(UUID.fromString(k), b.getCompound(k).copy());
        }
    }
}
