package dev.travelboy.terranatalis.compat.kubejs;

import dev.latvian.mods.kubejs.event.EventGroup;
import dev.latvian.mods.kubejs.event.EventHandler;

/** The {@code TerraNatalisEvents} script events (KubeJS 2001). */
public interface TerraNatalisJSEvents {
    EventGroup GROUP = EventGroup.of("TerraNatalisEvents");

    /** Startup script: add, edit or remove spawn options. Runs every time the options are loaded. */
    EventHandler MODIFY_OPTIONS = GROUP.startup("modifyOptions", () -> ModifyOptionsKubeEvent.class);
    /** Server script: which option a new world uses; event.setOption('germania'). */
    EventHandler SELECT_OPTION = GROUP.server("selectOption", () -> SelectOptionKubeEvent.class);
    /** Server script: a spot found on real terrain; event.reject() makes the search go on. */
    EventHandler CHECK_SPOT = GROUP.server("checkSpot", () -> CheckSpotKubeEvent.class);
    /** Server script: the new world's spawn is placed; event.setPos(x, y, z) moves it. */
    EventHandler SPAWN_CHOSEN = GROUP.server("spawnChosen", () -> SpawnChosenKubeEvent.class);
}
