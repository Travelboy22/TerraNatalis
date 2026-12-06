package dev.travelboy.terranatalis.config;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.travelboy.terranatalis.TerraNatalis;
import dev.travelboy.terranatalis.api.OptionsEditor;
import dev.travelboy.terranatalis.spawn.NatalisHooks;
import net.minecraftforge.fml.loading.FMLPaths;

/**
 * The spawn options and search settings, read from {@code config/terranatalis-spawn-options.json}.
 * <p>
 * The file is read again every time it is needed (Create World screen, world creation, commands), so a pack can
 * change it without a restart. After reading, the {@code modifyOptions} hook runs (KubeJS startup scripts and Java
 * listeners, see {@link NatalisHooks}) on the raw JSON, so scripts can add, edit or remove options with the same keys
 * as the file. This is a JSON file rather than a TOML config because the option list is a list of objects.
 *
 * @param defaultOption     the option the button starts on, and the one a dedicated server uses
 * @param showButton        false hides the Spawn button, so every new world uses the default option
 * @param searchRadius      how far from the center the search looks, in blocks
 * @param searchStep        distance between climate samples, in blocks
 * @param fullDetailRings   rings of samples searched in full before the walk thins out
 * @param edgeMargin        the climate must also fit this many blocks away in each direction
 * @param maxSearchSeconds  time limit for one search
 * @param maxCandidates     how many climate matches are checked on real terrain before giving up
 * @param minHeightAboveSea lowest ground allowed, in blocks above sea level
 * @param maxHeightAboveSea highest ground allowed, in blocks above sea level
 * @param maxWaterColumns   a chunk with more water columns than this (of 256) is not used for the spawn
 * @param rejectRadius      candidates this close to one that failed on real terrain are skipped
 * @param candidatePool     climate matches gathered before the best ones (by landform, river, coast) are tried
 * @param poolWindow        the pool only takes matches this many blocks beyond the first one
 * @param landCheckRadius   most of the ground within this radius must be land, so the spawn is not on a small island
 * @param minLandFraction   share of the land check points (16 points) that must be land, 0 to 1
 * @param waterBonusRadius  a river or coast this close to a candidate makes it preferred
 * @param landforms         TFC landforms (biome ids or {@code #tags}) the search may use
 * @param preferredLandforms landforms that are tried first among the climate matches
 */
