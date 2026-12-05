package dev.travelboy.terranatalis.spawn;

import org.jetbrains.annotations.Nullable;

import dev.travelboy.terranatalis.TerraNatalis;
import dev.travelboy.terranatalis.api.SelectOptionContext;
import dev.travelboy.terranatalis.api.SpawnChosenContext;
import dev.travelboy.terranatalis.api.TerraNatalisAPI;
import dev.travelboy.terranatalis.config.NatalisConfig;
import dev.travelboy.terranatalis.config.SpawnOption;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Places the world spawn of a new world. Minecraft fires {@code LevelEvent.CreateSpawnPosition} once, when a world
 * is created and before anyone joins; TFC places its own spawn in a normal priority listener and cancels the event.
 * <ol>
 *   <li>{@link #onCreateSpawn} (HIGH, before TFC): picks the option (button, else config default, then the
 *       selectOption hook) and searches. If a spot is found it sets the spawn and cancels the event, so TFC and
 *       vanilla skip theirs; otherwise TFC places the spawn as usual.</li>
 *   <li>{@link #afterSpawnPlaced} (LOWEST, also for cancelled events): the spawn is now placed by us or by TFC.
 *       Records it and runs the spawnChosen hook, which may move it.</li>
 * </ol>
 */
@Mod.EventBusSubscriber(modid = TerraNatalis.MOD_ID)
public final class SpawnEvents {
    private SpawnEvents() {}

    /** The decision of the first handler, read by the second within the same event. */
    private record Decision(SpawnOption option, String outcome) {}

    @Nullable
    private static Decision decision;

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onCreateSpawn(LevelEvent.CreateSpawnPosition event) {
        decision = null;
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;

        NatalisConfig config = NatalisConfig.load();
        String picked = config.showButton() ? PendingChoice.take() : null;
        PendingChoice.clear();
        SelectOptionContext select = new SelectOptionContext(level, config, config.resolve(picked), picked != null);
        NatalisHooks.selectOption(select);
        SpawnOption option = select.getSpawnOption();
        NatalisSpawnData data = NatalisSpawnData.get(level);

        if (!option.usesClimate()) {
            TerraNatalis.LOGGER.info("Terra Natalis: option '{}' leaves the spawn to TerraFirmaCraft", option.id());
            data.record(option.id(), "tfc_default");
            decision = new Decision(option, "tfc_default");
            return;
        }
        var search = SpawnSearch.of(level);
        if (search.isEmpty()) {
            TerraNatalis.LOGGER.info("Terra Natalis: this world does not use TerraFirmaCraft's generator; spawn unchanged");
            data.record(option.id(), "not_tfc");
            return;
        }
        SpawnSearch.Result result = search.get().findSpawn(level, option, config);
        if (result == null) {
            TerraNatalis.LOGGER.warn("Terra Natalis: no spot for '{}' within the search radius; TerraFirmaCraft places the spawn instead", option.id());
            data.record(option.id(), "not_found");
            decision = new Decision(option, "not_found");
            return;
        }
        event.getSettings().setSpawn(result.pos(), 0.0F);
        event.setCanceled(true);
        data.record(option.id(), "found");
        decision = new Decision(option, "found");
        TerraNatalis.LOGGER.info("Terra Natalis: '{}' spawn at {} {} {}: average {} C, rainfall {} mm ({} samples, {} candidates, {} ms)",
            option.id(), result.pos().getX(), result.pos().getY(), result.pos().getZ(),
            String.format("%.1f", result.averageTemp()), String.format("%.0f", result.rainfall()),
            result.samples(), result.candidatesTried(), result.millis());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void afterSpawnPlaced(LevelEvent.CreateSpawnPosition event) {
        Decision d = decision;
        decision = null;
        if (d == null || !(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        // Not cancelled means nobody has placed the spawn yet (vanilla does it after this event): nothing to report
        if (!event.isCanceled()) return;

        BlockPos pos = level.getSharedSpawnPos();
        SpawnChosenContext chosen = new SpawnChosenContext(level, d.option(), d.outcome(), pos,
            TerraNatalisAPI.getAverageTemperature(level, pos.getX(), pos.getY(), pos.getZ()),
            TerraNatalisAPI.getRainfall(level, pos.getX(), pos.getZ()));
        NatalisHooks.spawnChosen(chosen);
        BlockPos moved = chosen.getMovedPos();
        if (moved != null && !moved.equals(pos)) {
            event.getSettings().setSpawn(moved, 0.0F);
            TerraNatalis.LOGGER.info("Terra Natalis: a spawnChosen listener moved the spawn to {} {} {}", moved.getX(), moved.getY(), moved.getZ());
            pos = moved;
        }
        NatalisSpawnData.get(level).recordSpawn(pos,
            TerraNatalisAPI.getAverageTemperature(level, pos.getX(), pos.getY(), pos.getZ()),
            TerraNatalisAPI.getRainfall(level, pos.getX(), pos.getZ()));
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        PendingChoice.clear();
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        NatalisCommands.register(event.getDispatcher());
    }
}
