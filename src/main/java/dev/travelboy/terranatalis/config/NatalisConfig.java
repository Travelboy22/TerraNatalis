package dev.travelboy.terranatalis.config;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.travelboy.terranatalis.TerraNatalis;
import net.neoforged.fml.loading.FMLPaths;

/**
 * The spawn options and search settings, read from {@code config/terranatalis-spawn-options.json}.
 * The file is read again every time it is needed (Create World screen, world creation, commands),
 * so a pack can change it without a restart.
 */
public record NatalisConfig(String defaultOption, int searchRadius, int searchStep, int edgeMargin,
                            int maxSearchSeconds, int maxCandidates, int maxHeightAboveSea, List<SpawnOption> options) {

    public static final String FILE_NAME = "terranatalis-spawn-options.json";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public Optional<SpawnOption> find(String id) {
        if (id == null) return Optional.empty();
        return options.stream().filter(o -> o.id().equals(id)).findFirst();
    }

    /** The option with the given id, else the default option, else the first one. */
    public SpawnOption resolve(String id) {
        return find(id).or(() -> find(defaultOption)).orElse(options.get(0));
    }

    public SpawnOption defaultSpawnOption() {
        return resolve(defaultOption);
    }

    // ---- defaults ----

    public static NatalisConfig defaults() {
        List<SpawnOption> o = new ArrayList<>();
        o.add(climate("latium", "normal", 12, 20, 200, 400));
        o.add(climate("aethiopia", "easy", 22, 32, 300, 500));
        o.add(climate("aegyptus", "hard", 20, 35, 0, 100));
        o.add(climate("germania", "hard", -4, 4, 150, 450));
        o.add(climate("thule", "extreme", -30, -12, 0, 500));
        o.add(new SpawnOption("fortuna", SpawnOption.Mode.TFC_DEFAULT, null, null, null, "varies", -1000, 1000, -1000, 1000, null, null, null, null));
        return new NatalisConfig("latium", 24000, 128, 96, 30, 12, 48, List.copyOf(o));
    }

    private static SpawnOption climate(String id, String difficulty, float tMin, float tMax, float rMin, float rMax) {
        return new SpawnOption(id, SpawnOption.Mode.CLIMATE, null, null, null, difficulty, tMin, tMax, rMin, rMax, null, null, null, null);
    }

    // ---- file ----

    public static Path path() {
        return FMLPaths.CONFIGDIR.get().resolve(FILE_NAME);
    }

    /** Reads the file, writing the defaults first if it is missing. Falls back to the defaults on any error. */
    public static NatalisConfig load() {
        Path file = path();
        if (!Files.exists(file)) {
            NatalisConfig d = defaults();
            try {
                Files.createDirectories(file.getParent());
                try (Writer w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                    GSON.toJson(d.toJson(), w);
                }
            } catch (IOException e) {
                TerraNatalis.LOGGER.warn("Could not write {}: {}", file, e.toString());
            }
            return d;
        }
        try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return fromJson(JsonParser.parseReader(r).getAsJsonObject());
        } catch (Exception e) {
            TerraNatalis.LOGGER.error("Could not read {}, using the built-in spawn options: {}", file, e.toString());
            return defaults();
        }
    }

    public static NatalisConfig fromJson(JsonObject json) {
        NatalisConfig d = defaults();
        List<SpawnOption> options = new ArrayList<>();
        if (json.has("options")) {
            for (JsonElement e : json.getAsJsonArray("options")) {
                JsonObject o = e.getAsJsonObject();
                String id = o.get("id").getAsString();
                float[] t = range(o, "temperature");
                float[] r = range(o, "rainfall");
                options.add(new SpawnOption(id,
                    SpawnOption.Mode.parse(str(o, "mode")),
                    str(o, "name"), str(o, "climate"), str(o, "description"),
                    o.has("difficulty") ? o.get("difficulty").getAsString() : "normal",
                    t[0], t[1], r[0], r[1],
                    integer(o, "center_x"), integer(o, "center_z"), integer(o, "search_radius"), integer(o, "max_height_above_sea")));
            }
        }
        if (options.isEmpty()) options = d.options();
        return new NatalisConfig(
            json.has("default_option") ? json.get("default_option").getAsString() : d.defaultOption(),
            Math.max(256, intOr(json, "search_radius", d.searchRadius())),
            Math.max(16, intOr(json, "search_step", d.searchStep())),
            Math.max(0, intOr(json, "edge_margin", d.edgeMargin())),
            Math.max(1, intOr(json, "max_search_seconds", d.maxSearchSeconds())),
            Math.max(1, intOr(json, "max_candidates", d.maxCandidates())),
            Math.max(1, intOr(json, "max_height_above_sea", d.maxHeightAboveSea())),
            List.copyOf(options));
    }

    public JsonObject toJson() {
        JsonObject j = new JsonObject();
        JsonArray help = new JsonArray();
        help.add("Terra Natalis spawn options. Changes apply to the next world created; no restart needed.");
        help.add("default_option: the option the Create World screen starts on, and the one a dedicated server uses.");
        help.add("search_radius: how far (blocks) from the TFC spawn center to look. search_step: distance between samples.");
        help.add("edge_margin: the climate must also fit this many blocks away in each direction, so the spawn is not on the edge of a zone.");
        help.add("max_height_above_sea: the highest ground allowed, so a cold start is a cold land, not a cold hilltop.");
        help.add("Each option: id, mode (climate or tfc_default), difficulty (easy, normal, hard, extreme, varies),");
        help.add("temperature [min, max] in C (yearly average at the spawn's height), rainfall [min, max] in mm (yearly).");
        help.add("Optional per option: name, climate, description (text instead of the lang keys terranatalis.option.<id>,");
        help.add("terranatalis.option.<id>.climate and terranatalis.option.<id>.tooltip), center_x, center_z, search_radius, max_height_above_sea.");
        j.add("_help", help);
        j.addProperty("default_option", defaultOption);
        j.addProperty("search_radius", searchRadius);
        j.addProperty("search_step", searchStep);
        j.addProperty("edge_margin", edgeMargin);
        j.addProperty("max_search_seconds", maxSearchSeconds);
        j.addProperty("max_candidates", maxCandidates);
        j.addProperty("max_height_above_sea", maxHeightAboveSea);
        JsonArray arr = new JsonArray();
        for (SpawnOption o : options) {
            JsonObject e = new JsonObject();
            e.addProperty("id", o.id());
            e.addProperty("mode", o.mode().serialized());
            e.addProperty("difficulty", o.difficulty());
            if (o.name() != null) e.addProperty("name", o.name());
            if (o.climate() != null) e.addProperty("climate", o.climate());
            if (o.description() != null) e.addProperty("description", o.description());
            if (o.usesClimate()) {
                e.add("temperature", pair(o.minTemp(), o.maxTemp()));
                e.add("rainfall", pair(o.minRain(), o.maxRain()));
            }
            if (o.centerX() != null) e.addProperty("center_x", o.centerX());
            if (o.centerZ() != null) e.addProperty("center_z", o.centerZ());
            if (o.searchRadius() != null) e.addProperty("search_radius", o.searchRadius());
            if (o.maxHeightAboveSea() != null) e.addProperty("max_height_above_sea", o.maxHeightAboveSea());
            arr.add(e);
        }
        j.add("options", arr);
        return j;
    }

    private static JsonArray pair(float a, float b) {
        JsonArray p = new JsonArray();
        p.add(a);
        p.add(b);
        return p;
    }

    private static float[] range(JsonObject o, String key) {
        if (!o.has(key)) return new float[] {-1000f, 1000f};
        JsonArray a = o.getAsJsonArray(key);
        float x = a.get(0).getAsFloat(), y = a.get(1).getAsFloat();
        return new float[] {Math.min(x, y), Math.max(x, y)};
    }

    private static String str(JsonObject o, String key) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : null;
    }

    private static Integer integer(JsonObject o, String key) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsInt() : null;
    }

    private static int intOr(JsonObject o, String key, int def) {
        return o.has(key) ? o.get(key).getAsInt() : def;
    }
}
