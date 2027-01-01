package app.southstar21.extension.shared.bar;

/** Puts the kit's test preferences in place for the menu's tests, which are in another package. */
public final class MenuPreferences {
    private MenuPreferences() {
    }

    public static void install() {
        TestPreferences.install();
    }

    /** The same, in an app of ours. */
    public static void install(BarApp app) {
        TestPreferences.install(app);
    }

    public static android.content.SharedPreferences empty() {
        return TestPreferences.empty();
    }

    public static void uninstall() {
        TestPreferences.uninstall();
    }

    /** An app without anything of its own, that doesn't offer the setting {@code left}. */
    public static BarApp appWithout(String left) {
        return new TestPreferences.TestApp('R', "Reddit") {
            @Override
            public boolean offers(String settingKey) {
                return !settingKey.equals(left);
            }
        };
    }
}
