package app.southstar21.extension.instagram.download;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.pm.PackageManager;
import android.os.Build;
import android.util.Log;
import android.view.View;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import app.southstar21.extension.instagram.Health;
import app.southstar21.extension.instagram.compat.DownloadButtons;
import app.southstar21.extension.instagram.settings.BooleanSetting;
import app.southstar21.extension.instagram.settings.PatchSettings;
import app.southstar21.extension.instagram.settings.Settings;
import app.southstar21.extension.instagram.settings.SettingsGroup;
import app.southstar21.extension.shared.Background;
import app.southstar21.extension.shared.settings.Icons;
import app.southstar21.extension.shared.settings.SystemColors;
import app.southstar21.extension.shared.settings.Tr;

/**
 * Download button patch: its settings, and the hooks that put the button in.
 * <ul>
 *   <li>Feed and Reels are drawn by Litho from components, off the main thread at times. The button
 *       is one of Instagram's own icon components, added to the list next to Save, or on top of a
 *       reel's column of buttons.</li>
 * </ul>
 * Only what Instagram already loaded for the post on screen is read: nothing is asked of its server
 * but the files themselves.
 */
public final class DownloadPatch {
    private static final String TAG = "southstar21/Download";
    /** A property name can't hold a slash, so the tag that turns the trace on is another. */
    private static final String TRACE = "southstar21.Download";
    private static final Health.Feature FEED = Health.feature("Download button", "Feed"),
            REELS = Health.feature("Download button", "Reels"),
            TAP = Health.feature("Download button", "Tapping it");

    static final BooleanSetting IN_FEED = new BooleanSetting("download_feed",
            "Posts", "Next to Save. You pick which photos of a carousel to keep.", false,
            () -> !DownloadButtons.theirsInFeed())
            .help("Adds a download button next to Save under every post. A tap opens a small sheet where you pick "
                    + "what to keep, and share it if you like.")
            .places("Home feed", "Posts opened from a profile");
    static final BooleanSetting IN_REELS = new BooleanSetting("download_reels",
            "Reels", "On top of the buttons on the right.", false, () -> !DownloadButtons.theirsInReels())
            .help("Adds a download button above Like on every reel. Keep the video with its sound, only the sound, "
                    + "or the cover picture.")
            .places("Reels");
    static final BooleanSetting AT_ONCE = new BooleanSetting("download_at_once",
            "Save right away", "One tap saves everything, without the sheet.", false, false)
            .help("A tap on the button saves the photo or video at once, and a carousel with all its pages. The ring "
                    + "in the button and the message at the end show how it goes.")
            .places("Posts", "Reels");
    public static final PatchSettings SETTINGS = new PatchSettings("download",
            "Download button",
            "Saves photos and videos to the gallery.",
            DownloadPatch::isIncluded, false,
            new SettingsGroup("Show it on",
                    "Where another patch already shows a download button, ours starts switched off.",
                    IN_FEED, IN_REELS),
            new SettingsGroup("When you tap it", AT_ONCE))
            .scenes(DownloadScene::create)
            .heroes(DownloadHero::create, "Pick what to keep")
            .icon(Icons.Glyph.DOWNLOAD, SystemColors.GREEN_LIGHT)
            .about("Adds a download button to posts and reels. It saves the sharpest version Instagram has: "
                    + "photos to Pictures/Instagram, videos to Movies/Instagram and sounds to Music/Instagram. Posts "
                    + "already on screen get the button once they load again.",
                    "So you can keep a photo or video without a screenshot. It only works for what your account can "
                    + "already see. Ask before you share something that isn't yours.");

    /** The size of the button's touch area. The icon in it is 24 dp. */
    private static final int FEED_WIDTH = 40, FEED_HEIGHT = 44, REEL_WIDTH = 44, REEL_HEIGHT = 48;
    private static final int REEL_COLOR = 0xFFFFFFFF;
    static final String BUTTON_TAG = "southstar21_download";
    private static final String ROLE = "android.widget.Button";

    private DownloadPatch() {
    }

    /** The patch makes this return true, so the menu only shows patches that were applied. */
    @SuppressWarnings("unused")
    public static boolean isIncluded() {
        return false;
    }

    // region Filled in by the patch

    /** A field of a post by its key. */
    @SuppressWarnings("unused")
    public static Object mediaField(Object media, int key) {
        return null;
    }

