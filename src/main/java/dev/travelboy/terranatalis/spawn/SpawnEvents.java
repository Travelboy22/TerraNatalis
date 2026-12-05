package dev.travelboy.terranatalis.spawn;

import dev.travelboy.terranatalis.TerraNatalis;
import dev.travelboy.terranatalis.config.NatalisConfig;
import dev.travelboy.terranatalis.config.SpawnOption;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

@EventBusSubscriber(modid = TerraNatalis.MOD_ID)
public final class SpawnEvents {
    private SpawnEvents() {}

    /**
     * Runs before TFC's own spawn placement (normal priority). A climate option that finds a spot sets the
     * spawn and cancels the event, so TFC and vanilla skip theirs. Otherwise TFC places the spawn as usual.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onCreateSpawn(LevelEvent.CreateSpawnPosition event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;

        NatalisConfig config = NatalisConfig.load();
        String picked = PendingChoice.take();
        SpawnOption option = config.resolve(picked);
        NatalisSpawnData data = NatalisSpawnData.get(level);

        if (!option.usesClimate()) {
            TerraNatalis.LOGGER.info("Terra Natalis: option '{}' leaves the spawn to TerraFirmaCraft", option.id());
            data.record(option.id(), "tfc_default", null);
            return;
        }
        var search = SpawnSearch.of(level);
        if (search.isEmpty()) {
            TerraNatalis.LOGGER.info("Terra Natalis: this world does not use TerraFirmaCraft's generator; spawn unchanged");
            data.record(option.id(), "not_tfc", null);
            return;
        }
        SpawnSearch.Result result = search.get().findSpawn(level, option, config);
        if (result == null) {
            TerraNatalis.LOGGER.warn("Terra Natalis: no spot for '{}' within the search radius; TerraFirmaCraft places the spawn instead", option.id());
            data.record(option.id(), "not_found", null);
            return;
        }
        event.getSettings().setSpawn(result.pos(), 0.0F);
        event.setCanceled(true);
        data.record(option.id(), "found", result);
        TerraNatalis.LOGGER.info("Terra Natalis: '{}' spawn at {} {} {}: average {} C, rainfall {} mm ({} samples, {} candidates, {} ms)",
            option.id(), result.pos().getX(), result.pos().getY(), result.pos().getZ(),
            String.format("%.1f", result.averageTemp()), String.format("%.0f", result.rainfall()),
            result.samples(), result.candidatesTried(), result.millis());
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
