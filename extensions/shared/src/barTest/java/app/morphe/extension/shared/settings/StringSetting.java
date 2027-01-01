package app.morphe.extension.shared.settings;

/** Stands in for Morphe Patches' class in tests. */
public class StringSetting extends Setting {
    public StringSetting(String key, String defaultValue, boolean rebootApp) {
        super(key, defaultValue);
    }
}
