package dev.travelboy.terranatalis.spawn;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import dev.travelboy.terranatalis.TerraNatalis;
import dev.travelboy.terranatalis.api.SpotCheckContext;
import dev.travelboy.terranatalis.config.NatalisConfig;
import dev.travelboy.terranatalis.config.SpawnOption;
import net.dries007.tfc.util.climate.OverworldClimateModel;
import net.dries007.tfc.world.ChunkGeneratorExtension;
import net.dries007.tfc.world.biome.BiomeSourceExtension;
import net.dries007.tfc.world.chunkdata.ChunkData;
import net.dries007.tfc.world.chunkdata.ChunkDataProvider;
import net.dries007.tfc.world.settings.Settings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Finds a spawn for a climate option using TFC's own world generation layers, without generating chunks.
 * <p>
 * Two stages:
 * <ol>
 *   <li>The {@link Walker} samples columns on rings around the option's center. Each sample reads the biome layer
 *       (is this spawnable land, by TFC's own rule?), partial chunk data from the region climate model (yearly average
 *       sea level temperature and rainfall) and TFC's height noise (the estimated surface). Nothing is generated, so
 *       tens of thousands of samples take a few seconds.</li>
 *   <li>{@link #findSpawn} takes the walker's first matches and checks each on real terrain: the candidate's chunk and
 *       its neighbours are generated and searched for safe ground, and the climate is checked again at the spot's real
 *       height. Then the option's biome lists, the {@code not_spawn_biomes} tag and the {@code checkSpot} hook.</li>
 * </ol>
 * The walker also checks the landform (TFC's biome layer: plains, hills, mountains, volcanoes...) against
 * {@code #terranatalis:spawn_landforms}, at the sample and at its edge margin points, and that most ground within
 * {@code land_check_radius} is land. TFC's own "spawnable" flag allows volcanoes, mountains and canyons, so it is not
 * enough on its own. Matches are gathered in pools and ranked: preferred landforms, rivers and the coast first.
 * <p>
 * The temperature that counts is the yearly average at the spawn's height: TFC lowers it with elevation, so a column
 * in a temperate region can still be cold on a hill.
 * <p>
 * TFC 3.x (1.20.1) API: {@code ChunkDataProvider.createAndGeneratePartial}, {@code ChunkData.getAverageTemp} (the sea
 * level value) and {@code OverworldClimateModel.getAdjustedAverageTempByElevation}. The 1.21.1 branch uses TFC 4.x's
 * equivalents ({@code ChunkDataGenerator.createAndGenerate}, {@code getAverageSeaLevelTemp}, {@code Helpers.adjustAverageTemperatureByElevation}).
 */
public final class SpawnSearch {

    /** TFC's sea level for the elevation temperature adjustment (OverworldClimateModel.SEA_LEVEL). */
    public static final float SEA_LEVEL = 63f;

    private final ChunkGeneratorExtension generator;
    private final BiomeSourceExtension biomes;
    private final ChunkDataProvider chunkData;
    /** Partial chunk data by chunk; neighbouring samples and the edge margin checks often share a chunk. */
    private final Map<Long, ChunkData> cache = new LinkedHashMap<>(256, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, ChunkData> eldest) {
            return size() > 4096;
        }
    };

    private SpawnSearch(ChunkGeneratorExtension generator, BiomeSourceExtension biomes) {
        this.generator = generator;
        this.biomes = biomes;
        this.chunkData = generator.chunkDataProvider();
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

    /**
     * A column that fits the climate and the landform rules, before any chunk is generated. {@code score} ranks it
     * against the other climate matches: preferred landform, a river nearby and the coast nearby add to it.
     */
    public record Candidate(int x, int z, int estimatedY, float averageTemp, Climate climate, int samples, String landform, int score) {}

    /** The final spawn. */
    public record Result(SpawnOption option, BlockPos pos, float averageTemp, float rainfall,
                         int samples, int candidatesTried, long millis) {}

    /** Yearly average sea level temperature and yearly rainfall at a column. No chunk is generated. */
    public Climate climateAt(int x, int z) {
        ChunkPos cp = new ChunkPos(x >> 4, z >> 4);
        ChunkData data = cache.computeIfAbsent(cp.toLong(), k -> chunkData.createAndGeneratePartial(cp));
        return new Climate(data.getAverageTemp(x, z), data.getRainfall(x, z));
    }

    /** TFC's own rule for spawnable land (no oceans, lakes, mountains or shores). The biome layer works in quart coordinates. */
    public boolean spawnable(int x, int z) {
        return biomes.getBiomeExtensionNoRiver(QuartPos.fromBlock(x), QuartPos.fromBlock(z)).isSpawnable();
    }

    /** The TFC landform (its biome, without rivers) at a column, from the biome layer. */
    public Holder<Biome> landformAt(int x, int z) {
        return biomes.getBiomeFromExtension(biomes.getBiomeExtensionNoRiver(QuartPos.fromBlock(x), QuartPos.fromBlock(z)));
    }

    /** True if a river runs through the column (TFC's river layer). */
    public boolean riverAt(int x, int z) {
        var ext = biomes.getBiomeExtension(QuartPos.fromBlock(x), QuartPos.fromBlock(z));
        return ext.key().location().getPath().equals("river");
    }

    /** True if the column is sea (a salty biome: ocean, deep ocean, reef...). */
    public boolean seaAt(int x, int z) {
        return biomes.getBiomeExtensionNoRiver(QuartPos.fromBlock(x), QuartPos.fromBlock(z)).isSalty();
    }

    /** True if the landform may hold a spawn for this option: in its landform list and not in #not_spawn_biomes. */
    public boolean landformAllowed(Holder<Biome> landform, SpawnOption option, NatalisConfig config) {
        return !landform.is(NatalisTags.NOT_SPAWN_BIOMES) && NatalisTags.matchesAny(landform, config.landforms(option));
    }

    /**
     * True if most ground around the column is land: of 16 points (8 directions at half and full
     * {@code land_check_radius}), at least {@code min_land_fraction} must not be sea. Keeps spawns off small islands.
     */
    public boolean onMainland(int x, int z, NatalisConfig config) {
        if (config.landCheckRadius() <= 0 || config.minLandFraction() <= 0) return true;
        return landPoints(x, z, config) >= Math.ceil(LAND_POINTS * config.minLandFraction());
    }

    /** The number of land check points. */
    public static final int LAND_POINTS = 16;

    /** How many of the 16 land check points around the column are land (16 when the check is off). */
    public int landPoints(int x, int z, NatalisConfig config) {
        int r = config.landCheckRadius();
        if (r <= 0) return LAND_POINTS;
        int land = 0;
        for (int ring = 1; ring <= 2; ring++) {
            int d = r * ring / 2;
            for (int i = 0; i < 8; i++) {
                double a = Math.PI / 4 * i;
                if (!seaAt(x + (int) Math.round(Math.cos(a) * d), z + (int) Math.round(Math.sin(a) * d))) land++;
            }
        }
        return land;
    }

    /**
     * How good a start the column is, beyond the climate: +4 for a preferred landform (plains, lowlands, river
     * valleys...), +3 for a river within {@code water_bonus_radius}, +1 for the coast within twice that.
     */
    public int score(int x, int z, Holder<Biome> landform, NatalisConfig config) {
        int score = NatalisTags.matchesAny(landform, config.preferredLandforms()) ? 4 : 0;
        int r = config.waterBonusRadius();
        if (r > 0) {
            boolean river = false, coast = false;
            for (int ring = 1; ring <= 2 && !river; ring++) {
                int d = r * ring / 2;
                for (int i = 0; i < 8 && !river; i++) {
                    double a = Math.PI / 4 * i;
                    river = riverAt(x + (int) Math.round(Math.cos(a) * d), z + (int) Math.round(Math.sin(a) * d));
                }
            }
            for (int i = 0; i < 8 && !coast; i++) {
                double a = Math.PI / 4 * i;
                coast = seaAt(x + (int) Math.round(Math.cos(a) * r * 2), z + (int) Math.round(Math.sin(a) * r * 2));
            }
            if (river || riverAt(x, z)) score += 3;
            if (coast) score += 1;
        }
        return score;
    }

    /** TFC's own estimate of the terrain surface (height noise only, no chunk generated). */
    public int estimatedSurface(ServerLevel level, int x, int z) {
        return generator.self().getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, level.getChunkSource().randomState());
    }

    /** The yearly average at a height, from the sea level value (TFC: about 1.6 C cooler per 10 blocks up). */
    public static float averageTempAtHeight(float seaLevelTemp, int y) {
        return OverworldClimateModel.getAdjustedAverageTempByElevation(y, seaLevelTemp);
    }

    public int centerX(SpawnOption option) {
        return option.centerX() != null ? option.centerX() : settings().spawnCenterX();
    }

    public int centerZ(SpawnOption option) {
        return option.centerZ() != null ? option.centerZ() : settings().spawnCenterZ();
    }

    /**
     * True if ground at this height (the top solid block) is in the option's height band. {@code slack} lowers the
     * minimum: the real ground may sit a block under TFC's estimate, and sea level ground (y 63) on dry land is fine.
     */
    static boolean heightAllowed(int groundY, SpawnOption option, NatalisConfig config, int slack) {
        return groundY >= SEA_LEVEL + config.minHeightAboveSea(option) - slack && groundY <= SEA_LEVEL + config.maxHeightAboveSea(option);
    }

    /** Walks outward from the option's center and returns climate candidates one by one. */
    public final class Walker {
        private final ServerLevel level;
        private final SpawnOption option;
        private final NatalisConfig config;
        private final RingWalk walk;
        private final long deadline;
        private int samples;
        private boolean timedOut;

        Walker(ServerLevel level, SpawnOption option, NatalisConfig config, long deadline) {
            this.level = level;
            this.option = option;
            this.config = config;
            this.walk = new RingWalk(centerX(option), centerZ(option), config.searchStep(), config.searchRadius(option), config.fullDetailRings());
            this.deadline = deadline;
        }

        /** The next column that fits, or null when the radius is exhausted or the time limit is reached. */
        @Nullable
        public Candidate next() {
            while (walk.next()) {
                samples++;
                if ((samples & 255) == 0 && System.nanoTime() > deadline) {
                    timedOut = true;
                    return null;
                }
                int x = walk.x(), z = walk.z();
                // Cheapest checks first: biome layer (TFC's spawn rule and the landform list), then climate, then height noise
                if (!spawnable(x, z)) continue;
                Holder<Biome> landform = landformAt(x, z);
                if (!landformAllowed(landform, option, config)) continue;
                Climate c = climateAt(x, z);
                if (!option.rainInRange(c.rainfall())) continue;
                // The average only falls with height, so a sea level value below the minimum can never fit
                if (c.seaLevelTemp() < option.minTemp()) continue;
                int y = estimatedSurface(level, x, z);
                // Too low is marsh or tidal flat, too high is a hilltop
                if (!heightAllowed(y, option, config, 0)) continue;
                float avg = averageTempAtHeight(c.seaLevelTemp(), y);
                if (!option.matches(avg, c.rainfall())) continue;
                if (!marginFits(x, z)) continue;
                if (!onMainland(x, z, config)) continue;
                String id = landform.unwrapKey().map(k -> k.location().toString()).orElse("?");
                return new Candidate(x, z, y, avg, c, samples, id, score(x, z, landform, config));
            }
            return null;
        }

        /** The landform and the climate at the column's estimated surface height (no chunk is generated). */
        private boolean fitsAtSurface(int x, int z) {
            if (!landformAllowed(landformAt(x, z), option, config)) return false;
            Climate c = climateAt(x, z);
            int y = estimatedSurface(level, x, z);
            return option.matches(averageTempAtHeight(c.seaLevelTemp(), y), c.rainfall());
        }

        /**
         * The climate and the landform also fit edge_margin blocks away in all four directions, so the spawn is not on
         * the edge of a climate zone or next to a volcano or mountain range.
         */
        private boolean marginFits(int x, int z) {
            int m = config.edgeMargin(option);
            if (m <= 0) return true;
            return fitsAtSurface(x + m, z) && fitsAtSurface(x - m, z) && fitsAtSurface(x, z + m) && fitsAtSurface(x, z - m);
        }

        public int samples() {
            return samples;
        }

        /** Distance of the current sample from the center, in blocks (Chebyshev, ring times step). */
        public int distance() {
            return walk.ring() * config.searchStep();
        }

        public boolean timedOut() {
            return timedOut;
        }
    }

    public Walker walker(ServerLevel level, SpawnOption option, NatalisConfig config) {
        return new Walker(level, option, config, System.nanoTime() + config.maxSearchSeconds() * 1_000_000_000L);
    }

    /**
     * The next batch of climate matches, best first: up to {@code candidate_pool} columns at least 256 blocks apart,
     * found within {@code pool_window} blocks beyond the first match, sorted by {@link #score} and then by distance
     * (nearer first). The window keeps the search short where matches are rare. Empty when the walker is exhausted.
     */
    public List<Candidate> nextPool(Walker walker, NatalisConfig config, List<int[]> skip) {
        List<Candidate> pool = new ArrayList<>();
        List<int[]> taken = new ArrayList<>(skip);
        int limit = Integer.MAX_VALUE;
        Candidate c;
        while (pool.size() < config.candidatePool() && walker.distance() <= limit && (c = walker.next()) != null) {
            if (pool.isEmpty()) limit = walker.distance() + config.poolWindow();
            if (nearRejected(taken, c.x(), c.z(), Math.max(256, config.rejectRadius()))) continue;
            taken.add(new int[] {c.x(), c.z()});
            pool.add(c);
        }
        pool.sort(Comparator.comparingInt(Candidate::score).reversed().thenComparingInt(Candidate::samples));
        return pool;
    }

    /** The best climate match of the first pool (what {@code /terranatalis find} shows), or null. */
    @Nullable
    public Candidate bestCandidate(ServerLevel level, SpawnOption option, NatalisConfig config) {
        List<Candidate> pool = nextPool(walker(level, option, config), config, List.of());
        return pool.isEmpty() ? null : pool.get(0);
    }

    /**
     * Finds the spawn: climate matches are gathered in pools and tried on real terrain best first, until one passes
     * or {@code max_candidates} have been tried. Returns null if none passes.
     */
    @Nullable
    public Result findSpawn(ServerLevel level, SpawnOption option, NatalisConfig config) {
        long start = System.nanoTime();
        Walker walker = walker(level, option, config);
        int tried = 0, noGround = 0, outOfRange = 0, wrongBiome = 0, byHook = 0;
        List<int[]> rejected = new ArrayList<>();
        while (tried < config.maxCandidates()) {
            List<Candidate> pool = nextPool(walker, config, rejected);
            if (pool.isEmpty()) break;
            for (Candidate c : pool) {
                if (tried >= config.maxCandidates()) break;
                // Next to a spot that already failed on real terrain, it would most likely fail the same way
                if (nearRejected(rejected, c.x(), c.z(), config.rejectRadius())) continue;
                tried++;
                rejected.add(new int[] {c.x(), c.z()});
                BlockPos pos = safeSpotNear(level, c.x(), c.z(), config.maxWaterColumns());
                if (pos == null) {
                    noGround++;
                    continue;
                }
                if (!heightAllowed(pos.getY() - 1, option, config, 1)) {
                    outOfRange++;
                    continue;
                }
                Climate at = climateAt(pos.getX(), pos.getZ());
                float avg = averageTempAtHeight(at.seaLevelTemp(), pos.getY());
                if (!option.matches(avg, at.rainfall())) {
                    outOfRange++;
                    TerraNatalis.LOGGER.debug("Candidate {} is {} C / {} mm at its real height, out of range", pos, avg, at.rainfall());
                    continue;
                }
                // The spot itself must be on an allowed landform too (it can be a chunk or two from the sample)
                Holder<Biome> biome = level.getBiome(pos);
                if (!landformAllowed(landformAt(pos.getX(), pos.getZ()), option, config)
                    || biome.is(NatalisTags.NOT_SPAWN_BIOMES)
                    || (!option.biomes().isEmpty() && !NatalisTags.matchesAny(biome, option.biomes()))
                    || NatalisTags.matchesAny(biome, option.excludeBiomes())) {
                    wrongBiome++;
                    continue;
                }
                SpotCheckContext check = new SpotCheckContext(level, option, pos, avg, at.rainfall());
                NatalisHooks.checkSpot(check);
                if (check.isRejected()) {
                    byHook++;
                    continue;
                }
                if (tried > 1) {
                    TerraNatalis.LOGGER.info("Terra Natalis: {} candidates for '{}' were rejected on real terrain ({} without safe ground, {} out of range or height, {} wrong landform or biome, {} by a script)",
                        tried - 1, option.id(), noGround, outOfRange, wrongBiome, byHook);
                }
                TerraNatalis.LOGGER.info("Terra Natalis: '{}' chose a {} candidate (score {}) at {} {}", option.id(), c.landform(), c.score(), c.x(), c.z());
                return new Result(option, pos, avg, at.rainfall(), walker.samples(), tried, (System.nanoTime() - start) / 1_000_000L);
            }
        }
        TerraNatalis.LOGGER.warn("No spawn found for option '{}' after {} samples and {} candidates ({} without safe ground, {} out of range or height, {} wrong landform or biome, {} by a script){}",
            option.id(), walker.samples(), tried, noGround, outOfRange, wrongBiome, byHook, walker.timedOut() ? " (time limit reached)" : "");
        return null;
    }

    private static boolean nearRejected(List<int[]> rejected, int x, int z, int radius) {
        for (int[] r : rejected) {
            long dx = x - r[0], dz = z - r[1];
            if (dx * dx + dz * dz < (long) radius * radius) return true;
        }
        return false;
    }

    /** Chunk columns ordered from the chunk's middle outward, so the spawn lands near the candidate. */
    private static final int[][] COLUMN_ORDER = buildColumnOrder();

    private static int[][] buildColumnOrder() {
        List<int[]> cols = new ArrayList<>();
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) cols.add(new int[] {x, z});
        cols.sort(Comparator.comparingInt(c -> (c[0] - 8) * (c[0] - 8) + (c[1] - 8) * (c[1] - 8)));
        return cols.toArray(new int[0][]);
    }

    /** A safe standing spot in the candidate's chunk or one of its 8 neighbours (this generates those chunks). */
    @Nullable
    private static BlockPos safeSpotNear(ServerLevel level, int x, int z, int maxWaterColumns) {
        int cx = x >> 4, cz = z >> 4;
        int[][] order = {{0, 0}, {1, 0}, {0, 1}, {-1, 0}, {0, -1}, {1, 1}, {-1, 1}, {-1, -1}, {1, -1}};
        for (int[] o : order) {
            BlockPos pos = safeSpotInChunk(level, cx + o[0], cz + o[1], maxWaterColumns);
            if (pos != null) return pos;
        }
        return null;
    }

    /**
     * The standing position (feet) of the safe spot nearest the chunk's middle, or null. Rules: the chunk has at most
     * {@code maxWaterColumns} water columns (skips marshes, tidal flats and shores); the ground is at or above sea level,
     * not fluid and not in {@code #terranatalis:not_spawn_ground}; its top face is full, or it is a thin layer (snow,
     * leaf litter) on full ground; and two blocks of air above.
     */
    @Nullable
    public static BlockPos safeSpotInChunk(ServerLevel level, int chunkX, int chunkZ, int maxWaterColumns) {
        LevelChunk chunk = level.getChunk(chunkX, chunkZ);
        int wet = 0;
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                // MOTION_BLOCKING counts solids and fluids, OCEAN_FLOOR only solids: a column where the first is
                // higher has water (or another fluid) on top. WORLD_SURFACE would also count grass and flowers.
                int top = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, lx, lz);
                int floor = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR, lx, lz);
                if (top > floor) wet++;
            }
        }
        if (wet > maxWaterColumns) return null;
        BlockPos.MutableBlockPos ground = new BlockPos.MutableBlockPos();
        for (int[] c : COLUMN_ORDER) {
            int y = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c[0], c[1]);
            // The ground must stand above the water line (sea level 63 fills water up to y 62)
            if (y < level.getMinBuildHeight() || y < level.getSeaLevel()) continue;
            ground.set((chunkX << 4) + c[0], y, (chunkZ << 4) + c[1]);
            BlockState state = level.getBlockState(ground);
            if (!state.getFluidState().isEmpty() || state.is(BlockTags.LEAVES) || state.is(NatalisTags.NOT_SPAWN_GROUND)) continue;
            VoxelShape shape = state.getCollisionShape(level, ground);
            if (!Block.isFaceFull(shape, Direction.UP)) {
                // A thin layer (snow, a carpet of leaves) on solid ground is fine to stand on
                BlockPos below = ground.below();
                BlockState under = level.getBlockState(below);
                boolean thin = !shape.isEmpty() && shape.max(Direction.Axis.Y) <= 0.5;
                if (!thin || !under.getFluidState().isEmpty() || under.is(NatalisTags.NOT_SPAWN_GROUND)
                    || !Block.isFaceFull(under.getCollisionShape(level, below), Direction.UP)) continue;
            }
            if (!clear(level, ground.above()) || !clear(level, ground.above(2))) continue;
            return ground.above().immutable();
        }
        return null;
    }

    private static boolean clear(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return s.getFluidState().isEmpty() && s.getCollisionShape(level, pos).isEmpty();
    }
}
