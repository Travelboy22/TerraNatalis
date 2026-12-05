package dev.travelboy.terranatalis.api;

import dev.travelboy.terranatalis.config.SpawnOption;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A spot the search found on real terrain: its chunk is generated, the climate fits at its real height and it passed
 * the option's biome lists. {@link #reject()} makes the search move on to the next candidate.
 */
public final class SpotCheckContext {
    private final ServerLevel level;
    private final SpawnOption option;
    private final BlockPos pos;
    private final float averageTemperature, rainfall;
    private boolean rejected;

    public SpotCheckContext(ServerLevel level, SpawnOption option, BlockPos pos, float averageTemperature, float rainfall) {
        this.level = level;
        this.option = option;
        this.pos = pos;
        this.averageTemperature = averageTemperature;
        this.rainfall = rainfall;
    }

    public ServerLevel getLevel() {
        return level;
    }

    public String getOption() {
        return option.id();
    }

    public SpawnOption getSpawnOption() {
        return option;
    }

    /** Where the player would stand (the block above the ground). */
    public BlockPos getPos() {
        return pos;
    }

    /** The block the player would stand on. */
    public BlockState getGround() {
        return level.getBlockState(pos.below());
    }

    public Holder<Biome> getBiome() {
        return level.getBiome(pos);
    }

    /** The biome's id, for example {@code tfc:plains}. */
    public String getBiomeId() {
        return getBiome().unwrapKey().map(k -> k.location().toString()).orElse("");
    }

    /** Yearly average temperature at the spot's height, in degrees Celsius. */
    public float getAverageTemperature() {
        return averageTemperature;
    }

    /** Yearly rainfall in mm. */
    public float getRainfall() {
        return rainfall;
    }

    public void reject() {
        rejected = true;
    }

    public boolean isRejected() {
        return rejected;
    }
}
