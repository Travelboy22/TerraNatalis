package dev.travelboy.terranatalis.api;

import org.jetbrains.annotations.Nullable;

import dev.travelboy.terranatalis.config.SpawnOption;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/**
 * The world spawn of a new world, after it was placed. {@link #getOutcome()} says who placed it:
 * {@code found} (Terra Natalis found a spot), {@code tfc_default} (the option leaves it to TerraFirmaCraft) or
 * {@code not_found} (nothing fit, TerraFirmaCraft placed it). {@link #setPos} moves the spawn; the game then uses
 * that spot as it is, so pick one a player can stand on.
 */
public final class SpawnChosenContext {
    private final ServerLevel level;
    private final SpawnOption option;
    private final String outcome;
    private final BlockPos original;
    private final float averageTemperature, rainfall;
    @Nullable private BlockPos moved;

    public SpawnChosenContext(ServerLevel level, SpawnOption option, String outcome, BlockPos pos, float averageTemperature, float rainfall) {
        this.level = level;
        this.option = option;
        this.outcome = outcome;
        this.original = pos;
        this.averageTemperature = averageTemperature;
        this.rainfall = rainfall;
    }

    public ServerLevel getLevel() {
        return level;
    }

    public MinecraftServer getServer() {
        return level.getServer();
    }

    public String getOption() {
        return option.id();
    }

    public SpawnOption getSpawnOption() {
        return option;
    }

    /** found, tfc_default or not_found. */
    public String getOutcome() {
        return outcome;
    }

    /** The spawn (after any {@link #setPos} call). */
    public BlockPos getPos() {
        return moved != null ? moved : original;
    }

    /** Yearly average temperature at the original spawn's height, in degrees Celsius. */
    public float getAverageTemperature() {
        return averageTemperature;
    }

    /** Yearly rainfall at the original spawn, in mm. */
    public float getRainfall() {
        return rainfall;
    }

    public void setPos(BlockPos pos) {
        this.moved = pos.immutable();
    }

    public void setPos(int x, int y, int z) {
        this.moved = new BlockPos(x, y, z);
    }

    /** The new spawn if a listener moved it, else null. */
    @Nullable
    public BlockPos getMovedPos() {
        return moved;
    }
}