public record NatalisConfig(String defaultOption, boolean showButton, int searchRadius, int searchStep, int fullDetailRings,
                            int edgeMargin, int maxSearchSeconds, int maxCandidates, int minHeightAboveSea, int maxHeightAboveSea,
                            int maxWaterColumns, int rejectRadius, int candidatePool, int poolWindow, int landCheckRadius, float minLandFraction,
                            int waterBonusRadius, List<String> landforms, List<String> preferredLandforms, List<SpawnOption> options) {

    public static final String FILE_NAME = "terranatalis-spawn-options.json";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public NatalisConfig {
        landforms = List.copyOf(landforms);
        preferredLandforms = List.copyOf(preferredLandforms);
        options = List.copyOf(options);
    }

    public Optional<SpawnOption> find(@Nullable String id) {
        if (id == null) return Optional.empty();
        return options.stream().filter(o -> o.id().equals(id)).findFirst();
    }

    /** The option with the given id, else the default option, else the first one. */
    public SpawnOption resolve(@Nullable String id) {
        return find(id).or(() -> find(defaultOption)).orElse(options.get(0));
    }

    public SpawnOption defaultSpawnOption() {
        return resolve(defaultOption);
    }

    // ---- per option values, falling back to the global ones ----

    public int searchRadius(SpawnOption o) {
        return o.searchRadius() != null ? Math.max(0, o.searchRadius()) : searchRadius;
    }

    public int edgeMargin(SpawnOption o) {
        return o.edgeMargin() != null ? Math.max(0, o.edgeMargin()) : edgeMargin;
    }

    public int minHeightAboveSea(SpawnOption o) {
        return o.minHeightAboveSea() != null ? o.minHeightAboveSea() : minHeightAboveSea;
    }

    /** The landforms the search may use for this option: its own list, else the global one. */
    public List<String> landforms(SpawnOption o) {
        return o.landforms().isEmpty() ? landforms : o.landforms();
    }

    public int maxHeightAboveSea(SpawnOption o) {
        return o.maxHeightAboveSea() != null ? o.maxHeightAboveSea() : maxHeightAboveSea;
    }

    // ---- defaults ----

    public static NatalisConfig defaults() {
        List<SpawnOption> o = new ArrayList<>();
        o.add(SpawnOption.climate("latium", "normal", 12, 20, 200, 400));
        o.add(SpawnOption.climate("aethiopia", "easy", 22, 32, 300, 500));
        o.add(SpawnOption.climate("aegyptus", "hard", 20, 35, 0, 100));
        o.add(SpawnOption.climate("germania", "hard", -4, 4, 150, 450));
        o.add(SpawnOption.climate("thule", "extreme", -30, -12, 0, 500));
        o.add(SpawnOption.tfcDefault("fortuna"));
        return new NatalisConfig("latium", true, 24000, 128, 32, 96, 30, 12, 1, 48, 51, 384, 12, 2048, 512, 0.75f, 128,
            List.of("#terranatalis:spawn_landforms"), List.of("#terranatalis:preferred_spawn_landforms"), o);
    }

    // ---- file ----

    public static Path path() {
        return FMLPaths.CONFIGDIR.get().resolve(FILE_NAME);
    }

    /** Writes the default file if there is none yet (called once at startup so packs can find it). */
    public static void writeDefaultsIfMissing() {
        Path file = path();
        if (Files.exists(file)) return;
        try {
            Files.createDirectories(file.getParent());
            try (Writer w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                GSON.toJson(defaults().toJson(), w);
            }
        } catch (IOException e) {
            TerraNatalis.LOGGER.warn("Could not write {}: {}", file, e.toString());
        }
    }

    /** The file's JSON (written first if missing), or the defaults' JSON if it cannot be read. */
    public static JsonObject readJson() {
        writeDefaultsIfMissing();
        Path file = path();
        try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(r).getAsJsonObject();
        } catch (Exception e) {
            TerraNatalis.LOGGER.error("Could not read {}, using the built-in spawn options: {}", file, e.toString());
            return defaults().toJson();
        }
    }

    /** The options in effect: the file, then the modifyOptions hook (scripts), then parsed. */
    public static NatalisConfig load() {
        JsonObject json = readJson();
        NatalisHooks.modifyOptions(new OptionsEditor(json));
        try {
            return fromJson(json);
        } catch (Exception e) {
            TerraNatalis.LOGGER.error("Bad spawn options (from {} or a script), using the built-in ones: {}", FILE_NAME, e.toString());
            return defaults();
        }
    }

    /**
     * Parses the config. Missing global keys take their default; an empty or missing options list gives the
     * built-in options. Options with {@code "enabled": false} and repeated ids are skipped.
     */
    public static NatalisConfig fromJson(JsonObject json) {
        NatalisConfig d = defaults();
        List<SpawnOption> options = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        if (json.has("options")) {
            for (JsonElement e : json.getAsJsonArray("options")) {
                JsonObject o = e.getAsJsonObject();
                if (o.has("enabled") && !o.get("enabled").getAsBoolean()) continue;
                SpawnOption option = SpawnOption.fromJson(o);
                if (!ids.add(option.id())) {
                    TerraNatalis.LOGGER.warn("Spawn option '{}' is listed twice; the first one is used", option.id());
                    continue;
                }
                options.add(option);
            }
        }
        if (options.isEmpty()) options = d.options();
        return new NatalisConfig(
            json.has("default_option") ? json.get("default_option").getAsString() : d.defaultOption(),
            !json.has("show_button") || json.get("show_button").getAsBoolean(),
            Math.max(256, intOr(json, "search_radius", d.searchRadius())),
            Math.max(16, intOr(json, "search_step", d.searchStep())),
            Math.max(1, intOr(json, "full_detail_rings", d.fullDetailRings())),
            Math.max(0, intOr(json, "edge_margin", d.edgeMargin())),
            Math.max(1, intOr(json, "max_search_seconds", d.maxSearchSeconds())),
            Math.max(1, intOr(json, "max_candidates", d.maxCandidates())),
            intOr(json, "min_height_above_sea", d.minHeightAboveSea()),
            Math.max(1, intOr(json, "max_height_above_sea", d.maxHeightAboveSea())),
            Math.max(0, Math.min(256, intOr(json, "max_water_columns", d.maxWaterColumns()))),
            Math.max(0, intOr(json, "reject_radius", d.rejectRadius())),
            Math.max(1, intOr(json, "candidate_pool", d.candidatePool())),
            Math.max(0, intOr(json, "pool_window", d.poolWindow())),
            Math.max(0, intOr(json, "land_check_radius", d.landCheckRadius())),
            Math.max(0f, Math.min(1f, json.has("min_land_fraction") ? json.get("min_land_fraction").getAsFloat() : d.minLandFraction())),
            Math.max(0, intOr(json, "water_bonus_radius", d.waterBonusRadius())),
            stringsOr(json, "landforms", d.landforms()),
            stringsOr(json, "preferred_landforms", d.preferredLandforms()),
            options);
    }

    public JsonObject toJson() {
        JsonObject j = new JsonObject();
        JsonArray help = new JsonArray();
        help.add("Terra Natalis spawn options. Changes apply to the next world created; no restart needed. Full list of keys: see the mod's README.");
        help.add("default_option: the option the Create World screen starts on, and the one a dedicated server uses.");
        help.add("show_button: false hides the Spawn button, so every new world uses default_option.");
        help.add("search_radius: how far (blocks) from the TFC spawn center to look. search_step: distance between samples.");
        help.add("full_detail_rings: rings of samples searched in full; further out the search samples more sparsely.");
        help.add("edge_margin: the climate must also fit this many blocks away in each direction, so the spawn is not on the edge of a zone.");
        help.add("min_height_above_sea / max_height_above_sea: the lowest and highest ground allowed (sea level is y 63).");
        help.add("max_water_columns: a chunk with more water columns than this (of 256) is not used. reject_radius: skip candidates this close to one that failed.");
        help.add("landforms: TFC landforms (biome ids or #tags) a spawn may be on; preferred_landforms are tried first. Defaults are the tags");
        help.add("#terranatalis:spawn_landforms (plains, lowlands, hills, river valleys...) and #terranatalis:preferred_spawn_landforms.");
        help.add("candidate_pool: climate matches gathered (within pool_window blocks beyond the first), then the best (preferred landform,");
        help.add("river or coast within water_bonus_radius) are tried first.");
        help.add("land_check_radius / min_land_fraction: most ground within that radius must be land, so the spawn is not on a small island.");
        help.add("Each option: id, mode (climate or tfc_default), difficulty (easy, normal, hard, extreme, varies),");
        help.add("temperature [min, max] in C (yearly average at the spawn's height), rainfall [min, max] in mm (yearly).");
        help.add("Optional per option: enabled, name, climate, description (text instead of the lang keys terranatalis.option.<id>,");
        help.add("terranatalis.option.<id>.climate and terranatalis.option.<id>.tooltip), center_x, center_z, search_radius,");
        help.add("min_height_above_sea, max_height_above_sea, edge_margin, landforms, biomes and exclude_biomes (biome ids or #tags).");
        j.add("_help", help);
        j.addProperty("default_option", defaultOption);
        j.addProperty("show_button", showButton);
        j.addProperty("search_radius", searchRadius);
        j.addProperty("search_step", searchStep);
        j.addProperty("full_detail_rings", fullDetailRings);
        j.addProperty("edge_margin", edgeMargin);
        j.addProperty("max_search_seconds", maxSearchSeconds);
        j.addProperty("max_candidates", maxCandidates);
        j.addProperty("min_height_above_sea", minHeightAboveSea);
        j.addProperty("max_height_above_sea", maxHeightAboveSea);
        j.addProperty("max_water_columns", maxWaterColumns);
        j.addProperty("reject_radius", rejectRadius);
        j.addProperty("candidate_pool", candidatePool);
        j.addProperty("pool_window", poolWindow);
        j.addProperty("land_check_radius", landCheckRadius);
        j.addProperty("min_land_fraction", minLandFraction);
        j.addProperty("water_bonus_radius", waterBonusRadius);
        JsonArray lf = new JsonArray();
        landforms.forEach(lf::add);
        j.add("landforms", lf);
        JsonArray plf = new JsonArray();
        preferredLandforms.forEach(plf::add);
        j.add("preferred_landforms", plf);
        JsonArray arr = new JsonArray();
        for (SpawnOption o : options) arr.add(o.toJson());
        j.add("options", arr);
        return j;
    }

    private static List<String> stringsOr(JsonObject o, String key, List<String> def) {
        if (!o.has(key) || o.get(key).isJsonNull()) return def;
        List<String> out = new ArrayList<>();
        if (o.get(key).isJsonArray()) o.getAsJsonArray(key).forEach(e -> out.add(e.getAsString()));
        else out.add(o.get(key).getAsString());
        return out;
    }

    private static int intOr(JsonObject o, String key, int def) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsInt() : def;
    }
}
