package app.southstar21.extension.instagram.download;

import android.content.Context;
import android.net.Uri;
import android.util.Log;

import java.io.EOFException;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.net.ProtocolException;
import java.net.SocketException;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.net.ssl.SSLException;

import app.southstar21.extension.instagram.Health;
import app.southstar21.extension.shared.Background;
import app.southstar21.extension.shared.settings.Tr;

/**
 * Saving what was picked of one post, one after the other. It goes on when whoever started it is gone,
 * and says how it went by itself then. Everything here is used on the main thread, except where noted.
 */
final class Job {
    private static final String TAG = "southstar21/Download";
    private static final Health.Feature SAVING = Health.feature("Download button", "Saving");

    /** What to keep of a video. A photo is always kept as it is. */
    enum Keep { FILE, SOUND, COVER }

    enum State { WAITING, SAVED, FAILED }

    /** What a part didn't work for. */
    enum Why {
        NETWORK("Check your connection and try again"),
        REFUSED("Instagram wouldn't send the file. Open the post again and retry"),
        NO_SOUND("This video has no sound"),
        FULL("Your phone is out of space"),
        GALLERY("Your phone's gallery didn't take the file"),
        FILE("The file from Instagram couldn't be read");

        /** What to tell, in English: {@link Tr#t} it. */
        final String words;

        Why(String words) {
            this.words = words;
        }

        static Why of(Throwable t) {
            if (t instanceof Downloader.NoSound) return NO_SOUND;
            if (t instanceof Downloader.Refused) return REFUSED;
            String message = String.valueOf(t.getMessage());
            if (message.contains("ENOSPC")) return FULL;
            if (message.startsWith("The gallery") || message.contains("EACCES") || message.contains("EPERM")) return GALLERY;
            if (t instanceof UnknownHostException || t instanceof SocketException || t instanceof InterruptedIOException
                    || t instanceof SSLException || t instanceof ProtocolException || t instanceof EOFException
                    || message.startsWith("Cut off")) return NETWORK;
            return FILE;
        }
    }

    /** One photo or video of the post. */
    static final class Part {
        final Item item;
        /** The file's name without its ending. */
        final String name;
        Keep keep = Keep.FILE;
        boolean picked = true;
        State state = State.WAITING;
        /** Why it didn't work, once it's {@link State#FAILED}. */
        Why why;
        /** Saving its sound found there is none. */
        boolean noSound;
        /** Where it is in the gallery once it's saved. Null if the phone didn't say. */
        Uri uri;
        String mime;

        Part(Item item, String name) {
            this.item = item;
            this.name = name;
        }
    }

    interface Listener {
        /** One part is saved, or didn't work. */
        void onPart(Part part);

        void onEnd();
    }

    /** The posts being saved right now, so one isn't saved twice at the same time. */
    private static final Map<String, Job> running = new HashMap<>();

    /** The post. */
    final String id;
    final List<Part> parts = new ArrayList<>();
    /** How many pages the post has: one that can't be read isn't in {@link #parts}. */
    private final int pages;
    /** Who shows how it goes. Without one there's a short message at the end. */
    Listener listener;
    /** How much of the part being loaded is there, written by the thread that loads it. */
    private volatile float loaded;

    Job(String id, List<Item> items, List<String> names, int pages) {
        this.id = id;
        this.pages = pages;
        for (int i = 0; i < items.size(); i++) parts.add(new Part(items.get(i), names.get(i)));
    }

    static Job running(String id) {
        return running.get(id);
    }

    List<Part> picked() {
        List<Part> out = new ArrayList<>();
        for (Part p : parts) if (p.picked) out.add(p);
        return out;
    }

    int count(State state) {
        int n = 0;
        for (Part p : parts) if (p.picked && p.state == state) n++;
        return n;
    }

    /** How far it is, from 0 to 1. What didn't work doesn't count. */
    float progress() {
        int all = picked().size();
        return all == 0 ? 0f : Math.min(1f, (count(State.SAVED) + loaded) / all);
    }

    /** Saves what's picked and isn't saved yet: after a failure, only the rest. */
    void start(Context context) {
        if (running.containsKey(id)) return;
        running.put(id, this);
        List<Part> todo = new ArrayList<>();
        for (Part p : parts) {
            if (!p.picked || p.state == State.SAVED) continue;
            p.state = State.WAITING;
            todo.add(p);
        }
        Context app = context.getApplicationContext();
        Background.runLong(() -> work(app, todo));
    }

    /** Off the main thread. */
    private void work(Context app, List<Part> todo) {
        Throwable fault = null;
        for (int i = 0; i < todo.size(); i++) {
            Part part = todo.get(i);
            Downloader.Saved saved = null;
            Why why = null;
            try {
                saved = Downloader.save(app, part.item, part.keep, part.name, f -> loaded = f);
            } catch (Throwable t) {
                // A lost connection isn't a fault of the patch.
                if (!(t instanceof IOException)) fault = t;
                why = Why.of(t);
                Log.w(TAG, "Couldn't save " + (i + 1) + " of " + todo.size(), t);
            }
            Downloader.Saved got = saved;
            Why failed = why;
            Background.post(() -> {
                loaded = 0f;
                part.state = got != null ? State.SAVED : State.FAILED;
                part.why = failed;
                part.noSound |= failed == Why.NO_SOUND;
                if (got != null) {
                    part.uri = got.uri;
                    part.mime = got.mime;
                }
                if (listener != null) listener.onPart(part);
            });
        }
        if (fault != null) Health.report(SAVING, fault);
        Background.post(() -> {
            running.remove(id);
            if (listener != null) listener.onEnd();
            else Downloader.say(app, result());
        });
    }

    /** How it went, for the short message. */
    String result() {
        int saved = count(State.SAVED), missing = Math.max(0, pages - parts.size());
        return result(saved, picked().size() + missing, why());
    }

    /** Why the first of those that didn't work didn't; a lost connection if none says. */
    Why why() {
        for (Part p : parts) if (p.picked && p.state == State.FAILED && p.why != null) return p.why;
        return Why.NETWORK;
    }

    static String result(int saved, int all, Why why) {
        if (saved == all) return Tr.t("Saved to the gallery");
        if (saved == 0) {
            return why == Why.NETWORK ? Tr.t("Couldn't download. Check your connection and try again.") : Tr.t(why.words);
        }
        return Tr.f("Saved %1$d of %2$d. Try again for the rest.", saved, all);
    }
}
