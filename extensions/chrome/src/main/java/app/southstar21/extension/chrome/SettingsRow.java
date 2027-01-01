package app.southstar21.extension.chrome;

import android.app.Activity;
import android.content.res.Configuration;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import app.southstar21.extension.chrome.bar.ChromeApp;
import app.southstar21.extension.shared.bar.BarMenu;
import app.southstar21.extension.shared.bar.BarSettings;
import app.southstar21.extension.shared.menu.PatchesMenu;
import app.southstar21.extension.shared.settings.PatchesEntry;
import app.southstar21.extension.shared.settings.Tr;

/** The menu's entry on Chrome's own Settings page, over its list. */
final class SettingsRow {
    private static final String TAG = "southstar21_settings_row";
    private static final int BLUE = 0xFF1A73E8;

    private SettingsRow() {
    }

    static void add(View page) {
        Activity activity = Res.activity(page.getContext());
        if (activity == null || page.findViewWithTag(TAG) != null) return;
        View list = Res.find(page, "recycler_view");
        if (list == null || !(list.getParent() instanceof FrameLayout)) {
            Log.w(ChromeHooks.TAG, "No place for the row on this Settings page");
            return;
        }
        // The list's own frame, or the list with the entry over it: nothing of Chrome's looks for the list there.
        FrameLayout frame = (FrameLayout) list.getParent();
        ViewGroup.LayoutParams place = list.getLayoutParams();
        int at = frame.indexOfChild(list);
        LinearLayout column = new LinearLayout(activity);
        column.setOrientation(LinearLayout.VERTICAL);
        frame.removeViewAt(at);
        column.addView(entry(activity), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        column.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        frame.addView(column, at, place);
    }

    private static View entry(Activity activity) {
        boolean dark = (activity.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        PatchesEntry entry = new PatchesEntry(activity);
        entry.setTag(TAG);
        entry.setColors(BLUE, dark ? 0xFF1F1F1F : 0xFFFFFFFF, dark);
        entry.setLine(() -> Tr.t("Navigation bar") + ": "
                + Tr.t(BarSettings.ON.get() ? BarMenu.STYLES[BarMenu.style()] : "Off"));
        entry.setOnClickListener(v -> PatchesMenu.open(activity, ChromeApp.MENU, v));
        return entry;
    }
}
