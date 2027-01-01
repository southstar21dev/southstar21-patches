package app.southstar21.extension.shared.compat;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The other developers' patches these were patched together with, by app, with every patch of theirs
 * on. Each set has a page of its own under Compatibility, in this app or not. The names are theirs, as
 * Morphe Manager shows them. When a set is checked again, its versions and patches here change with it.
 */
public final class PatchSets {
    private PatchSets() {
    }

    /** The sets for {@code app}, those most people have first. */
    public static List<PatchSet> of(String app) {
        switch (app) {
            case "x":
                return Arrays.asList(
                        new PatchSet("Piko", "crimera", "crimera/piko", 0xFF12A57A)
                                .checked("3.13.0, 3.14.0-dev.4", true)
                                .told("app.morphe.extension.newx.settings.NewXSettingsActivity")
                                // The ones for these X versions: 3.13.0 also has some for older ones only.
                                .patches(58),
                        new PatchSet("X Swipe Patches", "richomeless", "richomeless/x-swipe-patch", 0xFF4C6FFF)
                                .checked("1.16.0, 1.17.0-dev.4", true)
                                .told("app.template.extension.xswipe.SwipeSettings")
                                .patches("Ambient mode", "Background audio fades",
                                        "Bypass country withheld restrictions", "Clean share links", "Exact post time",
                                        "Floating frosted glass navigation bar", "Hide bars in landscape fullscreen",
                                        "Hosts on their own row", "Import/Export login token", "Modern side menu",
                                        "Open mics first", "Patch settings", "Quiet Space, video unmuted",
                                        "Smooth scrolling", "Smooth show more", "Smooth Spaces movement", "Smooth video seek bar",
                                        "Speaker avatar pulse",
                                        "Swipe video to dismiss", "Sync Spaces mic with audio",
                                        "Translate in text selection", "Unlock app icons"),
                        new PatchSet("Piko NewX Handy", "Himare4092", "Himare4092/piko-newx-handy", 0xFF00A3B4)
                                .checked("1.8.3", false)
                                .told("app.pikoja.extension.newx.HandySettingsBridge")
                                .patches("Customize Liquid Glass transparency",
                                        "Enable extra Liquid Glass UI & quality",
                                        "Enable Liquid Glass navigation bar",
                                        "Force bottom navigation bar on tablets", "Hide Boost button",
                                        "Hide Grok buttons", "Japanese translation for Piko NewX"),
                        new PatchSet("RLX Patches", "RAMiK4", "RAMiK4/rlx-patches", 0xFFD6455D)
                                .checked("2.9.8", false)
                                .told("app.rlx.extension.newx.RlxDefaults").builtOn("Piko")
                                .patches(59),
                        new PatchSet("Ahmed Yarub's Patches", "ahmedyarub", "ahmedyarub/morphe-patches", 0xFF7A5AF8)
                                .checked("1.42.0", false)
                                .told("app.ahmedyarub.extension.x.MainActivity")
                                .patches("Add ability to copy media link", "Custom download folder",
                                        "Custom share menu", "Custom sharing domain",
                                        "Customize default reply sorting", "Customize explore tabs",
                                        "Customize Inline action Bar items", "Customize Navigation Bar items",
                                        "Customize notification tabs", "Customize search suggestions",
                                        "Customize search tab items", "Customize side bar items",
                                        "Customize timeline top bar", "Delete from database",
                                        "Disable auto timeline scroll on launch", "Enable debug menu for posts",
                                        "Enable force HD videos", "Enable Undo Posts", "Feed filters",
                                        "Filter posts by keyword", "Follow button on posts", "Force enable translate",
                                        "Handle custom twitter links", "Hide badges from navigation bar icons",
                                        "Hide Banner", "Hide Community Notes", "Hide FAB", "Hide Grok buttons",
                                        "Hide promote button", "Hook feature flag", "Import/Export login token",
                                        "Keep signed in across reinstalls", "Legacy share links", "Native downloader",
                                        "Native reader mode", "Native translator", "No shortened URL", "Remove Ads",
                                        "Remove premium upsell", "Share Tweet as Image", "Show poll results",
                                        "Show sensitive media", "Support external downloader",
                                        "Unlock Premium checks"),
                        new PatchSet("X-Posed Patches", "AetherMagee", "AetherMagee/xposed-patches", 0xFF5B6B8C)
                                .checked("1.3.0", false).madeFor("12.53.0")
                                .told("app.xposed.extension.Settings")
                                .patches("Account location badges", "NewX: Account location badges"),
                        new PatchSet("d3skdev", "d3skdev", "d3skdev/morphe-patches", 0xFFB7791F)
                                .checked("1.2.0", false)
                                .told("app.mypatches.extension.x.ViewCount")
                                .patches("Close popup when video ends", "Disable video loop", "Screen timeout when video stops", "Show view count"),
                        new PatchSet("hexain99 Patches", "hexain99", "hexain99/morphe-patches", 0xFF2E9E5B)
                                .checked("2026.12.12", false)
                                .told("app.hexain99.extension.newx.AccountOrderPatch")
                                .patches("NewX: Custom account order", "NewX: Fix composer account switcher"),
                        new PatchSet("Stress Free X", "SirKimochi", "SirKimochi/StressFreeX", 0xFF3BA7A0)
                                .checked("1.0.2", false).madeFor("12.53.0")
                                .patches("Hide Follows you indicator", "Hide own follower count",
                                        "Hide own following count"));
            case "reddit":
                return Arrays.asList(
                        new PatchSet("Morphe", "MorpheApp", "MorpheApp/morphe-patches", 0xFF2F80ED)
                                .checked("2.8.0, 2.9.0-dev.8", true)
                                .told("app.morphe.extension.reddit.settings.Settings")
                                .patches(108),
                        new PatchSet("bin0culars", "bin0culars", "bin0culars/bin0culars-patches", 0xFF8E5CF7)
                                .checked("1.26.0, 1.27.0-dev.12", true)
                                .told("app.bin0culars.extension.reddit.settings.BinocularsMods")
                                .patches(58),
                        new PatchSet("Tweakbox Patches", "kryptobolt07", "kryptobolt07/tweakbox-patches", 0xFF0E9AA7)
                                .checked("1.8.1, 1.9.0-dev.2", false)
                                .told("app.tweakbox.extension.reddit.Dock")
                                .patches("Chat links", "Copy post text", "Customize navigation bar",
                                        "Customize profile and Search tabs", "Faster chats",
                                        "Hide app update prompts", "Hide chat typing indicator",
                                        "Mark chat messages unread", "Open blocked profiles directly",
                                        "Patch diagnostics", "Profile and list filters", "Profile comment cards",
                                        "Recover hidden and deleted content", "Saved, History and personal lists",
                                        "Search chat messages", "View posts signed out"),
                        new PatchSet("redditpatch", "nullfieldloop", "nullfieldloop/redditpatch", 0xFFFF5A36)
                                .checked("1.4.1, 1.4.2-dev.1", false)
                                .told("app.morphe.extension.reddit.MorpheSettingsActivity")
                                .patches("Add/restore r/all feed", "Add/restore r/all in sidebar", "Change app name",
                                        "Compact feed density", "Disable ad telemetry",
                                        "Disable auto-refresh and back-to-exit refresh", "Disable video autoplay",
                                        "Filter subreddits in Home and Popular", "Hide ads",
                                        "Hide navigation clutter", "Hide UI clutter", "Log exceptions",
                                        "Morphe settings", "Persistent anonymous browsing", "Quick anonymous toggle",
                                        "Sanitize share links"),
                        new PatchSet("Adobo", "jkennethcarino", "jkennethcarino/adobo", 0xFFA8552A)
                                .checked("2.1.0", false)
                                .told("dev.jkcarino.extension.reddit.frontpage.AdBlocker")
                                .patches("Colorize comment indent lines", "Disable bottom navigation bar auto-hide",
                                        "Disable home feed auto-refresh", "Disable home feed refresh on back to exit",
                                        "Disable home feed swipe", "Disable home screen redirect",
                                        "Disable post detail swipe", "Disable screenshot banner", "Enable guest mode",
                                        "Hide Ask button from search bar", "Hide awards", "Hide community highlights",
                                        "Hide community menu badge", "Hide crosspost",
                                        "Hide mod queue's auto-enforce banner", "Hide post view counts",
                                        "Hide prominent search bar", "Hide related posts",
                                        "Hide search answers preview", "Hide share count", "Hide upvote scores",
                                        "Hide user community badges", "Hide user flairs", "Hide videos for you",
                                        "Make system navigation bar transparent", "Open external links directly",
                                        "Remove ads and telemetry", "Sanitize share links"),
                        new PatchSet("Santodan Patches", "Santodan", "Santodan/santodan-patches", 0xFF3E7C59)
                                .checked("0.25.0", false).madeFor("2026.52.0")
                                .told("software.santodan.extension.redditfilter.RedditContentFilter")
                                .patches("Reddit - Content filters (Experimental)",
                                        "Reddit - Content filters (Experimental, any version)",
                                        "Reddit - Show comments from users who blocked you",
                                        "Reddit - Show flairs in home feed (Experimental)",
                                        "Reddit - Show flairs in home feed (Experimental, any version)",
                                        "Reddit - Show hidden profile activity (Experimental)",
                                        "Reddit - Start as guest",
                                        "Reddit - Start as guest (Experimental, any version)"),
                        new PatchSet("Ahmed Yarub's Patches", "ahmedyarub", "ahmedyarub/morphe-patches", 0xFF7A5AF8)
                                .checked("1.42.0", false)
                                .patches("Remove Reddit Pro section", "Remove Resources and Games on Reddit sections"),
                        new PatchSet("pomee4 Patches", "pomee4", "pomee4/morphe-patches", 0xFFC2487E)
                                .checked("3.3.2", false).madeFor("2026.46.0")
                                .told("app.pomee4.extension.commentswipe.SettingsActivity")
                                .patches("Swipe actions"),
                        new PatchSet("Reddit Media Sort Patches", "sickduck60", "sickduck60/morphe-reddit-sort", 0xFFC98A00)
                                .checked("1.0.4", false).madeFor("2026.40.0")
                                .told("app.sickduck60.extension.reddit.MediaSortExtension")
                                .patches("Media type sort"));
            case "youtube":
                return Arrays.asList(
                        new PatchSet("Morphe", "MorpheApp", "MorpheApp/morphe-patches", 0xFF2F80ED)
                                .checked("2.8.0, 2.9.0-dev.8", true)
                                .told("app.morphe.extension.youtube.settings.Settings")
                                .patches(155),
                        new PatchSet("RLX Patches", "RAMiK4", "RAMiK4/rlx-patches", 0xFFD6455D)
                                .checked("2.9.8", false)
                                .told("app.rlx.extension.shared.RlxDefaults").builtOn("Morphe")
                                .patches(157),
                        new PatchSet("M3-Redesign", "iAmGodKiller", "iAmGodKiller/M3-Redesign", 0xFF6750A4)
                                .checked("1.0.270", false)
                                .told("app.morphe.extension.youtube.patches.fullscreen.YouTubeAddonSettings")
                                .patches("Fullscreen player layout", "Glass navigation bar blur",
                                        "Glass navigation bar spacing & margins",
                                        "Navigation bar icon outline shadow", "Portrait player aspect ratio",
                                        "Remove top black bar", "Scroll away home toolbar",
                                        "Tablet landscape watch layout", "Tablet video action bar layout",
                                        "Transparent status bar (YouTube)", "Unified menus"),
                        new PatchSet("PatchLab", "stivencop-lab", "stivencop-lab/PatchLab", 0xFF0F766E)
                                .checked("0.40.2", false)
                                .told("app.patchlab.youtube.perf.PerformanceEngine")
                                .patches("AI Voice Dubbing", "Allow screenshots and screen recording",
                                        "Background playback and PiP", "Change package name",
                                        "CPU and battery optimization", "Custom filter", "Customize navigation bar",
                                        "Disable analytics and telemetry", "Download videos & music",
                                        "GmsCore support", "Hide Cast buttons", "Hide cinematic ambient backdrop",
                                        "Hide live chat components", "Hide Playables and Games",
                                        "Hide promos and popups", "Hide Shorts components", "Memory optimization",
                                        "Network optimization", "PatchLab Advanced Audio Engine",
                                        "PatchLab Advanced Player", "PatchLab settings", "PatchLab Smart Feed",
                                        "PatchLab Theme and Personalization", "Player enhancements",
                                        "Premium header logo", "Remove ads",
                                        "Return YouTube Dislike, Advanced Counters", "Smart Buffer", "SponsorBlock",
                                        "Spoof video streams", "Stability and startup fixes"),
                        new PatchSet("Anchored AI Captions", "YYDarlinker", "YYDarlinker/morphe-ai-caption-translator", 0xFF3366CC)
                                .checked("2.1.1", false)
                                .told("app.yydarlinker.aicaptions.TranslationSettings")
                                .patches("AI caption translator"),
                        new PatchSet("Ayufa YouTube Patches", "Ayufa", "Ayufa/ayufa-youtube-patches", 0xFFE06C2B)
                                .checked("1.2.0", false)
                                .told("app.ayufa.extension.youtube.LiveLatencyKeeper")
                                .patches("Hide live chat clutter", "Live latency keeper"),
                        new PatchSet("YouTube Session Sync", "barnabe-jouanard", "barnabe-jouanard/yt-session-sync", 0xFF4B8B3B)
                                .checked("0.1.5", false)
                                .told("app.sessionsync.extension.SessionSyncSettingsUi")
                                .patches("Playback session sync"),
                        new PatchSet("Origin Island Patches", "JacksonJones2003", "JacksonJones2003/origin-island-patches", 0xFF3D5A80)
                                .checked("1.15.1", false)
                                .told("app.originisland.extension.WideCommentsPatch")
                                .patches("Comments under the video", "Origin Island music card", "Pause on fold"),
                        new PatchSet("OrangeTree Patches", "OrangeTree-Dev", "OrangeTree-Dev/Morphe-Patches", 0xFFE8850C)
                                .checked("2.26.12.31.0549", false).madeFor("21.35.448")
                                .told("app.orangetree.ytmaitag.extension.ShortsToSubscriptionsPatch")
                                .patches("Shorts to Subscriptions"),
                        new PatchSet("needfish", "needfish", "needfish/channel-blocker-patches", 0xFF8A6D3B)
                                .checked(null, false).apart("21.23.492, 21.28.208, 21.30.216")
                                .told("app.kitan.extension.youtube.ChannelBlocker")
                                .patches("Block channel"),
                        // Its last release for Morphe: newer ones are made for another manager.
                        new PatchSet("anddea", "anddea", "anddea/revanced-patches", 0xFF00897B)
                                .checked("4.4.0-dev.9", false).madeFor("21.35.448")
                                .told("app.morphe.extension.youtube.patches.utils.PatchStatus")
                                .patches(92));
            case "music":
                return Arrays.asList(
                        new PatchSet("Morphe", "MorpheApp", "MorpheApp/morphe-patches", 0xFF2F80ED)
                                .checked("2.8.0, 2.9.0-dev.8", true)
                                .told("app.morphe.extension.music.settings.Settings")
                                .patches(83),
                        new PatchSet("RLX Patches", "RAMiK4", "RAMiK4/rlx-patches", 0xFFD6455D)
                                .checked("2.9.8", false)
                                .told("app.rlx.extension.shared.RlxDefaults").builtOn("Morphe")
                                .patches(83),
                        new PatchSet("M3-Redesign", "iAmGodKiller", "iAmGodKiller/M3-Redesign", 0xFF6750A4)
                                .checked("1.0.270", false)
                                .told("app.morphe.extension.music.patches.miniplayer.MusicAddonPreference")
                                .patches("Audio stream info", "M3 Redesign addon", "Playlist song like button",
                                        "Transparent status bar"),
                        new PatchSet("PatchLab", "stivencop-lab", "stivencop-lab/PatchLab", 0xFF0F766E)
                                .checked("0.40.2", false)
                                .told("app.patchlab.music.aidj.DjCore")
                                .patches("AI DJ - Signature Experience", "AI DJ MediaSession bridge",
                                        "Allow screenshots and screen recording", "Change package name",
                                        "Disable analytics and telemetry", "Disable audio ducking pause",
                                        "Disable DRC audio compression",
                                        "Enable audio/video switch and exclusive audio", "GmsCore support",
                                        "Hide ads and promotional UI", "Optimize memory and image cache",
                                        "Optimize network and QUIC", "Optimize startup, CPU, and battery",
                                        "PatchLab Music settings", "Remove background playback restrictions",
                                        "Stability and startup fixes"),
                        new PatchSet("Origin Island Patches", "JacksonJones2003", "JacksonJones2003/origin-island-patches", 0xFF3D5A80)
                                .checked("1.15.1", false).madeFor("9.40.51")
                                .told("app.originisland.extension.WideCommentsPatch")
                                .patches("Jovi voice requests", "Lyrics in player", "Origin Island music card",
                                        "Pause on fold"),
                        new PatchSet("OrangeTree Patches", "OrangeTree-Dev", "OrangeTree-Dev/Morphe-Patches", 0xFFE8850C)
                                .checked("2.26.12.31.0549", false)
                                .told("app.orangetree.ytmaitag.extension.AiTagPatch")
                                .patches("YouTube Music AI Tagger"),
                        new PatchSet("Zevro Patches", "ZevroGD", "ZevroGD/ZevroPatches", 0xFF9B3FBF)
                                .checked("1.5.6-dev.10", false)
                                .told("app.zevro.extension.Spectrogram")
                                .patches("Spectrogram (experimental)"),
                        // Its last release for Morphe: newer ones are made for another manager.
                        new PatchSet("anddea", "anddea", "anddea/revanced-patches", 0xFF00897B)
                                .checked("4.4.0-dev.9", false).madeFor("9.35.54, 9.40.51")
                                .told("app.morphe.extension.music.patches.utils.PatchStatus")
                                .patches(47));
            case "instagram":
                return Arrays.asList(
                        new PatchSet("HushGram", "SysAdminDoc", "SysAdminDoc/HushGram", 0xFFFF7A00)
                                .checked(null, true)
                                .told("app.hushgram.extension.instagram.settings.Settings")
                                .patches(217),
                        new PatchSet("Piko", "crimera", "crimera/piko", 0xFF12A57A)
                                .checked(null, true)
                                .told("app.morphe.extension.instagram.settings.Settings")
                                .patches(73),
                        new PatchSet("RLX Patches", "RAMiK4", "RAMiK4/rlx-patches", 0xFFD6455D)
                                .checked(null, false)
                                .told("app.rlx.extension.instagram.RlxDefaults").builtOn("Piko")
                                .apart("458")
                                .patches(77),
                        new PatchSet("Ahmed Yarub's Patches", "ahmedyarub", "ahmedyarub/morphe-patches", 0xFF7A5AF8)
                                .checked("1.42.0", false)
                                .told("app.ahmedyarub.extension.instagram.AutoNotInterested")
                                .patches("Auto not interested", "Bypass signature check", "Disable analytics",
                                        "Disable screenshot detection", "Download media", "Download voice message",
                                        "Filter stories", "Hide ads", "Hide Instants", "Hide Reels cards",
                                        "Hide suggested content", "Hide Threads profile button",
                                        "Improve image viewing", "Keep signed in across reinstalls",
                                        "Make ephemeral media permanent", "Open links externally",
                                        "Reels interested buttons", "Reorder menu options", "Sanitize share links",
                                        "Save deleted messages", "Story replies with floating keyboard"),
                        new PatchSet("M3-Redesign", "iAmGodKiller", "iAmGodKiller/M3-Redesign", 0xFF6750A4)
                                .checked("1.0.270", false)
                                .told("app.morphe.extension.instagram.patches.layout.InstagramLayoutCoordinator")
                                .patches("Move Reels handle to top", "Replace profile photo with icon"),
                        new PatchSet("Save Instants", "AAK1767", "AAK1767/SaveInstants", 0xFF2AA198)
                                .checked("1.4.0", false)
                                .told("app.saveinstants.extension.Settings")
                                .patches("Save Instants"),
                        new PatchSet("Pakon Patches", "Pa-kon", "Pa-kon/morphe-screenshot-patches", 0xFF845EC2)
                                .checked("1.0.10", false)
                                .told("app.patches.extension.instagram.SharedPostsPatch")
                                .patches("Remember position in shared posts", "Swipe between shared posts"),
                        // Its one patch that takes these versions is Archive current story.
                        new PatchSet("Wagg13Patch", "WaggBR", "WaggBR/Wagg13Patch_Morphe", 0xFFE0457B)
                                .checked(null, false)
                                .told("app.morphe.extension.wagg13.stories.StoryAvatarMenu")
                                .apart("439, 452, 457")
                                .patches("Archive current story", "Save Instants to gallery", "Story like history",
                                        "Story mention indicator", "Watch history"));
            case "pinterest":
                return Arrays.asList(
                        new PatchSet("HushPinterest", "SysAdminDoc", "SysAdminDoc/HushPinterest", 0xFFC8232C)
                                .checked("0.0.17", false)
                                .told("app.hushpinterest.extension.shared.settings.BaseSettings")
                                .patches(59),
                        new PatchSet("browzomje Patches", "browzomje", "browzomje/browzomje-patches", 0xFF3C7DD9)
                                .checked("1.24.0", false)
                                .told("app.browzomje.extension.pinterest.AdDetector")
                                .patches("Account lock", "Choose startup tab", "Copy direct link", "Disable ads",
                                        "Disable AppsFlyer tracking", "Disable email confirmation dialog",
                                        "Disable Google Engage", "Disable Google Engage worker",
                                        "Disable third-party trackers", "Download board",
                                        "Download images in highest available quality",
                                        "Download pin from long press", "Download video", "Filter pin menu actions",
                                        "GmsCore support for Pinterest", "Hide ad views", "Hide comments",
                                        "Hide Create nav button", "Hide greeting header buttons",
                                        "Hide Notifications nav button", "Hide repeat Save in saved pin menus",
                                        "Hide save for later tooltip", "Hide screenshot share menu",
                                        "Hide search history", "Hide Search nav button", "Keep Home feed", "Liquid glass navigation",
                                        "Morphe runtime names", "Morphe settings entry",
                                        "Morphe settings screen (label)", "Morphe settings screen (manifest)",
                                        "Neutralize advertising ID", "Open links in the default browser",
                                        "Quick save to profile", "Repair Firebase registration",
                                        "Sanitize copied links", "Sanitize shared links", "Set pin as wallpaper",
                                        "Show Create in the bottom bar", "Show image download button",
                                        "Show Messages in the bottom bar", "Show pin image information",
                                        "Use the system share sheet"),
                        new PatchSet("Wagg13Patch", "WaggBR", "WaggBR/Wagg13Patch_Morphe", 0xFFE0457B)
                                .checked("1.4.1", false)
                                .told("app.morphe.extension.pinterest.GlassNavBar")
                                .patches("Block usage tracking", "Delete button in pin menu", "Glass navigation bar",
                                        "Remove promoted pins"));
            default:
                return Collections.emptyList();
        }
    }

    /** The set {@code name} of {@code app}, or null. */
    public static PatchSet of(String app, String name) {
        for (PatchSet one : of(app)) if (one.name.equals(name)) return one;
        return null;
    }

    /** Whether the set {@code name} is in this app. False as well where nothing in an app tells. */
    public static boolean installed(String app, String name) {
        PatchSet one = of(app, name);
        return one != null && one.installed();
    }
}
