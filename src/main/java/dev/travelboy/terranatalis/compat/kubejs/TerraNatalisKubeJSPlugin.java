package dev.travelboy.terranatalis.compat.kubejs;

import dev.latvian.mods.kubejs.event.EventGroupRegistry;
import dev.latvian.mods.kubejs.plugin.KubeJSPlugin;
import dev.latvian.mods.kubejs.script.BindingRegistry;
import dev.travelboy.terranatalis.api.TerraNatalisAPI;

/**
 * KubeJS integration (KubeJS 2101), loaded by KubeJS through {@code kubejs.plugins.txt} and only when KubeJS is
 * installed: nothing else in the mod refers to these classes.
 * <ul>
 *   <li>Events in {@code TerraNatalisEvents}: modifyOptions (startup), selectOption, checkSpot and spawnChosen (server).</li>
 *   <li>Binding {@code TerraNatalis}: the static methods of {@link TerraNatalisAPI} (options, climate lookups).</li>
 * </ul>
 */
public class TerraNatalisKubeJSPlugin implements KubeJSPlugin {
    private static boolean listenerRegistered;

    @Override
    public void init() {
        if (!listenerRegistered) {
            listenerRegistered = true;
            TerraNatalisAPI.register(new KubeJSNatalisListener());
        }
    }

    @Override
    public void registerEvents(EventGroupRegistry registry) {
        registry.register(TerraNatalisJSEvents.GROUP);
    }

    @Override
    public void registerBindings(BindingRegistry bindings) {
        bindings.add("TerraNatalis", TerraNatalisAPI.class);
    }
}
