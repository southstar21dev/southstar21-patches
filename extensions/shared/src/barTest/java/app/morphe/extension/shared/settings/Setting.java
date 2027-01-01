package app.morphe.extension.shared.settings;

import java.util.ArrayList;
import java.util.List;

/** Stands in for Morphe Patches' class in tests: only what the export needs of it, with their names. */
public class Setting {
    public interface ImportExportCallback {
        void settingsImported(Object activity);

        void settingsExported(Object activity);
    }

    public static final List<Setting> ALL = new ArrayList<>();
    public static final List<ImportExportCallback> CALLBACKS = new ArrayList<>();

    public final String key;
    private final Object defaultValue;
    private Object value;

    Setting(String key, Object defaultValue) {
        this.key = key;
        this.defaultValue = defaultValue;
        this.value = defaultValue;
        ALL.add(this);
    }

    public static void addImportExportCallback(ImportExportCallback callback) {
        CALLBACKS.add(callback);
    }

    public Object get() {
        return value;
    }

    public final void save(Object newValue) {
        value = newValue;
    }

    public void resetToDefault() {
        value = defaultValue;
    }
}
