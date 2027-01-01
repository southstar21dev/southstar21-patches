package app.southstar21.extension.youtubemusic.liquidglass;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.SharedPreferences;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import app.southstar21.extension.shared.bar.BarApp;
import app.southstar21.extension.shared.bar.BarKit;
import app.southstar21.extension.shared.bar.BarMenu;
import app.southstar21.extension.shared.bar.BarSettings;
import app.southstar21.extension.shared.bar.GarageSource;
import app.southstar21.extension.shared.bar.LookCode;
import app.southstar21.extension.youtubemusic.settings.Settings;
import app.southstar21.extension.youtubemusic.settings.TestPreferences;

/** The bar's three styles: whose an existing install has, and that none of them touches another's look. */
public class BarStylesTest {
    /** The kit's own file, beside the app's. */
    private SharedPreferences kit;

    @Before
    public void setUp() throws Exception {
        kit = TestPreferences.load(new HashMap<>());
        load(new HashMap<>());
    }

    private void load(Map<String, Object> stored) throws Exception {
        TestPreferences prefs = TestPreferences.load(stored);
        NavbarStyle.reload();
        Method app = GlassGarage.class.getDeclaredMethod("app");
        app.setAccessible(true);
        Method use = BarKit.class.getDeclaredMethod("use", BarApp.class, SharedPreferences.class, SharedPreferences.class);
        use.setAccessible(true);
        use.invoke(null, app.invoke(null), kit, prefs);
    }

    @After
    public void tearDown() {
        TestPreferences.unload();
        NavbarStyle.reload();
    }

    @Test
    public void anInstallFromBeforeTheChoiceKeepsItsGlass() throws Exception {
        Map<String, Object> stored = new HashMap<>();
        stored.put("liquid_glass_lightweight", false);
        stored.put("glass_look_edge_only", 1);
        stored.put("glass_look_height", 72);
        stored.put("glass_look_ring", GlassLook.RING_WHITE);
        load(stored);
        assertEquals(BarMenu.GLASS, BarStyles.style());
        assertTrue(BarStyles.glass());
        assertNull(NavbarStyle.flat());
        NavbarStyle style = NavbarStyle.get();
        assertEquals(72, style.heightDp);
        assertTrue(style.edgeOnly);
        assertEquals(GlassLook.RING_WHITE, style.ring);
        assertFalse(style.lightweight());
        assertTrue(NavbarStyle.jelly());
    }

    @Test
    public void everyStyleCanBePickedFromEveryOther() {
        for (int from = 0; from < BarMenu.STYLES.length; from++) {
            for (int to = 0; to < BarMenu.STYLES.length; to++) {
                BarStyles.pick(from);
                assertEquals(from, BarStyles.style());
                BarStyles.pick(to);
                assertEquals(to, BarStyles.style());
                assertEquals(to == BarMenu.GLASS, BarStyles.glass());
            }
        }
    }

    /** What Morphe Patches' export carries of the kit's file: the choice and both looks, as the type they're stored as. */
    @Test
    public void everythingInTheKitsFileIsExported() {
        BarStyles.pick(BarMenu.EXPRESSIVE);
        for (int style : new int[]{BarMenu.SOLID, BarMenu.EXPRESSIVE}) {
            GarageSource garage = BarMenu.garage(style);
            Map<String, Integer> look = garage.stored();
            // Only what isn't the default is stored.
            look.replaceAll((key, value) -> value == 0 ? 1 : value - 1);
            garage.store(look);
        }
        Map<String, Class<?>> types = BarSettings.types();
        assertTrue(kit.getAll().size() > 20);
        for (Map.Entry<String, ?> stored : kit.getAll().entrySet()) {
            assertEquals(stored.getKey(), stored.getValue().getClass(), types.get(stored.getKey()));
        }
    }

