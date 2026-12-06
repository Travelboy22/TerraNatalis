package dev.travelboy.terranatalis.api;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import dev.travelboy.terranatalis.config.NatalisConfig;
import dev.travelboy.terranatalis.config.SpawnOption;
import dev.travelboy.terranatalis.spawn.NatalisHooks;
import dev.travelboy.terranatalis.spawn.NatalisSpawnData;
import dev.travelboy.terranatalis.spawn.SpawnSearch;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/**
 * Public entry points for other mods and for scripts (the KubeJS binding {@code TerraNatalis}).
 * The climate methods read TerraFirmaCraft's world generation layers, so they work for land that was never
 * generated, and never generate chunks. They return {@code NaN} in a world that does not use TFC's generator.
 */
public final class TerraNatalisAPI {
    private TerraNatalisAPI() {}

    /** Adds a Java listener for the spawn hooks. */
    public static void register(NatalisListener listener) {
        NatalisHooks.register(listener);
    }

    /** The ids of the spawn options in effect (config file plus script changes), in button order. */
    public static List<String> getOptions() {
        return NatalisConfig.load().options().stream().map(SpawnOption::id).toList();
    }

    /** The option a dedicated server uses and the button starts on. */
    public static String getDefaultOption() {
        return NatalisConfig.load().defaultSpawnOption().id();
    }

    /** True if the level uses TerraFirmaCraft's generator, so the climate methods work. */
    public static boolean isTfcWorld(ServerLevel level) {
        return SpawnSearch.of(level).isPresent();
    }

    /** Yearly average temperature in degrees Celsius at a column's estimated surface. */
    public static float getAverageTemperature(ServerLevel level, int x, int z) {
        return SpawnSearch.of(level).map(s -> {
            SpawnSearch.Climate c = s.climateAt(x, z);
            return SpawnSearch.averageTempAtHeight(c.seaLevelTemp(), s.estimatedSurface(level, x, z));
        }).orElse(Float.NaN);
    }

    /** Yearly average temperature in degrees Celsius at a given height. */
    public static float getAverageTemperature(ServerLevel level, int x, int y, int z) {
        return SpawnSearch.of(level).map(s -> SpawnSearch.averageTempAtHeight(s.climateAt(x, z).seaLevelTemp(), y)).orElse(Float.NaN);
    }

    /** Yearly rainfall in mm. */
    public static float getRainfall(ServerLevel level, int x, int z) {
        return SpawnSearch.of(level).map(s -> s.climateAt(x, z).rainfall()).orElse(Float.NaN);
    }

    /** TerraFirmaCraft's estimate of the terrain height at a column (height noise only). */
    public static int getEstimatedSurface(ServerLevel level, int x, int z) {
        return SpawnSearch.of(level).map(s -> s.estimatedSurface(level, x, z)).orElse(level.getSeaLevel());
    }

    /**
     * The best column that fits an option's climate and landform rules (the first pool of matches, ranked by landform,
     * river and coast), at its estimated height.
     * Only the climate search runs (no chunks are generated), like {@code /terranatalis find}. Null if nothing fits.
     */
    @Nullable
    public static BlockPos findClimate(ServerLevel level, String optionId) {
        NatalisConfig config = NatalisConfig.load();
        SpawnOption option = config.find(optionId).orElse(null);
        if (option == null || !option.usesClimate()) return null;
        return SpawnSearch.of(level).map(s -> s.bestCandidate(level, option, config))
            .map(c -> new BlockPos(c.x(), c.estimatedY(), c.z())).orElse(null);
    }

    /** The option this world was created with, or an empty string for a world made without the mod. */
    public static String getWorldOption(MinecraftServer server) {
        return NatalisSpawnData.get(server.overworld()).optionId;
    }

    /** How this world's spawn was placed: found, tfc_default, not_found, not_tfc, or empty. */
    public static String getWorldOutcome(MinecraftServer server) {
        return NatalisSpawnData.get(server.overworld()).outcome;
    }
}
