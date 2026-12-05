package dev.travelboy.terranatalis;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import dev.travelboy.terranatalis.config.NatalisConfig;
import net.neoforged.fml.common.Mod;

/** Terra Natalis: pick the climate a TerraFirmaCraft world starts in. */
@Mod(TerraNatalis.MOD_ID)
public final class TerraNatalis {
    public static final String MOD_ID = "terranatalis";
    public static final Logger LOGGER = LogUtils.getLogger();

    public TerraNatalis() {
        // Writes the default options file on first start, so packs can find and edit it
        NatalisConfig.load();
    }
}
