package app.southstar21.patches.instagram.misc.packagename

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ManifestNamesTest {
    private val authorities = setOf("$INSTAGRAM.fileprovider", "$INSTAGRAM.contacts", "$INSTAGRAM.media", "$INSTAGRAM.notes")
    private val names = ManifestNames(authorities, setOf("$INSTAGRAM.permission.PUSH"))

    @Test
    fun anUntouchedInstagramHasNotMoved() {
        assertNull(names.movedElsewhere(authorities + setOf("", INSTAGRAM, "content://$INSTAGRAM.media/x", "Some text")))
    }

    @Test
    fun twoNamesCouldBeAnotherApps() {
        assertNull(names.movedElsewhere(authorities.take(2).map { "com.other.app.$it" }.toSet()))
    }

    @Test
    fun threeSayWhereAnotherPatchMovedIt() {
        val hush = authorities.take(3).map { "com.instagram.android.hush.$it" }.toSet()
        assertEquals("com.instagram.android.hush", names.movedElsewhere(hush))
        val piko = authorities.take(3).map { "com.instagram.android.piko_$it" }.toSet()
        assertEquals("com.instagram.android.piko", names.movedElsewhere(piko + authorities))
    }

    @Test
    fun onlyTheAppsOwnNamesMove() {
        val to = "com.instagram.android.second"
        assertEquals("$to.media", names.moved("$INSTAGRAM.media", to))
        assertEquals("content://$to.media/a/b", names.moved("content://$INSTAGRAM.media/a/b", to))
        assertEquals("$to.permission.PUSH", names.moved("$INSTAGRAM.permission.PUSH", to))
        assertNull(names.moved(INSTAGRAM, to))
        assertNull(names.moved("content://com.other.app/x", to))
    }

    @Test
    fun aPackageNameHasToBeOneAndNotInstagrams() {
        assertTrue(isPackageName("com.instagram.android.second"))
        for (bad in listOf(null, "", "second", INSTAGRAM, "com.1a", "com..a", "a." + "b".repeat(100))) assertFalse("$bad", isPackageName(bad))
    }
}
