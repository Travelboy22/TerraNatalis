package dev.travelboy.terranatalis.api;

/**
 * Hooks into Terra Natalis' spawn choice, for Java mods. Register one with {@link TerraNatalisAPI#register}.
 * The optional KubeJS plugin is one of these listeners: it posts each call as a {@code TerraNatalisEvents} script event.
 * <p>
 * Order when a new world is created: {@link #selectOption} (which option), then for each spot the search finds on real
 * terrain {@link #checkSpot} (keep or reject it), then {@link #spawnChosen} (the final spawn, may be moved).
 * {@link #modifyOptions} runs whenever the options are loaded: on the Create World screen, at world creation and in commands.
 * All methods run on the server thread except {@code modifyOptions}, which also runs on the client's render thread
 * when the Create World screen opens.
 */
public interface NatalisListener {

    /** Add, edit or remove spawn options, with the same keys as the config file. */
    default void modifyOptions(OptionsEditor options) {}

    /** Called once when the overworld's spawn is about to be placed; may pick another option. */
    default void selectOption(SelectOptionContext context) {}

    /** Called for each spot that passed the climate and terrain checks; may reject it so the search goes on. */
    default void checkSpot(SpotCheckContext context) {}

    /** Called once the world spawn is placed (by Terra Natalis or by TerraFirmaCraft); may move it. */
    default void spawnChosen(SpawnChosenContext context) {}
}
