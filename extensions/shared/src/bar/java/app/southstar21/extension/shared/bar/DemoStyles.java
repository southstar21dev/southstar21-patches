package app.southstar21.extension.shared.bar;

import java.util.HashMap;
import java.util.Map;

/** The bar as it is set now, but for what an {@link OptionDemo} shows both ways. */
final class DemoStyles implements BarStyle.Source {
    private final Map<String, Integer> off, on;
    private BarStyle whenOff, whenOn;
    private int version;
    boolean isOn;

    /**
     * @param off what is set otherwise with the option off, by key
     * @param on  and with it on, on top of {@code off}
     */
    DemoStyles(Map<String, Integer> off, Map<String, Integer> on) {
        this.off = off;
        this.on = new HashMap<>(off);
        this.on.putAll(on);
        isOn = off.isEmpty();
    }

    @Override
    public BarStyle get() {
        int now = BarStyle.get().version;
        if (whenOff == null || version != now) {
            version = now;
            whenOff = BarStyle.withOverrides(off);
            whenOn = BarStyle.withOverrides(on);
        }
        return isOn ? whenOn : whenOff;
    }
}
