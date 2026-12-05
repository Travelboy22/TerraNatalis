package dev.travelboy.terranatalis.api;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import dev.travelboy.terranatalis.TerraNatalis;

/**
 * Edits the spawn options before they are used, with the same keys as the config file
 * ({@code temperature: [12, 20]}, {@code difficulty: 'easy'} and so on). Handed to the {@code modifyOptions}
 * hook (KubeJS: {@code TerraNatalisEvents.modifyOptions}) every time the options are loaded.
 * <p>
 * It works on the config's JSON object, so whatever a script writes is checked by the same parser as the file.
 * Values may be Java or JavaScript objects: maps become JSON objects, lists and arrays become JSON arrays.
 */
public final class OptionsEditor {
    private final JsonObject root;

    public OptionsEditor(JsonObject root) {
        this.root = root;
        if (!root.has("options") || !root.get("options").isJsonArray()) root.add("options", new JsonArray());
    }

    private JsonArray options() {
        return root.getAsJsonArray("options");
    }

    @Nullable
    private JsonObject entry(String id) {
        for (JsonElement e : options()) {
            if (e.isJsonObject() && e.getAsJsonObject().has("id") && e.getAsJsonObject().get("id").getAsString().equals(id)) {
                return e.getAsJsonObject();
            }
        }
        return null;
    }

    /** The ids of the options, in button order (disabled ones included). */
    public List<String> getIds() {
        List<String> ids = new ArrayList<>();
        for (JsonElement e : options()) {
            if (e.isJsonObject() && e.getAsJsonObject().has("id")) ids.add(e.getAsJsonObject().get("id").getAsString());
        }
        return ids;
    }

    public boolean has(String id) {
        return entry(id) != null;
    }

    /** Adds an option at the end of the list, or replaces the one with the same id (keeping its place). */
    public void add(String id, Map<?, ?> properties) {
        JsonObject o = toObject(properties);
        o.addProperty("id", id);
        JsonArray list = options();
        for (int i = 0; i < list.size(); i++) {
            JsonElement e = list.get(i);
            if (e.isJsonObject() && id.equals(idOf(e.getAsJsonObject()))) {
                list.set(i, o);
                return;
            }
        }
        list.add(o);
    }

    /** Changes some keys of an existing option, leaving the others. Logs a warning if there is no such option. */
    public void edit(String id, Map<?, ?> properties) {
        JsonObject o = entry(id);
        if (o == null) {
            TerraNatalis.LOGGER.warn("modifyOptions: no spawn option '{}' to edit", id);
            return;
        }
        toObject(properties).entrySet().forEach(e -> {
            if (!e.getKey().equals("id")) o.add(e.getKey(), e.getValue());
        });
    }

    /** Removes an option. */
    public void remove(String id) {
        JsonArray list = options();
        for (int i = list.size() - 1; i >= 0; i--) {
            JsonElement e = list.get(i);
            if (e.isJsonObject() && id.equals(idOf(e.getAsJsonObject()))) list.remove(i);
        }
    }

    /** Removes every option, for a pack that builds its own list from scratch. */
    public void clear() {
        root.add("options", new JsonArray());
    }

    /** Moves an option to a place in the list (0 is first on the button). */
    public void move(String id, int index) {
        JsonObject o = entry(id);
        if (o == null) return;
        remove(id);
        JsonArray list = options();
        JsonArray reordered = new JsonArray();
        int at = Math.max(0, Math.min(index, list.size()));
        for (int i = 0; i < list.size(); i++) {
            if (i == at) reordered.add(o);
            reordered.add(list.get(i));
        }
        if (at >= list.size()) reordered.add(o);
        root.add("options", reordered);
    }

    public String getDefault() {
        return root.has("default_option") ? root.get("default_option").getAsString() : "latium";
    }

    public void setDefault(String id) {
        root.addProperty("default_option", id);
    }

    /** Sets a global setting, for example {@code set('search_radius', 12000)} or {@code set('show_button', false)}. */
    public void set(String key, Object value) {
        root.add(key, toJson(value));
    }

    /** A global setting or option value as JSON text (for logging and checks in scripts), or null if unset. */
    @Nullable
    public String get(String key) {
        return root.has(key) ? root.get(key).toString() : null;
    }

    /** An option's key as JSON text, or null if unset. */
    @Nullable
    public String get(String id, String key) {
        JsonObject o = entry(id);
        return o != null && o.has(key) ? o.get(key).toString() : null;
    }

    @Nullable
    private static String idOf(JsonObject o) {
        return o.has("id") ? o.get("id").getAsString() : null;
    }

    private static JsonObject toObject(Map<?, ?> map) {
        JsonElement e = toJson(map);
        return e.isJsonObject() ? e.getAsJsonObject() : new JsonObject();
    }

    /** Converts Java and script values (Rhino maps, lists, numbers, strings) to JSON. */
    public static JsonElement toJson(@Nullable Object value) {
        if (value == null) return JsonNull.INSTANCE;
        if (value instanceof JsonElement j) return j;
        if (value instanceof Boolean b) return new JsonPrimitive(b);
        if (value instanceof Number n) {
            double d = n.doubleValue();
            return d == Math.rint(d) && !Double.isInfinite(d) && Math.abs(d) < 1e15 ? new JsonPrimitive((long) d) : new JsonPrimitive(d);
        }
        if (value instanceof CharSequence s) return new JsonPrimitive(s.toString());
        if (value instanceof Map<?, ?> m) {
            JsonObject o = new JsonObject();
            m.forEach((k, v) -> o.add(String.valueOf(k), toJson(v)));
            return o;
        }
        if (value instanceof Iterable<?> it) {
            JsonArray a = new JsonArray();
            it.forEach(v -> a.add(toJson(v)));
            return a;
        }
        if (value.getClass().isArray()) {
            JsonArray a = new JsonArray();
            int n = java.lang.reflect.Array.getLength(value);
            for (int i = 0; i < n; i++) a.add(toJson(java.lang.reflect.Array.get(value, i)));
            return a;
        }
        return new JsonPrimitive(String.valueOf(value));
    }
}