    @Test
    public void theGlassLookSurvivesAnotherStyle() {
        Map<String, Integer> look = GlassLook.stored();
        look.put(GlassLook.HEIGHT, 70);
        look.put(GlassLook.EDGE_ONLY, 1);
        GlassLook.store(look);
        BarStyles.pick(BarMenu.EXPRESSIVE);
        BarStyles.restore(BarMenu.EXPRESSIVE, Collections.singletonMap("expressive_bar", 3));
        BarStyles.restore(BarMenu.EXPRESSIVE, Collections.emptyMap());
        BarStyles.pick(BarMenu.GLASS);
        assertEquals(look, GlassLook.stored());
        assertFalse(Settings.preferences().contains("expressive_bar"));
        assertFalse(Settings.preferences().contains("liquid_glass_solid"));
    }

    @Test
    public void aLookIsOneValueForResetAndUndo() {
        assertEquals(Collections.emptyMap(), BarStyles.look(BarMenu.EXPRESSIVE));
        Map<String, Integer> mine = new HashMap<>();
        mine.put("expressive_bar", 2);
        mine.put("expressive_corners", 45);
        BarStyles.restore(BarMenu.EXPRESSIVE, mine);
        assertEquals(mine, BarStyles.look(BarMenu.EXPRESSIVE));
        BarStyles.restore(BarMenu.EXPRESSIVE, Collections.emptyMap());
        assertEquals(Collections.emptyMap(), BarStyles.look(BarMenu.EXPRESSIVE));
        BarStyles.restore(BarMenu.EXPRESSIVE, mine);
        assertEquals(mine, BarStyles.look(BarMenu.EXPRESSIVE));
        // Whatever the looks are, they pick no style.
        assertEquals(BarMenu.GLASS, BarStyles.style());
    }

    private static String write(LookCode codes, Map<String, Integer> look) throws Exception {
        Method write = LookCode.class.getDeclaredMethod("write", Map.class);
        write.setAccessible(true);
        return (String) write.invoke(codes, look);
    }

    /** What {@code codes} makes of {@code code}, or why it won't take it. */
    private static Object read(LookCode codes, String code) throws Exception {
        Method read = LookCode.class.getDeclaredMethod("read", String.class);
        read.setAccessible(true);
        try {
            return read.invoke(codes, code);
        } catch (InvocationTargetException e) {
            return e.getCause().getMessage();
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    public void codesBelongToTheirGarage() throws Exception {
        GarageSource garage = BarMenu.garage(BarMenu.EXPRESSIVE);
        LookCode glass = GlassGarage.of(null).codes(), expressive = garage.codes();
        String glassCode = write(glass, GlassLook.stored());
        Map<String, Integer> look = new HashMap<>(garage.defaults());
        look.put("expressive_bar", 4);
        String code = write(expressive, look);
        assertTrue(glassCode, glassCode.startsWith("SS21-MG1-"));
        assertTrue(code, code.startsWith("SS21-ME1-"));
        assertEquals((Integer) 4, ((Map<String, Integer>) read(expressive, code)).get("expressive_bar"));
        assertEquals("That code is for the Expressive bars: load it in the Expressive garage.", read(glass, code));
        assertEquals("That code is for the glass bar: load it in the Glass garage.", read(expressive, glassCode));
        assertEquals("That code is for Reddit: it only loads there, not in YouTube Music.",
                read(expressive, code.replace("SS21-ME", "SS21-RE")));
    }

    @Test
    public void theSongBarIsNeverLowerThanItsButtons() {
        assertEquals(56, NavbarStyle.songHeight(1f));
        assertEquals(48, NavbarStyle.songHeight(0.7f));
        assertEquals(67, NavbarStyle.songHeight(1.2f));
    }

    @Test
    public void theSongBarHasRoomForATitleWithoutLeavingTheScreen() {
        assertEquals(28, NavbarStyle.songPast(287, 411, 1f));
        assertEquals(0, NavbarStyle.songPast(387, 411, 1f));
        // A small phone's: 12 dp from its sides.
        assertEquals(24, NavbarStyle.songPast(248, 320, 1f));
        assertEquals(0, NavbarStyle.songPast(344, 914, 1f));
    }
}
