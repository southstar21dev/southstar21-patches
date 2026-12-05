package app.southstar21.extension.youtubemusic.player;

import android.util.Log;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import app.southstar21.extension.youtubemusic.YouTubeMusicHooks;
import app.southstar21.extension.youtubemusic.settings.Settings;

/**
 * Player tweaks' button order: the buttons under the song (like, comments, save, share,
 * download, mix, lyrics) in the order picked in the menu.
 * <p>
 * The bar is a Litho collection built from YouTube Music's server data, one child element per
 * button. Elements converts an element's children one index at a time, and the patch passes each
 * index through {@link #childIndex}: for the bar, it hands back the index of the child that
 * belongs in that slot. Each button is told apart by its data (its icon's name, or the panel it
 * opens), which is the same in every language.
 */
@SuppressWarnings("unused")
public final class ButtonOrder {
    /** The buttons, by key, in YouTube Music's own order, and their names in the menu. */
    public static final String[] KEYS = {"like", "comments", "save", "share", "download", "mix", "lyrics"};
    public static final String[] NAMES = {"Like", "Comments", "Save", "Share", "Download", "Mix", "Lyrics"};
    /** What each button's data has, checked in this order (like's data mentions other icons too). */
    private static final String[][] MARKERS = {
            {"like", "thumb_up"},
            {"lyrics", "music-lyrics-button"},
            {"comments", "music-comment-panel"},
            {"download", "offlinelist"},
            {"mix", "experimental_mix_"},
            {"share", "experimental_share_"},
            {"save", "playlist_add"},
    };
    private static final String BAR_PATH = "video_action_bar.eml";
    private static final String COLLECTION_SUFFIX = "|CellType|CollectionType|";
    /** How far into a button's data its markers are looked for. */
    private static final int MARKER_WINDOW = 1500;

    /** The bar elements seen, and the order of their children: slot to child index. */
    private static final Map<Object, int[]> orders = Collections.synchronizedMap(new WeakHashMap<>());
    /** The reordered bars' buttons: their slot, the number of slots, and their own index. */
    private static final Map<Object, int[]> buttons = Collections.synchronizedMap(new WeakHashMap<>());
    /** The button being converted on this thread, from {@link #buttons}. */
    private static final ThreadLocal<int[]> converting = new ThreadLocal<>();
    /** A button's own style, under its cell: "...|CellType|" then its template and id, then this. */
    private static final String BUTTON_SUFFIX = "|ContainerType|";
    private static final String BUTTON_TEMPLATE = "|CellType|CollectionType|CellType|video_action_button";
    /**
     * The edges (margins and padding) the bar gives its first, middle and last buttons, by getter
     * name: the first and last carry the bar's leading and trailing space.
     */
    private static final Map<String, Object[]> edges = new java.util.concurrent.ConcurrentHashMap<>();
    private static String[][] edgeGetters;

    private ButtonOrder() {
    }

    /** Replaced by the patch: the element's number of children. */
    public static int childCount(Object element) {
        return 0;
    }

    /** Replaced by the patch: the element's child at the index. */
    public static Object child(Object element, int index) {
        return null;
    }

    /** Replaced by the patch: an element's data. */
    public static byte[] bytes(Object element) {
        return null;
    }

    /** Replaced by the patch: the layout style's edge getters, "check:getter" separated by commas. */
    public static String edgeGetters() {
        return "";
    }

