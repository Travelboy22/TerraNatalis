package dev.travelboy.terranatalis.compat.kubejs;

import dev.latvian.mods.kubejs.KubeJSPlugin;
import dev.latvian.mods.kubejs.script.BindingsEvent;
import dev.travelboy.terranatalis.api.TerraNatalisAPI;

/**
 * KubeJS integration (KubeJS 2001), loaded by KubeJS through {@code kubejs.plugins.txt} and only when KubeJS is
 * installed: nothing else in the mod refers to these classes.
 * <ul>
 *   <li>Events in {@code TerraNatalisEvents}: modifyOptions (startup), selectOption, checkSpot and spawnChosen (server).</li>
 *   <li>Binding {@code TerraNatalis}: the static methods of {@link TerraNatalisAPI} (options, climate lookups).</li>
 * </ul>
 */
public class TerraNatalisKubeJSPlugin extends KubeJSPlugin {
    private static boolean listenerRegistered;

    @Override
    public void init() {
        if (!listenerRegistered) {
            listenerRegistered = true;
            TerraNatalisAPI.register(new KubeJSNatalisListener());
        }
    }

    @Override
    public void registerEvents() {
        TerraNatalisJSEvents.GROUP.register();
    }

    @Override
    public void registerBindings(BindingsEvent event) {
        event.add("TerraNatalis", TerraNatalisAPI.class);
    }
}
