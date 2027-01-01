package com.xtrip.golemgarage.race;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.xtrip.golemgarage.GolemGarage;
import com.xtrip.golemgarage.deco.DecoBlocks;
import com.xtrip.golemgarage.deco.TyreStackBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.level.block.StairBlock;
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

/** Builds the Badlands Raceway: the circuit, and striped canyon country around it. */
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

    /** The top solid block of the ground at a spot. */
    private static int surface(int x, int z) {
        int lx = RacewayTrack.local(x);
        double d = RacewayTrack.dist(lx, z);
        int road = RacewayTrack.far(lx, z) ? RacewayTrack.BASE : RacewayTrack.height(RacewayTrack.near(lx, z));
        if (stand(lx, z) >= 0) {
            return road;
        }
        double edge = 12 + 5 * noise(x / 11.0, z / 11.0, 3);
        if (d <= edge) {
            return road;
        }
        // Mesas: tall where the big noise is high, in steps, with dunes between them.
        double big = noise(x / 46.0, z / 46.0, 1) * 0.72 + noise(x / 19.0, z / 19.0, 2) * 0.28;
        double dunes = 3 * noise(x / 14.0, z / 14.0, 5);
        double mesa = Mth.smoothstep(Mth.clamp((big - 0.40) / 0.16, 0, 1)) * (17 + 15 * noise(x / 60.0, z / 60.0, 4))
                + Mth.smoothstep(Mth.clamp((big - 0.60) / 0.10, 0, 1)) * 12;
        double rise = Mth.clamp((d - edge) / 9, 0, 1);
        double wall = Mth.clamp((d - edge - 34) / 40, 0, 1) * 10;
        int h = (int) Math.round((mesa + dunes + wall) * rise);
        return Math.min(TOP - 2, road + h - (h > 4 ? h % 3 == 1 ? 1 : 0 : 0));
    }

    /** The grandstand along the start straight: the row at this spot, or -1. */
    private static int stand(int lx, int z) {
        return lx >= -76 && lx <= -12 && z >= 107 && z <= 116 ? z - 107 : -1;
    }

    private static BlockState rock(int x, int y, int z) {
        int wobble = (int) (noise(x / 30.0, z / 30.0, 9) * 3);
        return BANDS[Math.floorMod(y + wobble, BANDS.length)].defaultBlockState();
    }

    private static BlockState ground(int x, int y, int z, int top) {
        int lx = RacewayTrack.local(x), i = RacewayTrack.near(lx, z);
        double d = RacewayTrack.dist(lx, z);
        if (y == top && d < RacewayTrack.ROAD) {
            int past = Math.floorMod(i - RacewayTrack.START, RacewayTrack.points());
            if (past < 3 || past > RacewayTrack.points() - 2) {
                return (Math.floorMod(x, 2) + Math.floorMod(z, 2)) % 2 == 0 ? Blocks.WHITE_CONCRETE.defaultBlockState() : Blocks.BLACK_CONCRETE.defaultBlockState();
            }
            if (d > RacewayTrack.ROAD - 1.3) {
                return (i / 4 % 2 == 0 ? Blocks.RED_CONCRETE : Blocks.WHITE_CONCRETE).defaultBlockState();
            }
            // Grid boxes behind the line, then a dashed line down the middle.
            if (past > RacewayTrack.points() - 34 && past % 8 == 0 && d > 1.5) {
                return Blocks.WHITE_CONCRETE.defaultBlockState();
            }
            if (d < 0.75 && i / 5 % 2 == 0) {
                return Blocks.YELLOW_CONCRETE.defaultBlockState();
            }
            double wear = noise(x / 3.0, z / 3.0, 12);
            return (wear > 0.78 ? Blocks.CYAN_TERRACOTTA : wear < 0.16 ? Blocks.BLACK_CONCRETE : Blocks.GRAY_CONCRETE).defaultBlockState();
        }
        if (d < RacewayTrack.ROAD + 9 && y > top - 3) {
            return (y == top && noise(x / 2.0, z / 2.0, 8) > 0.8 ? Blocks.COARSE_DIRT : Blocks.RED_SAND).defaultBlockState();
        }
        if (y == top && noise(x / 8.0, z / 8.0, 6) > 0.35 || y == top && top < RacewayTrack.BASE + 8) {
            return Blocks.RED_SAND.defaultBlockState();
        }
        return rock(x, y, z);
    }

    /** What stands on the ground: the grandstand, the start gantry, rock arches, tyre walls, signs and a few plants. */
    private static BlockState above(int x, int y, int z, int top) {
        int lx = RacewayTrack.local(x);
        if (RacewayTrack.far(lx, z)) {
            return plant(x, y, z, top);
        }
        int i = RacewayTrack.near(lx, z), up = y - top, past = Math.floorMod(i - RacewayTrack.START, RacewayTrack.points());
        double d = RacewayTrack.dist(lx, z);
        int row = stand(lx, z);
        if (row >= 0) {
            boolean pillar = (lx + 76) % 16 == 0;
            if (row < 8 && up <= row) {
                return Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
            }
            if (row < 8 && up == row + 1) {
                BlockState seat = ((lx + 76) / 8 % 2 == 0 ? Blocks.ACACIA_STAIRS : Blocks.DARK_OAK_STAIRS).defaultBlockState();
                return (lx + 76) % 16 == 8 ? Blocks.SMOOTH_STONE_SLAB.defaultBlockState() : seat.setValue(StairBlock.FACING, Direction.SOUTH);
            }
            if (row >= 8 && up <= 13 && (pillar || row == 9 && up < 11)) {
                return (pillar ? Blocks.POLISHED_BLACKSTONE : Blocks.RED_TERRACOTTA).defaultBlockState();
            }
            if (up == 14 && row > 1) {
                return (lx / 4 % 2 == 0 ? Blocks.RED_CONCRETE : Blocks.WHITE_CONCRETE).defaultBlockState();
            }
            return up == 13 && row == 5 && (lx + 76) % 8 == 4 ? Blocks.SEA_LANTERN.defaultBlockState() : AIR;
        }
        // The gantry a few blocks past the line.
        if (past >= 8 && past <= 9 && d < RacewayTrack.ROAD + 4) {
            if (d > RacewayTrack.ROAD + 1.6 && d < RacewayTrack.ROAD + 3.4 && up <= 11) {
                return (up / 2 % 2 == 0 ? Blocks.RED_CONCRETE : Blocks.WHITE_CONCRETE).defaultBlockState();
            }
            if (up >= 9 && up <= 11) {
                boolean lamp = up == 10 && Math.floorMod((int) Math.floor(d * 1.0), 3) == 1 && past == 8;
                return lamp ? Blocks.SHROOMLIGHT.defaultBlockState() : ((lx + z + up) % 2 == 0 ? Blocks.BLACK_CONCRETE : Blocks.WHITE_CONCRETE).defaultBlockState();
            }
        }
        // Rock arches over the track.
        for (int a : new int[]{430, 830}) {
            int off = Math.abs(i - a);
            if (off < 6 && d < 19) {
                double bow = 10.5 - d * d / 42.0 + noise(x / 4.0, z / 4.0, 14);
                if (up >= bow && up <= 13.5 - d * d / 110.0 + 1.5 * noise(x / 3.0, z / 3.0, 15) - off * 0.25) {
                    return rock(x, y, z);
                }
                if (d > 14.5 - off * 0.1 && up < 12) {
                    return rock(x, y, z);
                }
            }
        }
        if (up == 1 || up == 2) {
            double b = RacewayTrack.bend(i);
            boolean outside = RacewayTrack.side(lx, z, i) * b < 0;
            if (Math.abs(b) > 9 && outside && d >= RacewayTrack.ROAD + 1.4 && d < RacewayTrack.ROAD + 2.5) {
                return up == 1 ? DecoBlocks.TYRE_STACK.get().defaultBlockState().setValue(TyreStackBlock.TYRES, 4)
                        : AIR;
            }
        }
        // Lamp posts on the straights, and hay bales here and there.
        if (d >= RacewayTrack.ROAD + 2.6 && d < RacewayTrack.ROAD + 3.5 && i % 50 == 25 && RacewayTrack.side(lx, z, i) > 0 && up <= 6) {
            return up < 6 ? Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState() : Blocks.LANTERN.defaultBlockState();
        }
        if (up <= 1 && d >= RacewayTrack.ROAD + 1.5 && d < RacewayTrack.ROAD + 2.4 && Math.abs(RacewayTrack.bend(i)) <= 9 && i % 24 < 3 && hash(i / 24, 7, 21) > 0.4) {
            return Blocks.HAY_BLOCK.defaultBlockState();
        }
        return d < RacewayTrack.ROAD + 4 ? AIR : plant(x, y, z, top);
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
                for (int y = 0; y <= top + 18; y++) {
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
