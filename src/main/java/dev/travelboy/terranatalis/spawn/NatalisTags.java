package dev.travelboy.terranatalis.spawn;

import java.util.List;

import dev.travelboy.terranatalis.TerraNatalis;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;

/**
 * Data pack tags that steer the spawn (in {@code data/terranatalis/tags/...}), and the matcher for the per option
 * {@code biomes} / {@code exclude_biomes} lists.
 */
public final class NatalisTags {
    /** Biomes no spawn is ever placed in, for every option. Empty by default. */
    public static final TagKey<Biome> NOT_SPAWN_BIOMES = TagKey.create(Registries.BIOME, id("not_spawn_biomes"));
    /** Blocks a player is never spawned on top of. Default: leaves and ice. */
    public static final TagKey<Block> NOT_SPAWN_GROUND = TagKey.create(Registries.BLOCK, id("not_spawn_ground"));

    private NatalisTags() {}

    @SuppressWarnings("removal") // the constructor is the 1.20.1 way; 1.21 replaced it with fromNamespaceAndPath
    private static ResourceLocation id(String path) {
        return new ResourceLocation(TerraNatalis.MOD_ID, path);
    }

    /** True if the biome is one of the entries: a biome id ({@code tfc:plains}) or a tag ({@code #minecraft:is_forest}). */
    public static boolean matchesAny(Holder<Biome> biome, List<String> entries) {
        for (String s : entries) {
            if (s.startsWith("#")) {
                ResourceLocation tag = ResourceLocation.tryParse(s.substring(1));
                if (tag != null && biome.is(TagKey.create(Registries.BIOME, tag))) return true;
            } else {
                ResourceLocation rl = ResourceLocation.tryParse(s);
                if (rl != null && biome.is(rl)) return true;
            }
        }
        return false;
    }
}
