package app.southstar21.extension.shared.community;

import java.util.ArrayList;
import java.util.List;

/**
 * The privacy policy of Community themes, bug reports and suggestions, in the app: the same as PRIVACY.md in the
 * server's repo, as rows of what's kept and why. It ships with the patch, so reading it sends nothing.
 */
final class Privacy {
    /**
     * The policy's version. Raise it, and add what changed to {@link #CHANGES}, whenever its words
     * change: everyone who agreed to an older one is asked again before anything more is sent.
     */
    static final int VERSION = 7;
    static final String UPDATED = "1 January 2027"; // i18n: skip

    /** {@link #UPDATED}, written in the menu's language. */
    static String updated() {
        try {
            java.util.Date d = new java.text.SimpleDateFormat("d MMMM yyyy", java.util.Locale.ENGLISH).parse(UPDATED);
            return new java.text.SimpleDateFormat("d MMMM yyyy", app.southstar21.extension.shared.settings.Tr.locale())
                    .format(d);
        } catch (Exception e) {
            return UPDATED;
        }
    }

    /**
     * One policy and one agreement for all of it, in each app: what agreeing turns on, and how to take it back. Shown
     * above the sections, with {@link #LEAVE_HOW}.
     */
    static final String INTRO = "One policy and one agreement for Community themes, bug reports and suggestions. "
            + "Agreeing turns them on; Stop using Community, in Community's Profile or in Report a bug, takes the agreement back "
            + "and turns them off. They're in Instagram, YouTube Music, Reddit, X, YouTube and Pinterest, and each app is "
            + "on its own: you agree in it, it has its own random id and sign-in, and stopping in one doesn't stop the others.";
    /** How to leave, under a panel titled "You can always leave". */
    static final String LEAVE_HOW = "Turn off bug reports and Community whenever you like, in Community's Profile or in Report a bug. "
            + "Nothing more is sent from this app after that. Have an account? Delete it in Community's Profile, with everything you sent while signed in.";

    static final String REPO = "https://github.com/southstar21dev/southstar21-patches-community";
    static final String ON_GITHUB = REPO + "/blob/main/PRIVACY.md";
    static final String CONTACT = "support@southstar21.dev";

    private Privacy() {
    }

    /** A row: its line icon, what, why, and what tapping it opens (a link, or null). */
    static final class Item {
        final String icon, title, body, link;

        Item(String icon, String title, String body) {
            this(icon, title, body, null);
        }

        Item(String icon, String title, String body, String link) {
            this.icon = icon;
            this.title = title;
            this.body = body;
            this.link = link;
        }
    }

    /** A heading, a line under it if any, its rows, and a note after them if any. */
    static final class Section {
        final String title, intro, outro;
        final Item[] items;

        Section(String title, String intro, String outro, Item... items) {
            this.title = title;
            this.intro = intro;
            this.outro = outro;
            this.items = items;
        }
    }

    /** The short version, first on the policy and on the first-open notice. */
    static final Item[] GLANCE = {
            new Item("nocam", "Your account in the app is never used",
                    "Your account in Instagram or the other apps is never linked, read or sent."),
            new Item("lock", "Nothing is sent until you agree",
                    "Before that, the app sends nothing to the server at all."),
            new Item("trash", "Delete what you sent",
                    "Your account goes with its themes, ratings, bug reports and suggestions, in Community's Profile. "
                            + "Bug reports and suggestions you sent from another app without signing in: one by one, there."),
            new Item("code", "The server is open source",
                    "Its code is public, so you can check what it keeps.", REPO),
    };

