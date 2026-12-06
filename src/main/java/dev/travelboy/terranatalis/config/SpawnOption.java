package dev.travelboy.terranatalis.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.jetbrains.annotations.Nullable;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * One choice on the Spawn button, read from one entry of the {@code options} list in the config file
 * (see {@link NatalisConfig}). Every field after {@code maxRain} is optional: null means "use the global
 * setting" (or, for the center, the world preset's spawn center).
 *
 * @param id                unique id, also used for the lang keys {@code terranatalis.option.<id>}
 * @param mode              {@link Mode#CLIMATE} searches for a spot in the climate ranges, {@link Mode#TFC_DEFAULT} leaves the spawn to TFC
 * @param name              literal display name, or null to use the lang key
 * @param climate           literal climate word shown in brackets, or null to use the lang key
 * @param description       literal tooltip text, or null to use the lang key
 * @param difficulty        easy, normal, hard, extreme, varies, or any other word (shown grey)
 * @param minTemp           lowest yearly average temperature in degrees Celsius, at the spawn's height
 * @param maxTemp           highest yearly average temperature in degrees Celsius
 * @param minRain           lowest yearly rainfall in mm
 * @param maxRain           highest yearly rainfall in mm
 * @param centerX           where the search starts (block x)
 * @param centerZ           where the search starts (block z)
 * @param searchRadius      how far from the center to look, in blocks
 * @param minHeightAboveSea lowest ground allowed, in blocks above sea level (y 63)
 * @param maxHeightAboveSea highest ground allowed, in blocks above sea level
 * @param edgeMargin        the climate must also fit this many blocks away in each direction
 * @param biomes            biome ids or {@code #tags} the final spot must be in; empty means any spawnable land
 * @param excludeBiomes     biome ids or {@code #tags} the final spot must not be in
 * @param landforms         TFC landforms (biome ids or {@code #tags}) the search may use; empty means the global list
 */
public record SpawnOption(String id, Mode mode, @Nullable String name, @Nullable String climate, @Nullable String description,
                          String difficulty, float minTemp, float maxTemp, float minRain, float maxRain,
                          @Nullable Integer centerX, @Nullable Integer centerZ, @Nullable Integer searchRadius,
                          @Nullable Integer minHeightAboveSea, @Nullable Integer maxHeightAboveSea, @Nullable Integer edgeMargin,
                          List<String> biomes, List<String> excludeBiomes, List<String> landforms) {

    /** The open range used when an option has no temperature or rainfall limits. */
    public static final float OPEN_MIN = -1000f, OPEN_MAX = 1000f;

    public SpawnOption {
        biomes = List.copyOf(biomes);
        excludeBiomes = List.copyOf(excludeBiomes);
        landforms = List.copyOf(landforms);
    }

    public enum Mode {
        CLIMATE, TFC_DEFAULT;

        public static Mode parse(@Nullable String s) {
            if (s == null) return CLIMATE;
            return switch (s.toLowerCase(Locale.ROOT)) {
                case "tfc_default", "tfc", "random", "default" -> TFC_DEFAULT;
                default -> CLIMATE;
            };
        }

        public String serialized() {
            return this == TFC_DEFAULT ? "tfc_default" : "climate";
        }
    }

    /** A climate option with only the required fields (used for the built-in defaults). */
    public static SpawnOption climate(String id, String difficulty, float tMin, float tMax, float rMin, float rMax) {
        return new SpawnOption(id, Mode.CLIMATE, null, null, null, difficulty, tMin, tMax, rMin, rMax,
            null, null, null, null, null, null, List.of(), List.of(), List.of());
    }

    /** An option that leaves the spawn to TerraFirmaCraft (Fortuna). */
    public static SpawnOption tfcDefault(String id) {
        return new SpawnOption(id, Mode.TFC_DEFAULT, null, null, null, "varies", OPEN_MIN, OPEN_MAX, OPEN_MIN, OPEN_MAX,
            null, null, null, null, null, null, List.of(), List.of(), List.of());
    }

    public boolean usesClimate() {
        return mode == Mode.CLIMATE;
    }

    public boolean tempInRange(float t) {
        return t >= minTemp && t <= maxTemp;
    }

    public boolean rainInRange(float r) {
        return r >= minRain && r <= maxRain;
    }

    public boolean matches(float temp, float rain) {
        return tempInRange(temp) && rainInRange(rain);
    }

    // ---- JSON ----

    /** Reads one entry of the options list. Only {@code id} is required. */
    public static SpawnOption fromJson(JsonObject o) {
        String id = o.get("id").getAsString();
        float[] t = range(o, "temperature");
        float[] r = range(o, "rainfall");
        return new SpawnOption(id,
            Mode.parse(str(o, "mode")),
            str(o, "name"), str(o, "climate"), str(o, "description"),
            o.has("difficulty") ? o.get("difficulty").getAsString() : "normal",
            t[0], t[1], r[0], r[1],
            integer(o, "center_x"), integer(o, "center_z"), integer(o, "search_radius"),
            integer(o, "min_height_above_sea"), integer(o, "max_height_above_sea"), integer(o, "edge_margin"),
            strings(o, "biomes"), strings(o, "exclude_biomes"), strings(o, "landforms"));
    }

    /** Writes the entry back; optional fields are left out when unset. */
    public JsonObject toJson() {
        JsonObject e = new JsonObject();
        e.addProperty("id", id);
        e.addProperty("mode", mode.serialized());
        e.addProperty("difficulty", difficulty);
        if (name != null) e.addProperty("name", name);
        if (climate != null) e.addProperty("climate", climate);
        if (description != null) e.addProperty("description", description);
        if (usesClimate()) {
            e.add("temperature", pair(minTemp, maxTemp));
            e.add("rainfall", pair(minRain, maxRain));
        }
        if (centerX != null) e.addProperty("center_x", centerX);
        if (centerZ != null) e.addProperty("center_z", centerZ);
        if (searchRadius != null) e.addProperty("search_radius", searchRadius);
        if (minHeightAboveSea != null) e.addProperty("min_height_above_sea", minHeightAboveSea);
        if (maxHeightAboveSea != null) e.addProperty("max_height_above_sea", maxHeightAboveSea);
        if (edgeMargin != null) e.addProperty("edge_margin", edgeMargin);
        if (!biomes.isEmpty()) e.add("biomes", array(biomes));
        if (!excludeBiomes.isEmpty()) e.add("exclude_biomes", array(excludeBiomes));
        if (!landforms.isEmpty()) e.add("landforms", array(landforms));
        return e;
    }

    private static JsonArray pair(float a, float b) {
        JsonArray p = new JsonArray();
        p.add(a);
        p.add(b);
        return p;
    }

    private static JsonArray array(List<String> list) {
        JsonArray a = new JsonArray();
        list.forEach(a::add);
        return a;
    }

    /** [min, max], sorted; an open range when the key is missing. */
    private static float[] range(JsonObject o, String key) {
        if (!o.has(key) || o.get(key).isJsonNull()) return new float[] {OPEN_MIN, OPEN_MAX};
        JsonArray a = o.getAsJsonArray(key);
        float x = a.get(0).getAsFloat(), y = a.get(1).getAsFloat();
        return new float[] {Math.min(x, y), Math.max(x, y)};
    }

    @Nullable
    static String str(JsonObject o, String key) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : null;
    }

    @Nullable
    private static Integer integer(JsonObject o, String key) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsInt() : null;
    }

    /** A list of strings; a single string is accepted as a list of one. */
    private static List<String> strings(JsonObject o, String key) {
        if (!o.has(key) || o.get(key).isJsonNull()) return List.of();
        JsonElement e = o.get(key);
        List<String> out = new ArrayList<>();
        if (e.isJsonArray()) e.getAsJsonArray().forEach(x -> out.add(x.getAsString()));
        else out.add(e.getAsString());
        return out;
    }

    // ---- display ----

    public MutableComponent displayName() {
        return name != null ? Component.literal(name)
            : Component.translatableWithFallback("terranatalis.option." + id, capitalize(id));
    }

    public MutableComponent climateName() {
        return climate != null ? Component.literal(climate)
            : Component.translatableWithFallback("terranatalis.option." + id + ".climate", "");
    }

    public MutableComponent descriptionText() {
        return description != null ? Component.literal(description)
            : Component.translatableWithFallback("terranatalis.option." + id + ".tooltip", "");
    }

    /** "Latium (Temperate, Normal)", the difficulty in its colour. */
    public MutableComponent fullName() {
        MutableComponent climate = climateName();
        MutableComponent inner = climate.getString().isEmpty() ? difficultyName() : climate.append(", ").append(difficultyName());
        return displayName().append(" (").append(inner).append(")");
    }

    public MutableComponent difficultyName() {
        String d = difficulty == null ? "varies" : difficulty.toLowerCase(Locale.ROOT);
        return Component.translatableWithFallback("terranatalis.difficulty." + d, capitalize(d))
            .withStyle(difficultyColor(d));
    }

    public static ChatFormatting difficultyColor(String d) {
        return switch (d) {
            case "easy" -> ChatFormatting.GREEN;
            case "normal" -> ChatFormatting.AQUA;
            case "hard" -> ChatFormatting.GOLD;
            case "extreme" -> ChatFormatting.RED;
            default -> ChatFormatting.GRAY;
        };
    }

    static String capitalize(String s) {
        if (s == null || s.isEmpty()) return "";
        return Character.toUpperCase(s.charAt(0)) + s.substring(1).replace('_', ' ');
    }
}
