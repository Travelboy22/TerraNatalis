package dev.travelboy.terranatalis;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import dev.travelboy.terranatalis.config.NatalisConfig;
import net.minecraftforge.fml.common.Mod;

/**
 * Terra Natalis: pick the climate a TerraFirmaCraft world starts in.
 * <p>
 * Layout: {@code config} (the JSON options file), {@code spawn} (the search, the world creation events, commands),
 * {@code client} and {@code mixin} (the Spawn button), {@code api} (hooks for other mods) and {@code compat.kubejs}
 * (the optional KubeJS plugin, loaded by KubeJS itself through kubejs.plugins.txt).
 */
@Mod(TerraNatalis.MOD_ID)
public final class TerraNatalis {
    public static final String MOD_ID = "terranatalis";
    public static final Logger LOGGER = LogUtils.getLogger();

    public TerraNatalis() {
        // Writes the default options file on first start, so packs can find and edit it
        NatalisConfig.writeDefaultsIfMissing();
    }
}