    static final Section[] SECTIONS = {
            new Section("At a glance", null, null, GLANCE),
            new Section("Without an account", null, null,
                    new Item("hash", "Adding a theme", "The app sends a random id made for this install, never "
                            + "anything from your phone or your account in this app. The server keeps only a one-way hash of it, next to the "
                            + "theme, so each install counts once."),
                    new Item("flag", "Reporting a theme", "The reason you pick and the random id made for this "
                            + "install. The server keeps only a one-way hash of the id, so each install reports a "
                            + "theme once."),
                    new Item("link", "Opening a shared link",
                            "The theme's open count goes up by one. Nothing about you is kept.")),
            new Section("With an account",
                    "You need one only to share and rate themes. You sign in with Google or GitHub. It's one account for "
                            + "all the apps; you sign in in each app on its own, and the sign-in stays in that app's storage.",
                    "Your name and profile picture from Google or GitHub are not copied.",
                    new Item("mail", "Your Google or GitHub id and email", "To recognize you when you sign in "
                            + "again. Never shown to anyone, never used to contact you unless you write first."),
                    new Item("at", "Your handle and avatar",
                            "Shown next to the themes you share. The avatar is one of the app's own."),
                    new Item("palette", "The themes you share", "Name, build code (which says the app), when, "
                            + "and where they are in review, to show them in Community."),
                    new Item("star_o", "Your ratings", "To count each account once per theme.")),
            new Section("The random id of this install", null, null,
                    new Item("hash", "One id for all of it", "The same id goes with a theme you add, a theme you report, and "
                            + "your bug reports and suggestions. The server keeps only a one-way hash of it with each, but the "
                            + "hashes can be the same, so it could tell that they came from the same install. It never "
                            + "goes in a web address, so it isn't in the server's log.")),
            new Section("Bug reports and suggestions", null, null,
                    new Item("phone", "Which app", "Each one says which app it was sent from."),
                    new Item("bulb", "What a suggestion sends", "What you write, the patch if you pick one, "
                            + "screenshots if you add them, the app's version and the patches' version, and the random "
                            + "id made for this install. No phone model, Android version, settings, list of patches, "
                            + "crashes or what stopped working. Sent while signed in, it is also tied to your account. "
                            + "What is said below about screenshots, what becomes public, your GitHub name, how long "
                            + "it's kept, deleting and limits goes for both."),
                    new Item("person", "No account needed", "Anyone who agrees to this policy can send one."),
                    new Item("send", "What a bug report sends", "What you write, the phone details and settings you "
                            + "leave on, the list of your other southstar21 patches that are on if you leave it on, "
                            + "in Instagram, which features of the patches stopped working since it last started or the "
                            + "time before, if you leave it on (each with the error's type, where in the patches' code it happened, "
                            + "and its message if it's one that Android, Java or the patches are known to use, without "
                            + "what varies in it, such as names, text and links), "
                            + "screenshots if you add them, whether Piko, HushGram or Morphe Patches is installed "
                            + "(always, so the issue says so), the settings you changed in them if you say yes, and the random id "
                            + "made for this install, so this phone can list your reports. The server keeps only a "
                            + "one-way hash of the id. Sent while signed in, a report is also tied to your account, "
                            + "so it's listed and deleted with it."),
                    new Item("warning", "Crashes, in Instagram", "If it crashed in the last day, a report says so too, "
                            + "unless you turn off What stopped working: the error's type, its message by the same rule, where in "
                            + "Instagram's or the patches' code it happened, and which glass parts were on screen. The full crash logs stay on this phone."),
                    new Item("grid", "Screenshots", "Up to 4, 10 MB each. They're public on the issue, on GitHub, "
                            + "with everything they show. What is hidden in the file, such as where and when a photo was taken "
                            + "and with which phone, is taken out on this phone before it's sent. "
                            + "Screen recordings can only be added on GitHub itself, with your own GitHub account."),
                    new Item("eye", "What becomes public", "The issue on GitHub: everything the Review screen shows "
                            + "you before you send. Never the install id."),
                    new Item("at", "Your GitHub name", "Only when you're signed in with GitHub and turn on Mention "
                            + "me. Then it's on the issue, and GitHub notifies you of replies."),
                    new Item("clock", "How long the server keeps it", "Until 30 days after the issue is closed, "
                            + "then it's deleted. Issues on GitHub stay, like any other."),
                    new Item("trash", "Deleting a report", "Delete it in the app: it leaves the server at once, "
                            + "and its text on GitHub is replaced with \"Removed by the reporter\". The issue's title may stay, "
                            + "GitHub's edit history can still show the old text, and screenshots already on GitHub may stay "
                            + "there, at their links. Write to me to have those removed too."),
                    new Item("lock", "Limits", "A few reports a day per install, to keep spam out.")),
            new Section("Health messages", null, null,
                    new Item("pulse", "What this phone sends", "As Instagram starts, and when you open Health, the "
                            + "app asks the server for my notes on the patches, such as a known issue on a new "
                            + "Instagram build. The request says nothing about you, this phone or this install, "
                            + "not even the Instagram version: the app picks the notes for its version itself. The "
                            + "notes only say something; nothing in the app is switched on or off by them. The other apps "
                            + "don't ask for these.")),
            new Section("Google's fonts, in Instagram", null, null,
                    new Item("cloud", "Only if you pick one", "A Google font in the Look studio is downloaded from Google by "
                            + "Google Play services, which then knows which font this phone asked for. That has nothing to do with my "
                            + "server or with this agreement, and it doesn't happen while no such font is picked or previewed.")),
            new Section("Logs", null, null,
                    new Item("list", "Requests, kept 3 days",
                            "When, what was asked for and the answer, to spot errors and abuse. No IP addresses. A shared "
                                    + "link opened in a browser also leaves the browser's name and the page it was opened from."),
                    new Item("timer", "Your IP address", "Every request comes from one. My server uses it to stop spam, in memory "
                            + "only, for up to an hour. Cloudflare, which stands in front of the server, sees it too, under its "
                            + "own privacy policy.")),
            new Section("Where it lives", null, null,
                    new Item("server", "A server I run myself",
                            "Behind Cloudflare. Backups are encrypted and kept for 14 days."),
                    new Item("code", "Open source", "The server's code, the rules for who may read and change "
                            + "what, and this policy are all on GitHub, under the AGPL-3.0.", REPO)),
            new Section("Stopping", null, null,
                    new Item("stop", "Stop using Community", "In Community's Profile, Danger zone, or in Report a bug. It turns off "
                            + "Community, bug reports and suggestions in this app, signs you out in it and takes back your agreement "
                            + "there: this app sends nothing more until you agree again. Your account, if you have one, stays "
                            + "until you delete it, and themes you added stay.")),
            new Section("Deleting", null, null,
                    new Item("trash", "Delete my account and themes", "In Community's Profile, Danger zone. Your "
                            + "account, the themes you shared, your ratings, and the bug reports and suggestions you sent while signed in, from every app, all go at once, and "
                            + "leave the backups within 14 days. The issues of your reports on GitHub say \"Removed "
                            + "by the reporter\" and are closed, with the same limits as deleting one report. A "
                            + "theme you added from someone else stays on your phone: it's yours."),
                    new Item("person", "What isn't tied to your account", "Bug reports and suggestions you sent without signing in: "
                            + "the app you delete your account in deletes its own first. Delete the ones from other apps one by one, "
                            + "in the app you sent them from. The one-way hash of this install's id stays with "
                            + "the themes you added or reported, so each install still counts once.")),
            new Section("Changes", null, null,
                    new Item("restart", "If this policy changes",
                            "The app shows what changed and asks you to agree again before it sends anything more.")),
            new Section("Contact", null, null,
                    new Item("mail", CONTACT, "For questions, or to ask what is stored about you.",
                            "mailto:" + CONTACT)),
    };

