package app.southstar21.extension.shared.community;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * An exception's message as it may leave the phone. A message can hold anything, a name or what
 * somebody wrote included, so nothing is searched for and taken out: only the shapes listed here go,
 * ones Android, Java, Kotlin and our own code are known to write. In them a class, a method and a short number
 * stay, everything else that varies becomes "...". A message of no known shape doesn't go at all: the error's
 * type and where it happened do, without it.
 */
final class SafeMessage {
    static final int MAX = 100;

    private SafeMessage() {
    }

    // region What may vary

    /**
     * A class, by the packages code comes from: "anna.smith" reads like one too. X is where Instagram puts the
     * classes it renames.
     */
    private static final String CLASS = "(?:(?:androidx?|java|javax|kotlin|kotlinx|dalvik|libcore|sun|org\\.json|"
            + "com\\.android|com\\.facebook|com\\.instagram|com\\.meta|com\\.bloks|com\\.google\\.android|okhttp3|org\\.webrtc|"
            + "app\\.southstar21|app\\.morphe|app\\.revanced)(?:\\.[\\w$]+)+|X\\.[\\w$]{1,8})";
    private static final String TYPE = "(?:" + CLASS + "|void|boolean|byte|char|short|int|long|float|double)(?:\\[\\])*";
    /** As the VM writes a type: "Landroid/view/View;", "[I". */
    private static final String VM_CLASS = "\\[*L" + CLASS.replace("\\.", "/") + ";";
    private static final String VM_TYPE = "(?:" + VM_CLASS + "|\\[*[VZBCSIJFD])";
    /** A method or a field of a class, once the class is one of the above. */
    private static final String MEMBER = "(?:[A-Za-z_$][\\w$]*|<init>|<clinit>)";
    private static final String METHOD = TYPE + " " + CLASS + "\\." + MEMBER + "\\((?:" + TYPE + "(?:, " + TYPE + ")*)?\\)";
    private static final String FIELD = TYPE + " " + CLASS + "\\." + MEMBER;
    private static final String OBJECT = CLASS + "(?:@[0-9a-f]+)?";
    /** The glass parts, as they name themselves for RenderLoop, and what holds one: an id or a class. */
    private static final String PART_WORD = "(?:bar|lens|search|share|download|sheet|header|buttons?|rows|held|message|chat|"
            + "pill|seek|top|bottom|edge|reels?|strip|band)";
    private static final String PART = "(?:HushGram's frosted edges|" + PART_WORD + "(?: " + PART_WORD + "){0,2})";
    private static final String VIEW = "\\w+";

    // endregion