    /** A field of a user by its key. */
    @SuppressWarnings("unused")
    public static Object userField(Object user, int key) {
        return null;
    }

    @SuppressWarnings("unused")
    public static String videoUrl(Object version) {
        return null;
    }

    @SuppressWarnings("unused")
    public static Integer videoWidth(Object version) {
        return null;
    }

    @SuppressWarnings("unused")
    public static Integer videoHeight(Object version) {
        return null;
    }

    @SuppressWarnings("unused")
    public static List<?> imageCandidates(Object imageInfo) {
        return null;
    }

    @SuppressWarnings("unused")
    public static String imageUrl(Object image) {
        return null;
    }

    @SuppressWarnings("unused")
    public static int imageWidth(Object image) {
        return 0;
    }

    @SuppressWarnings("unused")
    public static int imageHeight(Object image) {
        return 0;
    }

    /** The post of a row of buttons in the feed. */
    @SuppressWarnings("unused")
    public static Object feedMedia(Object row) {
        return null;
    }

    /** The post of a reel's buttons. */
    @SuppressWarnings("unused")
    public static Object reelMedia(Object buttons) {
        return null;
    }

    /** One of Instagram's icon components with the download icon. Sizes are Litho's. */
    @SuppressWarnings("unused")
    public static Object icon(Object click, Object description, Object role, Object tag, long width, long height,
                              int color, boolean onReel) {
        return null;
    }

    /** The color of one of Instagram's icon components, 0 for anything else. */
    @SuppressWarnings("unused")
    public static int iconColor(Object icon) {
        return 0;
    }

    /** A column of components. */
    @SuppressWarnings("unused")
    public static Object column(List<?> children) {
        return null;
    }

    // endregion

    // region Hooks

    /** Called with the end of a feed post's row of buttons, right after Save was added to it. */
    @SuppressWarnings({"unused", "unchecked", "rawtypes"})
    public static void onFeedButtons(List buttons, Object row) {
        try {
            if (!SETTINGS.isActive() || !IN_FEED.get()) return;
            Object media = feedMedia(row);
            if (media == null || buttons.isEmpty()) return;
            // Save's own color: it follows the theme, and whatever another patch made of it.
            int color = iconColor(buttons.get(buttons.size() - 1));
            if (color == 0) return;
            Object icon = icon(Click.on(media, color), Tr.t("Download"), ROLE, BUTTON_TAG, dp(FEED_WIDTH), dp(FEED_HEIGHT),
                    color, false);
            if (icon != null) buttons.add(buttons.size() - 1, icon);
            trace("feed", media);
        } catch (Throwable t) {
            Health.report(FEED, t);
        }
    }

    /** Called with the list holding only a reel's column of buttons, before the column is placed. */
    @SuppressWarnings({"unused", "unchecked", "rawtypes"})
    public static void onReelButtons(List holder, Object component) {
        try {
            if (!SETTINGS.isActive() || !IN_REELS.get() || holder.size() != 1) return;
            Object media = reelMedia(component);
            if (media == null) return;
            Object icon = icon(Click.on(media, REEL_COLOR), Tr.t("Download"), ROLE, BUTTON_TAG, dp(REEL_WIDTH), dp(REEL_HEIGHT),
                    REEL_COLOR, true);
            if (icon == null) return;
            List<Object> both = new ArrayList<>(2);
            both.add(icon);
            both.add(holder.get(0));
            Object column = column(both);
            if (column != null) holder.set(0, column);
            trace("reel", media);
        } catch (Throwable t) {
            Health.report(REELS, t);
        }
    }

    // endregion

    /** A size as Litho takes it: dp are a plain double. */
    private static long dp(float dp) {
        return Double.doubleToRawLongBits(dp);
    }

    /** What a tap does, in the shape Litho wants it: one of Kotlin's functions with one parameter. */
    static final class Click implements InvocationHandler {
        private final Object media;
        /** The icon's color, for what takes its place while it saves. */
        private final int color;

        private Click(Object media, int color) {
            this.media = media;
            this.color = color;
        }

        static Object on(Object media, int color) throws ClassNotFoundException {
            Class<?> function = Function.TYPE;
            return Proxy.newProxyInstance(function.getClassLoader(), new Class<?>[]{function},
                    new Click(media, color));
        }