    /**
     * Called by the patch, from Litho's threads, before an element's children are converted:
     * with the conversion context (its path) and the element. Works out the bar's order.
     */
    public static void prepare(Object context, Object element) {
        try {
            if (!PlayerTweaksPatch.isIncluded() || element == null) return;
            List<String> wanted = Settings.buttonOrder();
            if (wanted.isEmpty()) return;
            CharSequence path = PlayerTweaksPatch.path(context);
            if (path == null || !startsWith(path, BAR_PATH) || !endsWith(path, COLLECTION_SUFFIX)) return;
            if (orders.containsKey(element)) return;
            int count = childCount(element);
            List<int[]> ranked = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                int rank = wanted.indexOf(key(bytes(child(element, i))));
                // Buttons not in the list keep their place among themselves, after the ones that are.
                ranked.add(new int[]{rank < 0 ? 1000 + i : rank, i});
            }
            Collections.sort(ranked, (a, b) -> Integer.compare(a[0], b[0]));
            int[] order = new int[count];
            for (int slot = 0; slot < count; slot++) order[slot] = ranked.get(slot)[1];
            orders.put(element, order);
            for (int slot = 0; slot < count; slot++) {
                Object button = child(element, order[slot]);
                if (button != null) buttons.put(button, new int[]{slot, count, order[slot]});
            }
        } catch (Throwable t) {
            Log.e(YouTubeMusicHooks.TAG, "Button order", t);
        }
    }

    /** Called by the patch with each child index about to be read: the index to read instead. */
    public static int childIndex(Object element, int index) {
        int[] order = orders.isEmpty() ? null : orders.get(element);
        return order == null || index < 0 || index >= order.length ? index : order[index];
    }

    /** Called by the patch once the child is read: the slot it goes in, for converting it. */
    public static int slotIndex(Object element, int child) {
        int[] order = orders.isEmpty() ? null : orders.get(element);
        if (order == null) return child;
        for (int slot = 0; slot < order.length; slot++) if (order[slot] == child) return slot;
        return child;
    }

    /** Called by the patch as each element is converted: notes a reordered bar's button. */
    public static void converting(Object element) {
        if (buttons.isEmpty() || element == null) return;
        int[] button = buttons.get(element);
        if (button != null) converting.set(button);
    }

    /**
     * Called with each layout style in Litho (and the path of the component it's for). For a bar
     * button's own style, while the bar is reordered: the edges of the button that was in its
     * slot, so the first one keeps the bar's leading space and the last its trailing space.
     */
    public static Object cellStyle(CharSequence path, Object style) {
        try {
            if (path == null || style == null || !startsWith(path, BAR_PATH) || !endsWith(path, BUTTON_SUFFIX)) {
                return style;
            }
            String text = path.toString();
            int template = text.indexOf(BUTTON_TEMPLATE);
            if (template < 0) return style;
            // The template's name and id, then the suffix: three bars.
            int bars = 0;
            for (int i = template + BUTTON_TEMPLATE.length(); i < text.length(); i++) {
                if (text.charAt(i) == '|') bars++;
            }
            if (bars != 3) return style;
            if (edgeGetters == null) {
                String names = edgeGetters();
                List<String[]> pairs = new ArrayList<>();
                for (String pair : names.split(",")) {
                    String[] parts = pair.split(":");
                    if (parts.length == 2) pairs.add(parts);
                }
                edgeGetters = pairs.toArray(new String[0][]);
            }
            if (edgeGetters.length == 0) return style;
            int[] button = converting.get();
            converting.remove();
            Class<?>[] interfaces = style.getClass().getInterfaces();
            if (interfaces.length == 0) return style;
            // Learn the edges by position: the button's own index in YouTube Music's order.
            int own = button == null ? -1 : button[2];
            int count = button == null ? 0 : button[1];
            for (String[] getter : edgeGetters) {
                java.lang.reflect.Method method = interfaces[0].getMethod(getter[1]);
                Object value = method.invoke(style);
                if (value == null || button == null) continue;
                Object[] known = edges.computeIfAbsent(getter[1], k -> new Object[3]);
                known[own == 0 ? 0 : own == count - 1 ? 2 : 1] = value;
            }
            if (button == null || button[0] == button[2]) return style;
            int slot = button[0];
            int position = slot == 0 ? 0 : slot == count - 1 ? 2 : 1;
            return java.lang.reflect.Proxy.newProxyInstance(style.getClass().getClassLoader(), interfaces,
                    (proxy, method, args) -> {
                        if (args == null || args.length == 0) {
                            for (String[] getter : edgeGetters) {
                                Object[] known = edges.get(getter[1]);
                                Object value = known == null ? null : known[position];
                                if (value == null) continue;
                                if (method.getName().equals(getter[0])) return true;
                                if (method.getName().equals(getter[1])) return value;
                            }
                        }
                        return method.invoke(style, args);
                    });
        } catch (Throwable t) {
            Log.e(YouTubeMusicHooks.TAG, "Button order edges", t);
            return style;
        }
    }

    /** The button's key from its data, or null for one this doesn't know. */
    private static String key(byte[] data) {
        if (data == null) return null;
        String text = new String(data, 0, Math.min(data.length, MARKER_WINDOW), StandardCharsets.ISO_8859_1);
        for (String[] marker : MARKERS) {
            if (text.contains(marker[1])) return marker[0];
        }
        return null;
    }

    private static boolean startsWith(CharSequence text, String prefix) {
        if (text.length() < prefix.length()) return false;
        for (int i = 0; i < prefix.length(); i++) if (text.charAt(i) != prefix.charAt(i)) return false;
        return true;
    }

    private static boolean endsWith(CharSequence text, String suffix) {
        int start = text.length() - suffix.length();
        if (start < 0) return false;
        for (int i = 0; i < suffix.length(); i++) if (text.charAt(start + i) != suffix.charAt(i)) return false;
        return true;
    }
}
