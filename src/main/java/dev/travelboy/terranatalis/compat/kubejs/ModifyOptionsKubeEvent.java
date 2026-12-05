package dev.travelboy.terranatalis.compat.kubejs;

import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import dev.latvian.mods.kubejs.event.KubeStartupEvent;
import dev.travelboy.terranatalis.api.OptionsEditor;

/**
 * {@code TerraNatalisEvents.modifyOptions(event => { ... })} in a startup script. Keys are the config file's keys.
 * <pre>
 * event.add('baetica', { difficulty: 'easy', name: 'Baetica', climate: 'Warm', temperature: [16, 24], rainfall: [150, 350] })
 * event.edit('latium', { temperature: [14, 20] })
 * event.remove('thule')
 * event.setDefault('baetica')
 * event.set('search_radius', 12000)
 * </pre>
 */
public class ModifyOptionsKubeEvent implements KubeStartupEvent {
    private final OptionsEditor editor;

    public ModifyOptionsKubeEvent(OptionsEditor editor) {
        this.editor = editor;
    }

    public List<String> getIds() { return editor.getIds(); }
    public boolean has(String id) { return editor.has(id); }
    public void add(String id, Map<?, ?> properties) { editor.add(id, properties); }
    public void edit(String id, Map<?, ?> properties) { editor.edit(id, properties); }
    public void remove(String id) { editor.remove(id); }
    public void clear() { editor.clear(); }
    public void move(String id, int index) { editor.move(id, index); }
    public String getDefault() { return editor.getDefault(); }
    public void setDefault(String id) { editor.setDefault(id); }
    public void set(String key, Object value) { editor.set(key, value); }
    @Nullable public String get(String key) { return editor.get(key); }
    @Nullable public String get(String id, String key) { return editor.get(id, key); }
}