        /** Looked up once, the first time a button is made. */
        private static final class Function {
            static final Class<?> TYPE;
            static final Object UNIT;

            static {
                try {
                    ClassLoader loader = DownloadPatch.class.getClassLoader();
                    TYPE = Class.forName("kotlin.jvm.functions.Function1", false, loader);
                    Class<?> unit = Class.forName("kotlin.Unit", true, loader);
                    Object found = null;
                    for (Field f : unit.getDeclaredFields()) {
                        if (f.getType() == unit) {
                            f.setAccessible(true);
                            found = f.get(null);
                        }
                    }
                    UNIT = found;
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            }
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) {
            switch (method.getName()) {
                case "equals":
                    // The same button for the same post, so Litho keeps its view when the row is drawn again.
                    Object other = args[0];
                    if (other == null || !Proxy.isProxyClass(other.getClass())
                            || !(Proxy.getInvocationHandler(other) instanceof Click)) return false;
                    Click click = (Click) Proxy.getInvocationHandler(other);
                    return click.media == media && click.color == color;
                case "hashCode":
                    return System.identityHashCode(media);
                case "toString":
                    return "southstar21 download"; // i18n: skip
                default:
                    save(media, viewIn(args == null || args.length == 0 ? null : args[0]), color);
                    return Function.UNIT;
            }
        }

        /** The view a tap was on, from Litho's event for it. */
        private static View viewIn(Object event) {
            if (event == null) return null;
            try {
                for (Class<?> c = event.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
                    for (Field f : c.getDeclaredFields()) {
                        if (!View.class.isAssignableFrom(f.getType())) continue;
                        f.setAccessible(true);
                        return (View) f.get(event);
                    }
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // Without it there's no sheet, and everything is saved at once.
            }
            return null;
        }
    }

    /** Opens the sheet, or saves at once, after a tap on a post's button. {@code view} is what was tapped, if that's known. */
    static void save(Object media, View view, int color) {
        try {
            Context context = Settings.applicationOrNull();
            if (context == null && view != null) context = view.getContext();
            if (context == null) return;
            if (!mayWrite(context, view)) return;
            Context app = context;
            // Away from the main thread: a video's list of streams is long.
            Background.run(() -> read(app, media, view, color));
        } catch (Throwable t) {
            Health.report(TAP, t);
        }
    }

    private static void read(Context app, Object media, View view, int color) {
        try {
            Post post = Post.read(media);
            if (post.items.isEmpty()) {
                Downloader.say(app, Tr.t("There's nothing to download in this post"));
                return;
            }
            Job job = new Job(post.id(), post.items, post.names(), post.pages);
            Background.post(() -> begin(app, job, view, color));
        } catch (Throwable t) {
            failed(app, t);
        }
    }

    private static void failed(Context app, Throwable t) {
        Health.report(TAP, t);
        Log.w(TAG, "Couldn't start the download", t);
        Downloader.say(app, Tr.t("Couldn't download this post"));
    }

    private static void begin(Context app, Job read, View view, int color) {
        try {
            if (DownloadStage.again(read.id)) return;
            Job goesOn = Job.running(read.id), job = goesOn != null ? goesOn : read;
            Activity activity = activity(view);
            if (activity != null && view.isAttachedToWindow() && !activity.isFinishing() && !activity.isDestroyed()) {
                DownloadStage.show(activity, view, color, job, AT_ONCE.get());
                return;
            }
            // Nowhere to show it: it says how it goes in two short messages.
            Downloader.say(app, Tr.t(goesOn != null ? "Already downloading" : "Downloading"));
            job.start(app);
        } catch (Throwable t) {
            failed(app, t);
        }
    }

    /** The activity {@code view} is in, or null. */
    private static Activity activity(View view) {
        Context c = view == null ? null : view.getContext();
        while (c instanceof ContextWrapper && !(c instanceof Activity)) c = ((ContextWrapper) c).getBaseContext();
        return c instanceof Activity ? (Activity) c : null;
    }