    /**
     * The shapes, most telling first. {n} is a whole number, {h} one in hex, {c} a class, {t} any type, {m} a
     * method, {f} a field, {o} an object as "Class@1a2b" (the class stays), {C} and {T} as the VM writes them,
     * {w} a member's name, {e} another exception and its message, read by these same rules, and {} anything
     * at all, which never goes. {t*} and {T*} are lists of types, {j} one of org.json's words for one, {E} an error
     * number's name, {p>} glass parts and {v} the view holding one.
     */
    private static final String[] SHAPES = {
            // Android's VM
            "Attempt to invoke virtual method '{m}' on a null object reference",
            "Attempt to invoke interface method '{m}' on a null object reference",
            "Attempt to invoke direct method '{m}' on a null object reference",
            "Attempt to invoke super method '{m}' on a null object reference",
            "Attempt to read from field '{f}' on a null object reference in method '{m}'",
            "Attempt to write to field '{f}' on a null object reference in method '{m}'",
            "Attempt to read from field '{f}' on a null object reference",
            "Attempt to write to field '{f}' on a null object reference",
            "Attempt to get length of null array", "Attempt to read from null array", "Attempt to write to null array",
            "throw with null exception", "Null pointer exception during instruction '{}'",
            "{c} cannot be cast to {c}", "{t} cannot be stored in an array of type {t}",
            "No static method {w}({T*}){T} in class {C} or its super classes{}",
            "No virtual method {w}({T*}){T} in class {C} or its super classes{}",
            "No direct method {w}({T*}){T} in class {C} or its super classes{}",
            "No interface method {w}({T*}){T} in class {C} or its super classes{}",
            "No static field {w} of type {T} in class {C} or its superclasses{}",
            "No instance field {w} of type {T} in class {C} or its superclasses{}",
            "No field {w} in class {C}{}", "{c}.{w} [{t*}]", "{c}.{w} []",
            "Failed resolution of: {C}", "Didn't find class \"{c}\" on path: {}", "{c}",
            "Class {c} cannot access private method {}", "Class {c} cannot access private field {}",
            "Expected receiver of type {c}, but got {c}", "Expected receiver of type {c}, but got null",
            "method {c}.{w} argument {n} has type {c}, got {c}", "Wrong number of arguments; expected {n}, got {n}",
            "Failed to allocate a {n} byte allocation with {n} free bytes and {}", "stack size {n}KB",
            "divide by zero", "Must not be null",
            // Java
            "Index {n} out of bounds for length {n}", "length={n}; index={n}", "Index: {n}, Size: {n}", "index={n}, size={n}",
            "index: {n}, size: {n}", "Invalid index {n}, size is {n}", "Array index out of range: {n}",
            "String index out of range: {n}", "begin {n}, end {n}, length {n}", "index {n}, length {n}",
            "length={n}; regionStart={n}; regionLength={n}", "fromIndex = {n}", "toIndex = {n}", "fromIndex({n}) > toIndex({n})", "{n}",
            "Range [{n}, {n}) out of bounds for length {n}", "Range [{n}, {n} + {n}) out of bounds for length {n}",
            "Comparison method violates its general contract!", "Not a primitive", "Stream closed", "closed",
            "For input string: {}", "Invalid int: {}", "Invalid long: {}", "Invalid float: {}", "Invalid double: {}",
            "multiple points", "empty String", "No enum constant {}",
            "Task {o} rejected from {}", "Illegal initial capacity: {n}", "Negative initial capacity: {n}", "Unknown pattern letter: {}",
            // Kotlin
            "null cannot be cast to non-null type {c}", "Parameter specified as non-null is null: method {c}.{w}, parameter {}",
            "lateinit property {} has not been initialized", "Required value was null.", "Check failed.",
            "Failed requirement.", "List is empty.", "Collection is empty.", "Array is empty.",
            "Collection contains no element matching the predicate.", "Key {} is missing in the map.",
            // org.json
            "No value for {}", "Value {} at {} of type {t} cannot be converted to {j}", "Value {} of type {t} cannot be converted to {j}",
            "Value {} at {n} of type {t} cannot be converted to {j}", "End of input at character {n} of {}",
            "Unterminated string at character {n} of {}", "Unterminated object at character {n} of {}",
            "Unterminated array at character {n} of {}", "Unterminated escape sequence at character {n} of {}",
            "Expected {} at character {n} of {}", "Names must be strings, but {}", "Index {n} out of range [0..{n}){}",
            // Android
            "Unable to start activity {}: {e}", "Unable to resume activity {}: {e}", "Unable to stop activity {}: {e}",
            "Unable to destroy activity {}: {e}", "Unable to create service {}: {e}", "Unable to start receiver {}: {e}",
            "Unable to start service {} with {}", "Error receiving broadcast Intent {}",
            "Unable to add window -- token null is not valid; is your activity running?",
            "Unable to add window -- token {} is not valid; is your activity running?", "Unable to add window{}",
            "View={} not attached to window manager", "Performing stop of activity that is not resumed: {}",
            "Only the original thread that created a view hierarchy can touch its views.{}",
            "Can't create handler inside thread {} that has not called Looper.prepare()",
            "Animators may only be run on Looper threads", "Cannot start this animator on a detached view!",
            "The specified child already has a parent. You must call removeView() on the child's parent first.",
            "addView() must not be called on {}", "Cannot add a null child view to a ViewGroup",
            "parameter must be a descendant of this view", "Must call super constructor{}",
            "Cannot call this method while RecyclerView is computing a layout or scrolling{}",
            "Cannot call this method in a scroll callback{}", "Inconsistency detected. Invalid view holder adapter position{}",
            "Inconsistency detected. Invalid item position {n}({}", "Scrapped or attached views may not be recycled{}",
            "ViewHolder views must not be attached when created{}", "Tmp detached view should be removed from RecyclerView before it can be recycled{}",
            "Can not perform this action after onSaveInstanceState", "Fragment already added: {}", "Fragment {} not attached to {}",
            "Activity has been destroyed", "FragmentManager is already executing transactions",
            "Resource ID #0x{h}", "Resource ID #0x{h} type #0x{h} is not valid", "String resource ID #0x{h}",
            "String array resource ID #0x{h}", "Plurals resource ID #0x{h} {}", "Unable to find resource ID #0x{h}",
            "Drawable {} with resource ID #0x{h}", "File {} from drawable resource ID #0x{h}",
            "File {} from xml type {} resource ID #0x{h}", "Font resource ID #0x{h} could not be retrieved.",
            "Can't convert value at index {n} to color: type=0x{h}", "Can't convert to color: type=0x{h}", "Can't convert to dimension: type=0x{h}",
            "Failed to resolve attribute at index {n}: {}", "You need to use a Theme.AppCompat theme (or descendant) with this activity.",
            "Binary XML file line #{n}: Error inflating class {c}", "Binary XML file line #{n}: Error inflating class {}",
            "Binary XML file line #{n} in {}: Error inflating class {}", "Binary XML file line #{n}{}", "Error inflating class {c}",
            "Canvas: trying to use a recycled bitmap {o}", "Canvas: trying to draw too large({n}bytes) bitmap.",
            "Software rendering doesn't support hardware bitmaps", "Can't call getPixel() on a recycled bitmap",
            "unable to getPixel(), pixel access is not supported on Config#HARDWARE bitmaps", "Can't copy a recycled bitmap",
            "width and height must be > 0", "x must be < bitmap.width()", "y must be < bitmap.height()", "bitmap size exceeds {}",
            "Underflow in restore - more restores than saves", "Recording currently in progress - missing #endRecording() call?",
            "No recording in progress, forgot to call #beginRecording()?", "Shader is not a {}", "no uniform named {}",
            "data parcel size {n} bytes", "Not allowed to start service {}", "No Activity found to handle {}",
            "Permission Denial: {}", "Could not launch activity{}", "Neither user {} nor current process has {}", "Receiver not registered: {}",
            "Context.startForegroundService() did not then call Service.startForeground(){}", "Service not registered: {}",
            "Bad notification for startForeground{}", "Can't toast on a thread that has not called Looper.prepare()",
            "Expected BEGIN_{} but was {} at {}", "Handler ({o}) {}sending message to a Handler on a dead thread", "Already started", "Not started",
            "prepareAsync called in state {n}", "Prepare failed.: status=0x{h}", "setDataSource failed: status = 0x{h}",
            "setDataSourceCallback failed: status = 0x{h}", "Failed to add the track to the muxer", "Failed to stop the muxer",
            "writeSampleData returned an error", "Failed to instantiate extractor.", "Cannot marshall {}",
            // The network and files
            "timeout", "connect timed out", "Read timed out", "SSL handshake timed out", "Connection reset", "Connection reset by peer",
            "Broken pipe", "Socket closed", "Socket is closed", "Software caused connection abort", "Canceled",
            "Unable to resolve host {}", "Failed to connect to {}", "failed to connect to {}", "unexpected end of stream{}",
            "Trust anchor for certification path not found.", "Hostname {} not verified{}", "chain validation failed",
            "Cleartext HTTP traffic to {} not permitted", "write failed: {E}", "read failed: {E}", "{}: open failed: {E}",
            "No space left on device", "{} (No such file or directory)", "{} (Permission denied)",
            // Android's own code, as it gives up
            "JNI DETECTED ERROR IN APPLICATION: {}", "FORTIFY: pthread_mutex_lock called on a destroyed mutex{}",
            "FORTIFY: pthread_mutex_destroy called on a destroyed mutex{}", "FORTIFY: {}", "Scudo ERROR: corrupted chunk header{}",
            "Scudo ERROR: invalid chunk state{}", "Scudo ERROR: {}", "Failed to set damage region on surface{}", "Failed to find entry point{}",
            "ubsan: {}", "terminating due to uncaught exception{}", "terminating with uncaught exception{}", "Invalid shader{}",
            // Ours
            "{p>}", "{p>}; {v} is", "{p>}; {v} holds {v}", "loop",
            "Settings.init() not called", "No application yet", "varint past the end", "varint too long", "length past the end",
            "field past the end", "wire type {n}", "Too large for a preview", "Too large", "Empty", "Not an image",
            "No cover", "No sound", "No video stream", "No audio stream", "Nothing in the {} stream", "No audio stream{}", "No video stream{}", "No {} stream", "No {} stream{}",
            "Not a photo: {}", "Not a video: {}", "Server said {n}", "HTTP {n}", "Cut off at {n} of {n}", "Can't create {}",
            "Can't open {}", "The gallery refused the file", "The gallery gave no file", "MediaStore refused the file",
            "No output stream", "no title_text id", "not a code colors file", "bad count {n}", "bad entry count {n}",
            "keys out of order", "no shape interface", "no corner field", "no copy method", "no reel ids", "no message_list id",
            "not a {} scan", "Not an app resource: {h}", "font file too large", "could not rename {}", "no render tree in {c}",
            "no render tree in {}",
    };

