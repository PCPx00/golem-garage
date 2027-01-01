package com.xtrip.golemgarage.race;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.xtrip.golemgarage.GolemGarage;
import com.xtrip.golemgarage.deco.DecoBlocks;
import com.xtrip.golemgarage.deco.OilDrumBlock;
import com.xtrip.golemgarage.deco.TyreStackBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.Mth;
import net.minecraft.util.random.WeightedRandomList;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Builds the wasteland the crews race across: open flats, wrecks and bones, a gate of scrap, and striped mesas round it all. */
public class RacewayGenerator extends ChunkGenerator {
    public static final DeferredRegister<MapCodec<? extends ChunkGenerator>> GENERATORS =
            DeferredRegister.create(Registries.CHUNK_GENERATOR, GolemGarage.MOD_ID);
    public static final MapCodec<RacewayGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(g -> g.biomeSource)).apply(i, RacewayGenerator::new));

    static {
        GENERATORS.register("raceway", () -> CODEC);
    }

    private static final int TOP = 128;
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    /** The stripes in the rock, by height. */
    private static final Block[] BANDS = {Blocks.TERRACOTTA, Blocks.TERRACOTTA, Blocks.ORANGE_TERRACOTTA, Blocks.ORANGE_TERRACOTTA, Blocks.TERRACOTTA,
            Blocks.YELLOW_TERRACOTTA, Blocks.TERRACOTTA, Blocks.BROWN_TERRACOTTA, Blocks.BROWN_TERRACOTTA, Blocks.ORANGE_TERRACOTTA, Blocks.TERRACOTTA,
            Blocks.RED_TERRACOTTA, Blocks.RED_TERRACOTTA, Blocks.ORANGE_TERRACOTTA, Blocks.WHITE_TERRACOTTA, Blocks.LIGHT_GRAY_TERRACOTTA,
            Blocks.ORANGE_TERRACOTTA, Blocks.ORANGE_TERRACOTTA, Blocks.TERRACOTTA, Blocks.YELLOW_TERRACOTTA, Blocks.ORANGE_TERRACOTTA, Blocks.RED_TERRACOTTA,
            Blocks.TERRACOTTA, Blocks.BROWN_TERRACOTTA};

    public RacewayGenerator(BiomeSource source) {
        super(source);
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    // =================================================================== the shape of the land
    private static double hash(int x, int z, int seed) {
        long h = x * 374761393L + z * 668265263L + seed * 1274126177L;
        h = (h ^ h >>> 13) * 1274126177L;
        return ((h ^ h >>> 16) & 0xFFFFFF) / (double) 0xFFFFFF;
    }

    private static double noise(double x, double z, int seed) {
        int x0 = Mth.floor(x), z0 = Mth.floor(z);
        double u = Mth.smoothstep(x - x0), v = Mth.smoothstep(z - z0);
        return Mth.lerp2(u, v, hash(x0, z0, seed), hash(x0 + 1, z0, seed), hash(x0, z0 + 1, seed), hash(x0 + 1, z0 + 1, seed));
    }

    /** The top solid block of the ground at a spot: open flats with low dunes along the run, striped mesas beyond. */
    private static int surface(int x, int z) {
        int lx = RacewayTrack.local(x);
        double d = RacewayTrack.dist(lx, z);
        int base = RacewayTrack.base(lx, z);
        if (camp(lx, z)) {
            return base;
        }
        int low = d < 7 ? 0 : (int) Math.round(1.7 * noise(x / 10.0, z / 10.0, 5) * Mth.clamp((d - 7) / 5, 0, 1));
        double edge = 27 + 17 * noise(x / 17.0, z / 17.0, 3);
        if (d <= edge) {
            return base + low;
        }
        // Mesas: tall where the big noise is high, in steps, with dunes between them.
        double big = noise(x / 46.0, z / 46.0, 1) * 0.72 + noise(x / 19.0, z / 19.0, 2) * 0.28;
        double dunes = 3 * noise(x / 14.0, z / 14.0, 5);
        double mesa = Mth.smoothstep(Mth.clamp((big - 0.44) / 0.16, 0, 1)) * (17 + 15 * noise(x / 60.0, z / 60.0, 4))
                + Mth.smoothstep(Mth.clamp((big - 0.62) / 0.10, 0, 1)) * 12;
        double rise = Mth.clamp((d - edge) / 12, 0, 1);
        double wall = Mth.clamp((d - edge - 30) / 40, 0, 1) * 10;
        int h = (int) Math.round((mesa + dunes + wall) * rise);
        return Math.min(TOP - 2, base + Math.max(low, h - (h > 4 ? h % 3 == 1 ? 1 : 0 : 0)));
    }

    /** The camp beside the start, where people come to watch. */
    private static boolean camp(int lx, int z) {
        return lx >= -78 && lx <= -12 && z >= 109 && z <= 120;
    }

    private static BlockState rock(int x, int y, int z) {
        int wobble = (int) (noise(x / 30.0, z / 30.0, 9) * 3);
        return BANDS[Math.floorMod(y + wobble, BANDS.length)].defaultBlockState();
    }

    /** Rust, junk and old timber: what anything out here is knocked together from. */
    private static BlockState scrap(int x, int y, int z) {
        double r = hash(x + y * 57, z - y * 31, 41);
        return (r < 0.26 ? Blocks.WAXED_EXPOSED_CUT_COPPER : r < 0.30 ? Blocks.WAXED_WEATHERED_CUT_COPPER : r < 0.52 ? Blocks.WAXED_EXPOSED_COPPER : r < 0.64 ? Blocks.BROWN_TERRACOTTA
                : r < 0.74 ? Blocks.SPRUCE_PLANKS : r < 0.84 ? Blocks.STRIPPED_DARK_OAK_LOG : r < 0.92 ? Blocks.POLISHED_BASALT : Blocks.BLACK_TERRACOTTA).defaultBlockState();
    }

    private static BlockState drum(boolean lit) {
        return DecoBlocks.OIL_DRUMS.get("rust").get().defaultBlockState().setValue(OilDrumBlock.LIT, lit);
    }

    private static BlockState tyres(int n) {
        return DecoBlocks.TYRE_STACK.get().defaultBlockState().setValue(TyreStackBlock.TYRES, n);
    }

    private static BlockState ground(int x, int y, int z, int top) {
        int lx = RacewayTrack.local(x), i = RacewayTrack.near(lx, z);
        double d = RacewayTrack.dist(lx, z);
        if (y == top && d < 48) {
            double r = hash(x, z, 11);
            int past = Math.floorMod(i - RacewayTrack.START, RacewayTrack.points());
            if (past < 2 && d < 10 && r > 0.3) {
                return Blocks.CALCITE.defaultBlockState(); // a line of chalk, half blown away
            }
            // Wheel ruts, wandering and crossing where others have driven.
            double s = RacewayTrack.side(lx, z, i) > 0 ? d : -d;
            for (int k = 0; k < 3; k++) {
                double wander = (noise(i / (17.0 + 9 * k), 3.5 + k * 20, 50 + k) - 0.5) * (7 + 5 * k);
                if (Math.abs(Math.abs(s - wander) - 1.3) < 0.62 && r > 0.12 + 0.12 * k) {
                    return (r > 0.62 ? Blocks.COARSE_DIRT : Blocks.PACKED_MUD).defaultBlockState();
                }
            }
            double n = noise(x / 7.0, z / 7.0, 12), m = noise(x / 3.0, z / 3.0, 13);
            if (n > 0.72) {
                return (m > 0.5 ? Blocks.TERRACOTTA : Blocks.ORANGE_TERRACOTTA).defaultBlockState(); // baked hard
            }
            if (n < 0.2 && m > 0.45) {
                return Blocks.GRAVEL.defaultBlockState();
            }
            return (r > 0.94 ? Blocks.COARSE_DIRT : Blocks.RED_SAND).defaultBlockState();
        }
        if (d < 48 && y > top - 3) {
            return Blocks.TERRACOTTA.defaultBlockState();
        }
        if (y == top && noise(x / 8.0, z / 8.0, 6) > 0.35 || y == top && top < RacewayTrack.BASE + 8) {
            return Blocks.RED_SAND.defaultBlockState();
        }
        return rock(x, y, z);
    }

    // =================================================================== what's been left lying about
    private static final int CELL = 15;

    /** The wreck, fire, heap or bones that covers a spot, or null. One thing to a square, somewhere off the line people drive. */
    private static BlockState litter(int x, int y, int z) {
        int gx = Math.floorDiv(x, CELL), gz = Math.floorDiv(z, CELL);
        for (int a = gx - 1; a <= gx + 1; a++) {
            for (int b = gz - 1; b <= gz + 1; b++) {
                int cx = a * CELL + 3 + (int) (hash(a, b, 61) * (CELL - 6)), cz = b * CELL + 3 + (int) (hash(a, b, 62) * (CELL - 6));
                int dx = x - cx, dz = z - cz;
                if (Math.abs(dx) > 7 || Math.abs(dz) > 7) {
                    continue;
                }
                int lx = RacewayTrack.local(cx);
                double d = RacewayTrack.dist(lx, cz), r = hash(a, b, 63);
                if (d < 12 || d > 50 || camp(lx, cz) || r > 0.82) {
                    continue;
                }
                int kind = (int) (hash(a, b, 64) * 8);
                // Big things keep further off.
                if ((kind == 3 || kind == 4) && d < 15) {
                    kind = 1;
                }
                boolean turn = hash(a, b, 65) > 0.5;
                BlockState s = thing(kind, turn ? dz : dx, y - surface(cx, cz), turn ? dx : dz, x, y, z, hash(a, b, 66));
                if (s != null) {
                    return s;
                }
            }
        }
        return null;
    }

    private static BlockState thing(int kind, int u, int h, int v, int x, int y, int z, double size) {
        int au = Math.abs(u), av = Math.abs(v);
        double r = hash(x + y * 13, z, 67);
        switch (kind) {
            case 0 -> { // boulder
                double k = 1.6 + size * 1.8;
                return h > -2 && u * u / (k * k) + v * v / (k * k * 0.7) + h * h / (k * k * 0.8) < 1 ? rock(x, y, z) : null;
            }
            case 1 -> { // a fire in a drum, and somewhere to sit
                return h != 1 ? null : u == 0 && v == 0 ? drum(true) : u == 2 && v == 0 ? tyres(2) : u == -1 && v == 2 ? tyres(1) : u == -2 && v == -1 ? drum(false) : null;
            }
            case 2 -> { // a pike with rags on it
                if (u == 0 && v == 0) {
                    return h < 1 || h > 7 ? null : (h < 6 ? Blocks.DARK_OAK_FENCE : h == 6 ? Blocks.BONE_BLOCK : Blocks.IRON_BARS).defaultBlockState();
                }
                return av == 0 && (u == 1 && (h == 4 || h == 5) || u == 2 && h == 5) ? (size > 0.5 ? Blocks.RED_WOOL : Blocks.BLACK_WOOL).defaultBlockState()
                        : au + av == 1 && h == 1 ? scrap(x, y, z) : null;
            }
            case 3 -> { // the shell of a truck, sunk to its axles
                if (av > 1 || au > 3 || h < 1 || h > 3) {
                    return null;
                }
                if (h == 1) {
                    return av == 1 && (au == 2) ? tyres(3) : r < 0.16 ? null : scrap(x, y, z);
                }
                if (h == 2) {
                    return u < -1 && av == 0 ? null : r < 0.22 ? null : scrap(x, y, z);
                }
                return u >= 0 && u <= 2 ? (av == 0 && u == 1 ? Blocks.WAXED_EXPOSED_CUT_COPPER_SLAB : Blocks.IRON_BARS).defaultBlockState() : null;
            }
            case 4 -> { // the ribs of something enormous
                if (h < 0 || h > 6) {
                    return null;
                }
                double ring = Math.sqrt(v * v + (h - 1) * (h - 1));
                int reach = 4 - Math.abs(u) / 3;
                if (au <= 6 && u % 2 == 0 && Math.abs(ring - reach) < 0.55 && !(h == reach + 1 && r < 0.3)) {
                    return Blocks.BONE_BLOCK.defaultBlockState();
                }
                return au <= 6 && v == 0 && h == 5 - Math.abs(u) / 3 ? Blocks.BONE_BLOCK.defaultBlockState() : null;
            }
            case 5 -> { // a heap of junk
                double k = 3.4 - Math.sqrt(u * u + v * v) + (r - 0.5) * 1.2;
                return h < 1 || h > k ? null : r > 0.9 ? tyres(4) : r < 0.1 ? Blocks.IRON_BARS.defaultBlockState() : scrap(x, y, z);
            }
            case 6 -> { // a dead tree
                if (u == 0 && v == 0 && h >= 1 && h <= 5) {
                    return Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
                }
                return v == 0 && (h == 4 && (u == 1 || u == 2) || h == 5 && u == 2 || h == 3 && u == -1 || h == 5 && u == -2 || h == 4 && u == -2)
                        || u == 0 && (h == 5 && v == 1 || h == 6 && v == 1 || h == 4 && v == -1) ? Blocks.STRIPPED_SPRUCE_WOOD.defaultBlockState() : null;
            }
            default -> { // girders sticking out of the sand
                int tall = (int) (hash(x, z, 68) * 5.5);
                return au <= 2 && av <= 2 && hash(x, z, 69) > 0.66 && h >= 1 && h <= tall ? (h == tall ? Blocks.IRON_BARS : Blocks.POLISHED_BASALT).defaultBlockState() : null;
            }
        }
    }

    private static final String[] SKULL = {" ##### ", "#######", "#o # o#", "#######", " ## ## ", " # # # "};

    /** What stands on the ground: the scrap gate, the camp, fires along the way, rock arches, litter and a few plants. */
    private static BlockState above(int x, int y, int z, int top) {
        int lx = RacewayTrack.local(x);
        if (RacewayTrack.far(lx, z)) {
            return plant(x, y, z, top);
        }
        int i = RacewayTrack.near(lx, z), up = y - top, past = Math.floorMod(i - RacewayTrack.START, RacewayTrack.points());
        double d = RacewayTrack.dist(lx, z), s = RacewayTrack.side(lx, z, i) > 0 ? d : -d;
        if (camp(lx, z)) {
            BlockState c = camp(lx, up, z - 109, x, y, z);
            return c == null ? AIR : c;
        }
        // The gate a little past the line: two crooked towers of junk, a beam between them, and a great horned skull.
        if (past >= 8 && past <= 12 && d < 18) {
            BlockState g = gate(past - 8, s, d, y - RacewayTrack.height(i), x, y, z);
            if (g != null) {
                return g;
            }
        }
        // Rock arches over the way.
        for (int a : new int[]{430, 830}) {
            int off = Math.abs(i - a);
            if (off < 6 && d < 22) {
                int rise = y - RacewayTrack.height(i);
                double bow = 11.5 - d * d / 56.0 + noise(x / 4.0, z / 4.0, 14);
                if (rise >= bow && rise <= 14.5 - d * d / 140.0 + 1.5 * noise(x / 3.0, z / 3.0, 15) - off * 0.25 || d > 17.5 - off * 0.1 && rise < 13) {
                    return rock(x, y, z);
                }
            }
        }
        // Drums burning either side every so often: all there is to follow.
        if (up == 1 && i % 50 == 20 && d >= 11 && d < 12) {
            return drum(true);
        }
        if (d < 10) {
            return AIR;
        }
        BlockState l = litter(x, y, z);
        return l != null ? l : plant(x, y, z, top);
    }

    private static BlockState gate(int deep, double s, double d, int h, int x, int y, int z) {
        if (h < 1 || h > 21) {
            return null;
        }
        // Towers, leaning in and not matching.
        boolean left = s < 0;
        int tall = left ? 13 : 15;
        double foot = 12.2 - h * 0.04, wide = h < 5 ? 3.4 : h < 10 ? 2.8 : 2.2;
        if (d >= foot && d < foot + wide && deep <= 3 && h <= tall) {
            boolean skin = d < foot + 1 || d >= foot + wide - 1 || deep == 0 || deep == 3;
            if (h == tall) {
                return deep == 1 && d < foot + 1 ? drum(true) : hash(x, z, 71) > 0.5 ? Blocks.IRON_BARS.defaultBlockState() : null;
            }
            return !skin ? null : hash(x + y, z - y, 72) < 0.14 ? Blocks.IRON_BARS.defaultBlockState() : h % 5 == 0 ? Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState() : scrap(x, y, z);
        }
        // Spikes jutting from them.
        if (h % 4 == 2 && h < tall && d >= foot + wide && d < foot + wide + 2 && deep == 1) {
            return Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState();
        }
        if (deep < 1 || deep > 2 || d >= 12.5) {
            return null;
        }
        // The beam, sagging in the middle, with chains hanging off it.
        int beam = 11 + (int) Math.round(d / 9);
        if (h == beam || h == beam + 1 && deep == 1) {
            return h == beam ? Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState() : hash(x, z, 73) > 0.45 ? scrap(x, y, z) : Blocks.IRON_BARS.defaultBlockState();
        }
        if (deep == 1 && d > 4.5 && h < beam && h >= beam - 1 - (int) (hash(x, z, 74) * 4) && hash(x, z, 75) > 0.55) {
            return Blocks.CHAIN.defaultBlockState();
        }
        // The skull, lit from inside, looking down at the start.
        int col = (int) Math.round(s) + 3, row = 18 - h;
        if (deep == 1 && col >= 0 && col < 7 && row >= 0 && row < 6) {
            char c = SKULL[row].charAt(col);
            return c == '#' ? Blocks.BONE_BLOCK.defaultBlockState() : c == 'o' ? Blocks.SHROOMLIGHT.defaultBlockState() : null;
        }
        if (deep == 2 && d < 3 && h >= 13 && h <= 18) {
            return Blocks.BLACK_TERRACOTTA.defaultBlockState();
        }
        // Its horns.
        double horn = 17 + (d - 3.5) * 0.62;
        return deep == 1 && d >= 3.5 && d < 8 && Math.abs(h - horn) < (d < 6 ? 0.9 : 0.55) ? Blocks.BONE_BLOCK.defaultBlockState() : null;
    }

    /** Watchers' platforms on stilts under patched awnings, a junk wall and fires. v runs away from the route. */
    private static BlockState camp(int lx, int up, int v, int x, int y, int z) {
        int k = Math.floorDiv(lx + 78, 22), u = Math.floorMod(lx + 78, 22) - 9;
        int floor = k == 0 ? 4 : k == 1 ? 6 : 3, half = k == 1 ? 4 : 5;
        if (v == 0) {
            // The wall along the front, with gaps and pikes.
            double r = hash(x, 5, 81);
            return r < 0.2 ? up == 1 ? drum(hash(x, 6, 82) > 0.4) : null : r > 0.93 ? up <= 5 ? Blocks.DARK_OAK_FENCE.defaultBlockState() : up == 6 ? Blocks.BONE_BLOCK.defaultBlockState() : null
                    : up <= 1 + (int) (hash(x / 2, 4, 83) * 2) ? scrap(x, y, z) : null;
        }
        if (Math.abs(u) <= half && v >= 3 && v <= 9) {
            boolean post = Math.abs(u) == half && (v == 3 || v == 9);
            if (post && up <= floor + 4) {
                return Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState();
            }
            if (up == floor) {
                return hash(x, z, 84) < 0.06 ? null : (hash(x, z, 85) > 0.7 ? Blocks.DARK_OAK_PLANKS : Blocks.SPRUCE_PLANKS).defaultBlockState();
            }
            if (up == floor + 1 && !post && (v == 3 || v == 9 || Math.abs(u) == half)) {
                return hash(x, z, 86) < 0.15 ? null : Blocks.IRON_BARS.defaultBlockState();
            }
            if (up == floor + 1 && v == 6 && u == 0) {
                return drum(true);
            }
            if (up == floor + 1 && v == 7 && Math.abs(u) == 2) {
                return tyres(3);
            }
            if (up == floor + 5 - (v > 6 ? 1 : 0)) {
                double r = hash(x / 2, z / 2, 87);
                return hash(x, z, 88) < 0.16 ? null : (r < 0.34 ? Blocks.BROWN_WOOL : r < 0.56 ? Blocks.RED_WOOL : r < 0.8 ? Blocks.WAXED_EXPOSED_CUT_COPPER : Blocks.ORANGE_WOOL).defaultBlockState();
            }
            return null;
        }
        // Ladders of timber, heaps and seats on the ground between.
        if (u == half + 2 && (v == 5 || v == 6) && up <= 2) {
            return up == 1 ? tyres(4) : tyres(2);
        }
        return up == 1 && u == half + 4 && v == 4 ? drum(true) : up <= 2 && u >= half + 3 && v >= 7 && hash(x, z, 89) > 0.4 + up * 0.15 ? scrap(x, y, z) : null;
    }

    private static BlockState plant(int x, int y, int z, int top) {
        if (!ground(x, top, z, top).is(Blocks.RED_SAND)) {
            return AIR;
        }
        double r = hash(x, z, 31);
        int up = y - top;
        if (r > 0.994) {
            // A cactus needs room on every side.
            boolean room = surface(x + 1, z) <= top && surface(x - 1, z) <= top && surface(x, z + 1) <= top && surface(x, z - 1) <= top;
            return room && up <= 1 + (int) (hash(x, z, 32) * 3) ? Blocks.CACTUS.defaultBlockState() : AIR;
        }
        return r > 0.965 && r < 0.985 && up == 1 ? Blocks.DEAD_BUSH.defaultBlockState() : AIR;
    }

    private static BlockState at(int x, int y, int z, int top) {
        return y <= 0 ? Blocks.BEDROCK.defaultBlockState() : y <= top ? ground(x, y, z, top) : above(x, y, z, top);
    }

    /** The block at one spot, for tests. */
    public BlockState block(int x, int y, int z) {
        return at(x, y, z, surface(x, z));
    }

    // =================================================================== the generator
    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState random, StructureManager structures, ChunkAccess chunk) {
        Heightmap floor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        Heightmap sky = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int top = surface(x0 + x, z0 + z);
                for (int y = 0; y <= top + 24; y++) {
                    // Nobody digs here, so below the banded cliffs it can be hollow-cheap plain rock.
                    BlockState s = at(x0 + x, y, z0 + z, top);
                    if (!s.isAir()) {
                        chunk.setBlockState(p.set(x0 + x, y, z0 + z), s, false);
                        floor.update(x, y, z, s);
                        sky.update(x, y, z, s);
                    }
                }
            }
        }
        return CompletableFuture.completedFuture(chunk);
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
        return surface(x, z) + 1;
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
        int top = surface(x, z);
        BlockState[] s = new BlockState[top + 1];
        for (int y = 0; y <= top; y++) {
            s[y] = at(x, y, z, top);
        }
        return new NoiseColumn(0, s);
    }

    @Override
    public int getGenDepth() {
        return 160;
    }

    @Override
    public int getSeaLevel() {
        return 0;
    }

    @Override
    public int getMinY() {
        return 0;
    }

    // Nothing else grows, spawns or stands here.
    @Override
    public void applyCarvers(WorldGenRegion region, long seed, RandomState random, BiomeManager biomes, StructureManager structures, ChunkAccess chunk,
                             GenerationStep.Carving step) {
    }

    @Override
    public void buildSurface(WorldGenRegion region, StructureManager structures, RandomState random, ChunkAccess chunk) {
    }

    @Override
    public void spawnOriginalMobs(WorldGenRegion region) {
    }

    @Override
    public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structures) {
    }

    @Override
    public void createStructures(RegistryAccess registries, ChunkGeneratorStructureState state, StructureManager structures, ChunkAccess chunk,
                                 StructureTemplateManager templates) {
    }

    @Override
    public WeightedRandomList<MobSpawnSettings.SpawnerData> getMobsAt(Holder<Biome> biome, StructureManager structures, MobCategory category, BlockPos pos) {
        return WeightedRandomList.create();
    }

    @Override
    public void addDebugScreenInfo(List<String> info, RandomState random, BlockPos pos) {
    }
}
