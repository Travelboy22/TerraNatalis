package dev.travelboy.terranatalis.compat.kubejs;

import java.util.List;

import dev.latvian.mods.kubejs.level.KubeLevelEvent;
import dev.travelboy.terranatalis.api.SelectOptionContext;
import net.minecraft.world.level.Level;

/** {@code TerraNatalisEvents.selectOption(event => { ... })}: which option a new world uses. */
public class SelectOptionKubeEvent implements KubeLevelEvent {
    private final SelectOptionContext context;

    public SelectOptionKubeEvent(SelectOptionContext context) {
        this.context = context;
    }

    @Override public Level getLevel() { return context.getLevel(); }
    /** The chosen option's id. */
    public String getOption() { return context.getOption(); }
    /** True when a player picked it on the Create World screen. */
    public boolean isFromButton() { return context.isFromButton(); }
    /** All option ids. */
    public List<String> getOptions() { return context.getOptions(); }
    public void setOption(String id) { context.setOption(id); }
}
