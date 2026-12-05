package dev.travelboy.terranatalis.compat.kubejs;

import dev.latvian.mods.kubejs.level.KubeLevelEvent;
import dev.travelboy.terranatalis.api.SpotCheckContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** {@code TerraNatalisEvents.checkSpot(event => { ... })}: keep or reject a spot found on real terrain. */
public class CheckSpotKubeEvent implements KubeLevelEvent {
    private final SpotCheckContext context;

    public CheckSpotKubeEvent(SpotCheckContext context) {
        this.context = context;
    }

    @Override public Level getLevel() { return context.getLevel(); }
    public String getOption() { return context.getOption(); }
    /** Where the player would stand. */
    public BlockPos getPos() { return context.getPos(); }
    /** The block under the player's feet. */
    public BlockState getGround() { return context.getGround(); }
    /** The biome id, for example tfc:plains. */
    public String getBiomeId() { return context.getBiomeId(); }
    public float getAverageTemperature() { return context.getAverageTemperature(); }
    public float getRainfall() { return context.getRainfall(); }
    public void reject() { context.reject(); }
}
