package dev.travelboy.terranatalis.compat.kubejs;

import dev.latvian.mods.kubejs.script.ScriptType;
import dev.travelboy.terranatalis.api.NatalisListener;
import dev.travelboy.terranatalis.api.OptionsEditor;
import dev.travelboy.terranatalis.api.SelectOptionContext;
import dev.travelboy.terranatalis.api.SpawnChosenContext;
import dev.travelboy.terranatalis.api.SpotCheckContext;

/** Posts Terra Natalis' hooks as KubeJS events (only when a script listens to them). */
final class KubeJSNatalisListener implements NatalisListener {

    @Override
    public void modifyOptions(OptionsEditor options) {
        if (TerraNatalisJSEvents.MODIFY_OPTIONS.hasListeners()) {
            TerraNatalisJSEvents.MODIFY_OPTIONS.post(ScriptType.STARTUP, new ModifyOptionsKubeEvent(options));
        }
    }

    @Override
    public void selectOption(SelectOptionContext context) {
        if (TerraNatalisJSEvents.SELECT_OPTION.hasListeners()) {
            TerraNatalisJSEvents.SELECT_OPTION.post(ScriptType.SERVER, new SelectOptionKubeEvent(context));
        }
    }

    @Override
    public void checkSpot(SpotCheckContext context) {
        if (TerraNatalisJSEvents.CHECK_SPOT.hasListeners()) {
            TerraNatalisJSEvents.CHECK_SPOT.post(ScriptType.SERVER, new CheckSpotKubeEvent(context));
        }
    }

    @Override
    public void spawnChosen(SpawnChosenContext context) {
        if (TerraNatalisJSEvents.SPAWN_CHOSEN.hasListeners()) {
            TerraNatalisJSEvents.SPAWN_CHOSEN.post(ScriptType.SERVER, new SpawnChosenKubeEvent(context));
        }
    }
}
