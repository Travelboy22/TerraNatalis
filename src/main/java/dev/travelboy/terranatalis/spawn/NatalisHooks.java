package dev.travelboy.terranatalis.spawn;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import dev.travelboy.terranatalis.TerraNatalis;
import dev.travelboy.terranatalis.api.NatalisListener;
import dev.travelboy.terranatalis.api.OptionsEditor;
import dev.travelboy.terranatalis.api.SelectOptionContext;
import dev.travelboy.terranatalis.api.SpawnChosenContext;
import dev.travelboy.terranatalis.api.SpotCheckContext;

/**
 * Calls the registered {@link NatalisListener}s (Java mods and the KubeJS plugin). A listener that throws is logged
 * and skipped, so a broken script never stops a world from being created.
 */
public final class NatalisHooks {
    private static final List<NatalisListener> LISTENERS = new CopyOnWriteArrayList<>();
    /** Set while modifyOptions runs, so a listener that reads the options does not run the hook again. */
    private static final ThreadLocal<Boolean> MODIFYING = ThreadLocal.withInitial(() -> false);

    private NatalisHooks() {}

    public static void register(NatalisListener listener) {
        LISTENERS.add(listener);
    }

    public static void modifyOptions(OptionsEditor editor) {
        if (MODIFYING.get()) return;
        MODIFYING.set(true);
        try {
            for (NatalisListener l : LISTENERS) {
                try {
                    l.modifyOptions(editor);
                } catch (Exception e) {
                    TerraNatalis.LOGGER.error("Terra Natalis: modifyOptions listener failed", e);
                }
            }
        } finally {
            MODIFYING.set(false);
        }
    }

    public static void selectOption(SelectOptionContext context) {
        for (NatalisListener l : LISTENERS) {
            try {
                l.selectOption(context);
            } catch (Exception e) {
                TerraNatalis.LOGGER.error("Terra Natalis: selectOption listener failed", e);
            }
        }
    }

    public static void checkSpot(SpotCheckContext context) {
        for (NatalisListener l : LISTENERS) {
            if (context.isRejected()) return;
            try {
                l.checkSpot(context);
            } catch (Exception e) {
                TerraNatalis.LOGGER.error("Terra Natalis: checkSpot listener failed", e);
            }
        }
    }

    public static void spawnChosen(SpawnChosenContext context) {
        for (NatalisListener l : LISTENERS) {
            try {
                l.spawnChosen(context);
            } catch (Exception e) {
                TerraNatalis.LOGGER.error("Terra Natalis: spawnChosen listener failed", e);
            }
        }
    }
}
