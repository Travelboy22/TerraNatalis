package dev.travelboy.terranatalis.compat.kubejs;

import dev.latvian.mods.kubejs.level.KubeLevelEvent;
import dev.travelboy.terranatalis.api.SpawnChosenContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** {@code TerraNatalisEvents.spawnChosen(event => { ... })}: the new world's spawn, after it was placed. */
public class SpawnChosenKubeEvent implements KubeLevelEvent {
    private final SpawnChosenContext context;

    public SpawnChosenKubeEvent(SpawnChosenContext context) {
        this.context = context;
    }

    @Override public Level getLevel() { return context.getLevel(); }
    public String getOption() { return context.getOption(); }
    /** found, tfc_default or not_found. */
    public String getOutcome() { return context.getOutcome(); }
    public BlockPos getPos() { return context.getPos(); }
    public float getAverageTemperature() { return context.getAverageTemperature(); }
    public float getRainfall() { return context.getRainfall(); }
    /** Moves the spawn (the player stands at this position). */
    public void setPos(int x, int y, int z) { context.setPos(x, y, z); }
}