    private static final String[][] PARTS = {
            {"{n}", "(-?\\d+)"}, {"{h}", "([0-9a-fA-F]{1,8})"}, {"{c}", "(" + CLASS + ")"}, {"{t}", "(" + TYPE + ")"},
            {"{t*}", "((?:(?:class|interface) )?" + TYPE + "(?:, (?:(?:class|interface) )?" + TYPE + ")*)"},
            {"{m}", "(" + METHOD + ")"}, {"{f}", "(" + FIELD + ")"}, {"{o}", "(" + OBJECT + ")"},
            {"{C}", "(" + VM_CLASS + ")"}, {"{T}", "(" + VM_TYPE + ")"}, {"{T*}", "(" + VM_TYPE + "*)"}, {"{w}", "(" + MEMBER + ")"},
            {"{j}", "(JSONObject|JSONArray|int|long|double|boolean|String)"}, {"{E}", "(E[A-Z]{2,12}) \\([A-Za-z ]+\\)"},
            {"{p>}", "(" + PART + "(?: > " + PART + ")+)"}, {"{v}", "(" + VIEW + ")"},
            {"{e}", "(.*)"}, {"{}", "(.*?)"},
    };
    private static final Pattern PART_OF_SHAPE = Pattern.compile("\\{[A-Za-z*>]*\\}");
    private static final Pattern EXCEPTION = Pattern.compile("(" + CLASS + ")(?:: (.*))?");

