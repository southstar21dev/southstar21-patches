package app.southstar21.extension.shared.compat;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.Map;
import java.util.TreeMap;

/**
 * Settings as one line of text, e.g. {@code v1&liquid_glass_lightweight=false&logo_name='My+music}: a
 * switch, a whole number, or words after a {@code '}. Sorted, so the same settings are the same text.
 */
final class SettingsText {
    /** Always there, so that nothing changed can be told from no text at all. */
    private static final String VERSION = "v1";

    private SettingsText() {
    }

    /** Android throws when a value is read as another type than it was stored as, so that has to match too. */
    private static boolean fits(String key, Object value, Map<String, Class<?>> known) {
        Class<?> type = known.get(key);
        return type != null && type.isInstance(value);
    }

    /** Those of {@code stored} that are in {@code known}, as the type they have there: Boolean, Integer or String. */
    static Map<String, Object> settings(Map<String, ?> stored, Map<String, Class<?>> known) {
        Map<String, Object> settings = new TreeMap<>();
        for (Map.Entry<String, ?> entry : stored.entrySet()) {
            if (fits(entry.getKey(), entry.getValue(), known)) settings.put(entry.getKey(), entry.getValue());
        }
        return settings;
    }

    static String write(Map<String, ?> stored, Map<String, Class<?>> known) throws Exception {
        StringBuilder text = new StringBuilder(VERSION);
        for (Map.Entry<String, Object> entry : settings(stored, known).entrySet()) {
            Object value = entry.getValue();
            text.append('&').append(URLEncoder.encode(entry.getKey(), "UTF-8")).append('=')
                    .append(value instanceof String ? "'" + URLEncoder.encode((String) value, "UTF-8") : value);
        }
        return text.toString();
    }

    /** What {@link #write} wrote, without what can't be read or isn't known. Null if it isn't such a text. */
    static Map<String, Object> read(String text, Map<String, Class<?>> known) {
        if (text == null) return null;
        String[] parts = text.trim().split("&");
        if (!parts[0].equals(VERSION)) return null;
        Map<String, Object> values = new TreeMap<>();
        for (int i = 1; i < parts.length; i++) {
            int equals = parts[i].indexOf('=');
            if (equals < 1) continue;
            try {
                String key = URLDecoder.decode(parts[i].substring(0, equals), "UTF-8");
                String value = parts[i].substring(equals + 1);
                Object read;
                if (value.startsWith("'")) read = URLDecoder.decode(value.substring(1), "UTF-8");
                else if (value.equals("true") || value.equals("false")) read = value.equals("true");
                else read = Integer.parseInt(value);
                if (fits(key, read, known)) values.put(key, read);
            } catch (Exception ignored) {
                // Edited by hand: that one keeps its default.
            }
        }
        return values;
    }
}