    /**
     * What changed in each version after the first, as {title, why} rows: {@code CHANGES[0]} is
     * version 2's, and so on.
     */
    static final String[][][] CHANGES = {
            {
                    {"Bug reports", "What a report sends, what becomes public on GitHub, and how long the server keeps it."},
                    {"Your GitHub name", "Kept only if you sign in with GitHub and turn on Mention me."},
            },
            {
                    {"Reporting a theme", "It sends the reason and this install's random id, kept as a one-way hash."},
                    {"What a report sends", "Also your other patches that are on, whether Piko or HushGram is "
                            + "installed, and your account if you're signed in."},
                    {"Screenshots", "They may stay on GitHub after a report is deleted."},
                    {"Where to stop or delete", "In Community's Profile, and Stop using in Report a bug too."},
            },
            {
                    {"What a report sends", "Also which features of the patches stopped working, with the error's "
                            + "type and where in the patches' code, if you leave it on. Never text from the screen."},
                    {"Health messages", "The app asks the server for my notes on the patches as Instagram "
                            + "starts and when you open Health. The request carries nothing about you or this phone."},
            },
            {
                    {"Crashes", "A bug report also says where Instagram crashed in the last day, unless you turn off "
                            + "What stopped working. The report becomes a public issue on GitHub."},
            },
            {
                    {"More apps", "Community, with its themes and bug reports, is also in YouTube Music, Reddit, X, "
                            + "YouTube and Pinterest. You agree in each app on its own, one account works in all of them, and "
                            + "themes and reports say which app they're from."},
                    {"Suggestions", "You can also suggest something. It sends less than a bug report, and becomes "
                            + "a public issue on GitHub the same way."},
                    {"Other patch sets", "A bug report also says whether Morphe Patches is installed."},
            },
            {
                    {"What goes with an error", "Less: its message goes only if it's one that Android, Java or the patches are "
                            + "known to use, without what varies in it."},
                    {"Screenshots", "What is hidden in the file, such as where a photo was taken, is taken out before it's sent."},
                    {"What this policy said wrong", "Deleting your account doesn't delete reports you sent from other apps without signing in, "
                            + "GitHub can still show parts of a deleted report, your IP address is used in memory for up to an "
                            + "hour, not a minute, and one random id goes with themes and reports alike. That was so "
                            + "before too: now it says so."},
                    {"New here", "Google's fonts in Instagram, and that Cloudflare sees your IP address."},
            },
    };

    /** What changed since {@code agreed}, newest first. */
    static List<String[]> changesSince(int agreed) {
        List<String[]> out = new ArrayList<>();
        for (int v = VERSION; v > Math.max(1, agreed); v--) {
            int i = v - 2;
            if (i >= 0 && i < CHANGES.length) {
                for (String[] change : CHANGES[i]) out.add(change);
            }
        }
        return out;
    }
}