    /** Android 9 wants to be asked before an app adds to the gallery. Newer versions don't. */
    private static boolean mayWrite(Context context, View view) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                || context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED) return true;
        Activity activity = activity(view);
        if (activity != null) {
            activity.requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, 0x5322);
        }
        Downloader.say(context, Tr.t("Allow storage access, then tap Download again"));
        return false;
    }

    /** The photos and videos of one post, read from Instagram's own model of it. */
    static final class Post {
        final List<Item> items = new ArrayList<>();
        String user, code;
        private int pages;
        private final List<Integer> numbers = new ArrayList<>();

        static Post read(Object media) {
            Post post = new Post();
            Object user = mediaField(media, Key.USER);
            if (user != null) post.user = string(userField(user, Key.USERNAME));
            post.code = string(mediaField(media, Key.CODE));
            Object carousel = mediaField(media, Key.CAROUSEL);
            List<?> pages = carousel instanceof List ? (List<?>) carousel : Collections.emptyList();
            if (pages.isEmpty()) pages = Collections.singletonList(media);
            post.pages = pages.size();
            for (int i = 0; i < pages.size(); i++) {
                Item item = pages.get(i) == null ? null : item(pages.get(i));
                if (item == null) continue;
                post.items.add(item);
                post.numbers.add(i + 1);
            }
            return post;
        }

        List<String> names() {
            List<String> names = new ArrayList<>();
            for (int number : numbers) names.add(Item.name(user, code, number, pages));
            return names;
        }

        /** Tells posts apart while they load. */
        String id() {
            if (code != null) return code;
            Rendition first = items.get(0).file;
            return first == null ? items.get(0).streams.video.url : first.url;
        }

        private static Item item(Object media) {
            List<Rendition> videos = new ArrayList<>(), images = new ArrayList<>();
            Object versions = mediaField(media, Key.VIDEO_VERSIONS);
            if (versions instanceof List) {
                for (Object v : (List<?>) versions) {
                    if (v != null) videos.add(new Rendition(videoUrl(v), number(videoWidth(v)), number(videoHeight(v))));
                }
            }
            String manifest = string(mediaField(media, Key.MANIFEST));
            // A video has them too: its cover.
            Object info = mediaField(media, Key.IMAGES);
            List<?> candidates = info == null ? null : imageCandidates(info);
            if (candidates != null) {
                for (Object c : candidates) {
                    if (c != null) images.add(new Rendition(imageUrl(c), imageWidth(c), imageHeight(c)));
                }
            }
            return Item.of(images, videos, manifest, hasAudio(media));
        }

        /** Null if the post doesn't say: asking its model for a field it doesn't have throws. */
        private static Boolean hasAudio(Object media) {
            try {
                Object audio = mediaField(media, Key.HAS_AUDIO);
                return audio instanceof Boolean ? (Boolean) audio : null;
            } catch (IllegalArgumentException e) {
                return null;
            }
        }

        private static String string(Object o) {
            return o instanceof String && !((String) o).isEmpty() ? (String) o : null;
        }

        private static int number(Integer n) {
            return n == null ? 0 : n;
        }
    }

    /** Instagram's models keep each field under the hash code of its name. */
    static final class Key {
        static final int USER = "user".hashCode(), USERNAME = "username".hashCode(), CODE = "code".hashCode(),
                CAROUSEL = "carousel_media".hashCode(), IMAGES = "image_versions2".hashCode(),
                VIDEO_VERSIONS = "video_versions".hashCode(), MANIFEST = "video_dash_manifest".hashCode(),
                HAS_AUDIO = "has_audio".hashCode();

        private Key() {
        }
    }

    /** What a tap would save, for looking into a report: {@code adb shell setprop log.tag.southstar21.Download DEBUG}. */
    private static void trace(String place, Object media) {
        if (!Log.isLoggable(TRACE, Log.DEBUG)) return;
        Post post = Post.read(media);
        StringBuilder s = new StringBuilder(place).append(": ").append(post.items.size()).append(" of ")
                .append(post.pages).append(post.user == null ? ", no name" : ", named")
                .append(post.code == null ? ", no code" : ", code");
        for (Item i : post.items) {
            s.append(i.video ? " | video " : " | photo ");
            if (i.file != null) s.append(i.file.width).append('x').append(i.file.height);
            if (i.video) s.append(i.silent ? " silent" : i.sound != null ? " own sound" : " sound in the video only");
            if (i.streams != null) {
                s.append(" streams ").append(i.streams.video.width).append('x').append(i.streams.video.height)
                        .append(i.streams.audio == null ? " silent" : " with sound");
            }
        }
        Log.d(TRACE, s.toString());
    }
}
