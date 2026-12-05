package dev.travelboy.terranatalis.spawn;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import dev.travelboy.terranatalis.TerraNatalis;
import dev.travelboy.terranatalis.config.NatalisConfig;
import dev.travelboy.terranatalis.config.SpawnOption;
import net.dries007.tfc.util.Helpers;
import net.dries007.tfc.world.ChunkGeneratorExtension;
import net.dries007.tfc.world.biome.BiomeSourceExtension;
import net.dries007.tfc.world.chunkdata.ChunkData;
import net.dries007.tfc.world.chunkdata.ChunkDataGenerator;
import net.dries007.tfc.world.settings.Settings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGenerator;

/**
 * Finds a spawn for a climate option using TFC's own world generation layers, without generating chunks:
 * the biome layer says whether a column is spawnable land (TFC's own spawn rule), and partial chunk data
 * (the region climate model) gives the yearly average sea level temperature and rainfall.
 * Only the final spot is generated, a few chunks at most, the same as TFC's own spawn placement.
 */
public final class SpawnSearch {

    /** TFC's sea level for the elevation temperature adjustment (OverworldClimateModel.SEA_LEVEL). */
    public static final float SEA_LEVEL = 63f;

    private final ChunkGeneratorExtension generator;
    private final BiomeSourceExtension biomes;
    private final ChunkDataGenerator chunkData;
    private final Map<Long, ChunkData> cache = new LinkedHashMap<>(256, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, ChunkData> eldest) {
            return size() > 4096;
        }
    };

    private SpawnSearch(ChunkGeneratorExtension generator, BiomeSourceExtension biomes) {
        this.generator = generator;
        this.biomes = biomes;
        this.chunkData = generator.chunkDataGenerator();
    }

    /** A search for this level, if it uses TFC's overworld generator. */
    public static Optional<SpawnSearch> of(ServerLevel level) {
        ChunkGenerator gen = level.getChunkSource().getGenerator();
        if (gen instanceof ChunkGeneratorExtension ext && gen.getBiomeSource() instanceof BiomeSourceExtension biomes) {
            return Optional.of(new SpawnSearch(ext, biomes));
        }
        return Optional.empty();
    }

    public Settings settings() {
        return generator.settings();
    }

    public record Climate(float seaLevelTemp, float rainfall) {}

    /** A column that fits the climate, before any chunk is generated. */
    public record Candidate(int x, int z, int estimatedY, float averageTemp, Climate climate, int samples) {}

    /** The final spawn. */
    public record Result(SpawnOption option, BlockPos pos, float averageTemp, float rainfall,
                         int samples, int candidatesTried, long millis) {}

    /** Yearly average sea level temperature and yearly rainfall at a column. No chunk is generated. */
    public Climate climateAt(int x, int z) {
        ChunkPos cp = new ChunkPos(x >> 4, z >> 4);
        ChunkData data = cache.computeIfAbsent(cp.toLong(), k -> chunkData.createAndGenerate(cp));
        return new Climate(data.getAverageSeaLevelTemp(x, z), data.getAverageRainfall(x, z));
    }

    /** TFC's own rule for spawnable land (no oceans, lakes, mountains or shores). */
    public boolean spawnable(int x, int z) {
        return biomes.getBiomeExtensionNoRiver(QuartPos.fromBlock(x), QuartPos.fromBlock(z)).isSpawnable();
    }

    /** TFC's own estimate of the terrain surface (height noise only, no chunk generated). */
    public int estimatedSurface(ServerLevel level, int x, int z) {
        return generator.self().getBaseHeight(x, z, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG,
            level, level.getChunkSource().randomState());
    }

    static int maxHeight(SpawnOption option, NatalisConfig config) {
        return option.maxHeightAboveSea() != null ? option.maxHeightAboveSea() : config.maxHeightAboveSea();
    }

    public static float averageTempAtHeight(float seaLevelTemp, int y) {
        return Helpers.adjustAverageTemperatureByElevation(y, seaLevelTemp, SEA_LEVEL);
    }

    public int centerX(SpawnOption option) {
        return option.centerX() != null ? option.centerX() : settings().spawnCenterX();
    }

    public int centerZ(SpawnOption option) {
        return option.centerZ() != null ? option.centerZ() : settings().spawnCenterZ();
    }

    /** Walks outward from the option's center and returns climate candidates one by one. */
    public final class Walker {
        private final SpawnOption option;
        private final NatalisConfig config;
        private final RingWalk walk;
        private final long deadline;
        private int samples;
        private boolean timedOut;

        private final ServerLevel level;

        Walker(ServerLevel level, SpawnOption option, NatalisConfig config, long deadline) {
            this.level = level;
            this.option = option;
            this.config = config;
            int radius = option.searchRadius() != null ? option.searchRadius() : config.searchRadius();
            this.walk = new RingWalk(centerX(option), centerZ(option), config.searchStep(), radius);
            this.deadline = deadline;
        }

        @Nullable
        public Candidate next() {
            while (walk.next()) {
                samples++;
                if ((samples & 255) == 0 && System.nanoTime() > deadline) {
                    timedOut = true;
                    return null;
                }
                int x = walk.x(), z = walk.z();
                if (!spawnable(x, z)) continue;
                Climate c = climateAt(x, z);
                if (!option.rainInRange(c.rainfall())) continue;
                // Cheap pre-check on the sea level value (the average only falls with height)
                if (c.seaLevelTemp() < option.minTemp()) continue;
                int y = estimatedSurface(level, x, z);
                // Low ground at the water line is marsh or tidal flat
                if (y <= SEA_LEVEL || y > SEA_LEVEL + maxHeight(option, config)) continue;
                if (!option.matches(averageTempAtHeight(c.seaLevelTemp(), y), c.rainfall())) continue;
                if (!marginFits(x, z)) continue;
                return new Candidate(x, z, y, averageTempAtHeight(c.seaLevelTemp(), y), c, samples);
            }
            return null;
        }

        /** The climate at the column's estimated surface height (TFC's height noise; no chunk is generated). */
        private boolean fitsAtSurface(int x, int z, Climate c) {
            int y = estimatedSurface(level, x, z);
            return option.matches(averageTempAtHeight(c.seaLevelTemp(), y), c.rainfall());
        }

        private boolean marginFits(int x, int z) {
            int m = config.edgeMargin();
            if (m <= 0) return true;
            int[][] offsets = {{m, 0}, {-m, 0}, {0, m}, {0, -m}};
            for (int[] o : offsets) {
                Climate c = climateAt(x + o[0], z + o[1]);
                if (!fitsAtSurface(x + o[0], z + o[1], c)) return false;
            }
            return true;
        }

        public int samples() {
            return samples;
        }

        public boolean timedOut() {
            return timedOut;
        }
    }

    public Walker walker(ServerLevel level, SpawnOption option, NatalisConfig config) {
        return new Walker(level, option, config, System.nanoTime() + config.maxSearchSeconds() * 1_000_000_000L);
    }

    /**
     * Finds the spawn: the first candidates in climate order are checked on real terrain
     * (vanilla's safe respawn spot in the candidate's chunk and its 8 neighbours), and the
     * spot's average temperature at its actual height must still be in range.
     */
    @Nullable
    public Result findSpawn(ServerLevel level, SpawnOption option, NatalisConfig config) {
        long start = System.nanoTime();
        Walker walker = walker(level, option, config);
        int tried = 0, noGround = 0, tooWarmOrCold = 0;
        java.util.List<int[]> rejected = new java.util.ArrayList<>();
        Candidate c;
        while (tried < config.maxCandidates() && (c = walker.next()) != null) {
            // Next to a spot that already failed on real terrain, it would most likely fail the same way
            if (nearRejected(rejected, c.x(), c.z())) continue;
            tried++;
            rejected.add(new int[] {c.x(), c.z()});
            BlockPos pos = safeSpotNear(level, c.x(), c.z());
            if (pos == null) {
                noGround++;
                TerraNatalis.LOGGER.debug("Candidate {} {} has no safe surface", c.x(), c.z());
                continue;
            }
            if (pos.getY() - 1 > SEA_LEVEL + maxHeight(option, config)) {
                tooWarmOrCold++;
                continue;
            }
            Climate at = climateAt(pos.getX(), pos.getZ());
            float avg = averageTempAtHeight(at.seaLevelTemp(), pos.getY());
            if (!option.matches(avg, at.rainfall())) {
                tooWarmOrCold++;
                TerraNatalis.LOGGER.debug("Candidate {} is {} C / {} mm at its real height, out of range", pos, avg, at.rainfall());
                continue;
            }
            if (tried > 1) {
                TerraNatalis.LOGGER.info("Terra Natalis: {} candidates for '{}' were rejected on real terrain ({} without safe ground, {} out of range or too high)",
                    tried - 1, option.id(), noGround, tooWarmOrCold);
            }
            return new Result(option, pos, avg, at.rainfall(), walker.samples(), tried, (System.nanoTime() - start) / 1_000_000L);
        }
        TerraNatalis.LOGGER.warn("No spawn found for option '{}' after {} samples and {} candidates ({} without safe ground, {} out of range at their real height or too high){}",
            option.id(), walker.samples(), tried, noGround, tooWarmOrCold, walker.timedOut() ? " (time limit reached)" : "");
        return null;
    }

    /** Candidates closer than this to one that failed on real terrain are skipped. */
    static final int REJECT_RADIUS = 384;

    private static boolean nearRejected(java.util.List<int[]> rejected, int x, int z) {
        for (int[] r : rejected) {
            long dx = x - r[0], dz = z - r[1];
            if (dx * dx + dz * dz < (long) REJECT_RADIUS * REJECT_RADIUS) return true;
        }
        return false;
    }

    /** A chunk with more water columns than this (of 256) is not used for the spawn. */
    static final int MAX_WET_COLUMNS = 51;

    /** Chunk columns ordered from the chunk's middle outward. */
    private static final int[][] COLUMN_ORDER = buildColumnOrder();

    private static int[][] buildColumnOrder() {
        java.util.List<int[]> cols = new java.util.ArrayList<>();
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) cols.add(new int[] {x, z});
        cols.sort(java.util.Comparator.comparingInt(c -> (c[0] - 8) * (c[0] - 8) + (c[1] - 8) * (c[1] - 8)));
        return cols.toArray(new int[0][]);
    }

    /** A safe standing spot in the candidate's chunk or one of its 8 neighbours: solid ground, not leaves or fluid, two blocks of air. */
    @Nullable
    private static BlockPos safeSpotNear(ServerLevel level, int x, int z) {
        int cx = x >> 4, cz = z >> 4;
        int[][] order = {{0, 0}, {1, 0}, {0, 1}, {-1, 0}, {0, -1}, {1, 1}, {-1, 1}, {-1, -1}, {1, -1}};
        for (int[] o : order) {
            BlockPos pos = safeSpotInChunk(level, cx + o[0], cz + o[1]);
            if (pos != null) return pos;
        }
        return null;
    }

    @Nullable
    public static BlockPos safeSpotInChunk(ServerLevel level, int chunkX, int chunkZ) {
        net.minecraft.world.level.chunk.LevelChunk chunk = level.getChunk(chunkX, chunkZ);
        // Skip marshes, tidal flats and lake shores: at most a fifth of the chunk's columns may be water
        int wet = 0;
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int top = chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, lx, lz);
                int floor = chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR, lx, lz);
                if (top > floor) wet++;
            }
        }
        if (wet > MAX_WET_COLUMNS) return null;
        BlockPos.MutableBlockPos ground = new BlockPos.MutableBlockPos();
        for (int[] c : COLUMN_ORDER) {
            int y = chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c[0], c[1]);
            // The ground must stand above the water line (sea level 63 fills water up to y 62)
            if (y < level.getMinBuildHeight() || y < level.getSeaLevel()) continue;
            ground.set((chunkX << 4) + c[0], y, (chunkZ << 4) + c[1]);
            net.minecraft.world.level.block.state.BlockState state = level.getBlockState(ground);
            if (!state.getFluidState().isEmpty() || state.is(net.minecraft.tags.BlockTags.LEAVES)) continue;
            if (!net.minecraft.world.level.block.Block.isFaceFull(state.getCollisionShape(level, ground), net.minecraft.core.Direction.UP)) {
                // A thin layer (snow, a carpet of leaves) on solid ground is fine to stand on
                net.minecraft.world.phys.shapes.VoxelShape shape = state.getCollisionShape(level, ground);
                BlockPos below = ground.below();
                net.minecraft.world.level.block.state.BlockState under = level.getBlockState(below);
                boolean thin = !shape.isEmpty() && shape.max(net.minecraft.core.Direction.Axis.Y) <= 0.5;
                if (!thin || !under.getFluidState().isEmpty()
                    || !net.minecraft.world.level.block.Block.isFaceFull(under.getCollisionShape(level, below), net.minecraft.core.Direction.UP)) continue;
            }
            if (!clear(level, ground.above()) || !clear(level, ground.above(2))) continue;
            return ground.above().immutable();
        }
        return null;
    }

    private static boolean clear(ServerLevel level, BlockPos pos) {
        net.minecraft.world.level.block.state.BlockState s = level.getBlockState(pos);
        return s.getFluidState().isEmpty() && s.getCollisionShape(level, pos).isEmpty();
    }
}
