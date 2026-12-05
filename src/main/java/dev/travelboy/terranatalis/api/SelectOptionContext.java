package dev.travelboy.terranatalis.api;

import java.util.List;

import dev.travelboy.terranatalis.TerraNatalis;
import dev.travelboy.terranatalis.config.NatalisConfig;
import dev.travelboy.terranatalis.config.SpawnOption;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/**
 * Which spawn option a new world uses. Starts as the option picked on the Spawn button, or the config's
 * {@code default_option} on a dedicated server (and when the button is hidden).
 */
public final class SelectOptionContext {
    private final ServerLevel level;
    private final NatalisConfig config;
    private final boolean fromButton;
    private SpawnOption option;

    public SelectOptionContext(ServerLevel level, NatalisConfig config, SpawnOption option, boolean fromButton) {
        this.level = level;
        this.config = config;
        this.option = option;
        this.fromButton = fromButton;
    }

    public ServerLevel getLevel() {
        return level;
    }

    public MinecraftServer getServer() {
        return level.getServer();
    }

    /** The chosen option's id. */
    public String getOption() {
        return option.id();
    }

    public SpawnOption getSpawnOption() {
        return option;
    }

    /** True when a player picked the option on the Create World screen; false for a server's default. */
    public boolean isFromButton() {
        return fromButton;
    }

    /** All option ids, in button order. */
    public List<String> getOptions() {
        return config.options().stream().map(SpawnOption::id).toList();
    }

    /** Use another option. Unknown ids are ignored with a warning. */
    public void setOption(String id) {
        config.find(id).ifPresentOrElse(o -> option = o,
            () -> TerraNatalis.LOGGER.warn("selectOption: no spawn option '{}', keeping '{}'", id, option.id()));
    }
}
