package app.southstar21.extension.instagram.download;

import java.io.StringReader;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

/**
 * The sharpest version of a video, from the list of streams (a DASH manifest) Instagram plays it
 * from. The picture and the sound are two files there. Only streams an Android phone can put
 * together into one MP4 are looked at: H.264 or H.265 with AAC.
 */
final class Dash {
    /** Longer than any manifest seen, so a broken one can't fill the memory. */
    private static final int MAX_LENGTH = 2_000_000;
    /** "PT1M4.3S", a length of time as XML writes it. */
    private static final Pattern LENGTH = Pattern.compile(
            "mediaPresentationDuration=\"P(?:0D)?T(?:(\\d{1,3})H)?(?:(\\d{1,5})M)?(?:(\\d{1,6}(?:\\.\\d{1,9})?)S)?\"");

    /** Null from {@link #read} when no picture stream can be used. */
    final Rendition video;
    /** The sound's address; null for a video without sound, or with sound that can't be used. */
    final String audio;
    /** Whether there's a sound stream at all. */
    final boolean hasSound;

    private Dash(Rendition video, String audio, boolean hasSound) {
        this.video = video;
        this.audio = audio;
        this.hasSound = hasSound;
    }

    /** The best streams in {@code manifest}, or null if there's nothing usable in it. */
    static Dash parse(String manifest) {
        Dash d = read(manifest);
        // Sound that can't be put into the file: the ordinary version, which has it, is the better one.
        return d == null || d.video == null || d.hasSound && d.audio == null ? null : d;
    }

    /** All that's known from {@code manifest}, also what can't be joined. Null if it lists no streams. */
    static Dash read(String manifest) {
        if (manifest == null || manifest.length() > MAX_LENGTH || manifest.indexOf('<') < 0) return null;
        // A manifest has no document type. One that does could make the parser load other files.
        if (manifest.contains("<!DOCTYPE") || manifest.contains("<!ENTITY")) return null;
        try {
            Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                    .parse(new InputSource(new StringReader(manifest)));
            Rendition video = null;
            long videoRate = -1, audioRate = -1;
            String audio = null;
            boolean hasSound = false;
            NodeList sets = doc.getElementsByTagName("Representation");
            for (int i = 0; i < sets.getLength(); i++) {
                Element r = (Element) sets.item(i);
                String mime = inherited(r, "mimeType"), codecs = inherited(r, "codecs");
                String type = mime.isEmpty() ? inherited(r, "contentType") : mime;
                boolean sound = type.startsWith("audio") || codecs.startsWith("mp4a");
                if (sound) hasSound = true;
                String url = baseUrl(r);
                if (!Rendition.usable(url)) continue;
                long rate = number(r.getAttribute("bandwidth"));
                if (sound) {
                    // Plain AAC (mp4a.40.x) only: the newer xHE-AAC (mp4a.40.42) doesn't play everywhere.
                    if (codecs.startsWith("mp4a.40") && !codecs.equals("mp4a.40.42") && rate > audioRate) {
                        audioRate = rate;
                        audio = url;
                    }
                    continue;
                }
                if (!(codecs.startsWith("avc1") || codecs.startsWith("avc3") || codecs.startsWith("hvc1")
                        || codecs.startsWith("hev1"))) continue;
                Rendition v = new Rendition(url, (int) number(inherited(r, "width")), (int) number(inherited(r, "height")));
                if (video == null || v.pixels() > video.pixels() || v.pixels() == video.pixels() && rate > videoRate) {
                    video = v;
                    videoRate = rate;
                }
            }
            return sets.getLength() == 0 ? null : new Dash(video, audio, hasSound);
        } catch (Exception e) {
            return null;
        }
    }

    /** How long the video is by its manifest, 0 if it doesn't say. */
    static int seconds(String manifest) {
        if (manifest == null) return 0;
        Matcher m = LENGTH.matcher(manifest);
        if (!m.find()) return 0;
        double all = part(m.group(1)) * 3600 + part(m.group(2)) * 60 + part(m.group(3));
        // Never 0:00 for a very short one.
        return all <= 0 ? 0 : (int) Math.max(1, Math.round(all));
    }

    private static double part(String s) {
        return s == null ? 0 : Double.parseDouble(s);
    }

    /** An attribute of a stream, or of the group it's in. */
    private static String inherited(Element e, String name) {
        for (Node n = e; n instanceof Element; n = n.getParentNode()) {
            String v = ((Element) n).getAttribute(name);
            if (!v.isEmpty()) return v;
        }
        return "";
    }

    private static String baseUrl(Element representation) {
        NodeList urls = representation.getElementsByTagName("BaseURL");
        return urls.getLength() == 0 ? null : urls.item(0).getTextContent().trim();
    }

    private static long number(String s) {
        try {
            return Long.parseLong(s.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