    /** Made the first time one is needed: a phone where nothing stops never does. */
    private static final class Shapes {
        static final List<Shape> ALL = new ArrayList<>();

        static {
            // The ones with nothing that varies first: "No output stream" isn't "No {} stream".
            for (String s : SHAPES) if (!s.contains("{")) ALL.add(new Shape(s));
            for (String s : SHAPES) if (s.contains("{")) ALL.add(new Shape(s));
        }
    }

    /** One shape: the words around what varies, and what each of those is. */
    private static final class Shape {
        private final List<String> words = new ArrayList<>(), kinds = new ArrayList<>();
        private final Pattern pattern;

        Shape(String shape) {
            StringBuilder regex = new StringBuilder();
            Matcher m = PART_OF_SHAPE.matcher(shape);
            int at = 0;
            while (m.find()) {
                String before = shape.substring(at, m.start());
                words.add(before);
                kinds.add(m.group());
                regex.append(Pattern.quote(before)).append(regexOf(m.group()));
                at = m.end();
            }
            words.add(shape.substring(at));
            regex.append(Pattern.quote(shape.substring(at)));
            pattern = Pattern.compile(regex.toString());
        }

        private static String regexOf(String kind) {
            for (String[] p : PARTS) if (p[0].equals(kind)) return p[1];
            throw new IllegalArgumentException(kind);
        }

        /** {@code message} in this shape, with what may not go left out, or null if it's another. */
        String read(String message, int depth) {
            Matcher m = pattern.matcher(message);
            if (!m.matches()) return null;
            StringBuilder out = new StringBuilder(words.get(0));
            for (int i = 0; i < kinds.size(); i++) out.append(kept(kinds.get(i), m.group(i + 1), depth)).append(words.get(i + 1));
            return out.toString();
        }

        private static String kept(String kind, String found, int depth) {
            switch (kind) {
                case "{}":
                    return found.isEmpty() ? "" : "...";
                case "{e}":
                    return exception(found, depth);
                case "{n}":
                    // Longer ones may be an account, a phone number or a time.
                    return found.replace("-", "").length() > 4 ? "#" : found;
                case "{o}":
                    return found.replaceAll("@.*", "");
                default:
                    return found;
            }
        }
    }

    /** "java.lang.IllegalStateException: Too large", another exception as one names its cause. */
    private static String exception(String s, int depth) {
        Matcher m = EXCEPTION.matcher(s);
        if (depth > 2 || !m.matches()) return "...";
        String message = m.group(2) == null ? null : read(m.group(2), depth + 1);
        return m.group(1) + (message == null ? "" : ": " + message);
    }

    private static String read(String s, int depth) {
        for (Shape shape : Shapes.ALL) {
            String kept = shape.read(s, depth);
            if (kept != null) return kept;
        }
        // A cause's text on its own: "java.io.IOException: Broken pipe".
        String kept = exception(s, depth);
        return "...".equals(kept) ? null : kept;
    }

    /** The first line of {@code message} as far as it may leave the phone, or null. */
    static String of(String message) {
        if (message == null) return null;
        int end = message.indexOf('\n');
        String s = (end >= 0 ? message.substring(0, end) : message).trim();
        if (s.isEmpty() || s.length() > 2000) return null;
        String kept = read(s, 0);
        if (kept == null) return null;
        return kept.length() > MAX ? kept.substring(0, MAX - 3).trim() + "..." : kept;
    }
}
