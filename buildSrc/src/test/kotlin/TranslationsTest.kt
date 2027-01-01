import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URLClassLoader
import java.nio.file.Files
import javax.tools.ToolProvider

class TranslationsTest {
    @Test
    fun placeholdersMayMoveButNotChange() {
        assertEquals(placeholders("%1\$s of %2\$s"), placeholders("%2\$s içinde %1\$s"))
        assertEquals(placeholders("%s%% size"), placeholders("%%%s boyut"))
        assertFalse(placeholders("%s more") == placeholders("daha fazla"))
        // A percent sign before a number is a word, not a placeholder.
        assertEquals(emptyList<String>(), placeholders("%0 onu gizler, %86'dadır"))
    }

    @Test
    fun emptyAndBrokenTranslationsAreLeftOut() {
        val dir = Files.createTempDirectory("i18n").toFile()
        File(dir, "languages.json").writeText("""{"tr": "Türkçe"}""")
        File(dir, "tr.json").writeText("""{"Off": "Kapalı", "On": "", "%s more": "daha fazla", "Line\nbreak": "Satır\nsonu"}""")
        val warnings = mutableListOf<String>()
        val lang = readLanguages(dir) { warnings += it }.single()
        assertEquals("tr", lang.code)
        assertEquals("Türkçe", lang.name)
        assertEquals(mapOf("Off" to "Kapalı", "Line\nbreak" to "Satır\nsonu"), lang.table)
        assertEquals(1, warnings.size)
        dir.deleteRecursively()
    }

    @Test
    fun onlyTheAppsOwnTextsAreUsed() {
        val code = """a("Off"); b("One long " +
            "text"); c("Say \"hi\""); d("Caf\u00e9");"""
        val keys = listOf("Off", "One long text", "Say \"hi\"", "Café", "Another app's")
        assertEquals(keys.dropLast(1).toSet(), usedIn(code, keys))
    }

    @Test
    fun everyTextComesBackAsItWas() {
        val awkward = mapOf(
            "A \"quote\" and a \\ back" to "Bir\n\"alıntı\" \\u000a\t\r",
            "Emoji" to "👍🏽 🇹🇷 👨‍👩‍👧",
            "Right to left" to "إعدادات %s \u2068x\u2069",
            "Zero" to "a\u0000b\u007f\u0085\u2028",
            // Past what one string literal could hold.
            "Long" to "ş".repeat(40_000) + (0 until 30_000).joinToString("") { (it * 7919 % 50_000).toString(36) },
            "Only here" to "x",
        )
        val other = mapOf("Emoji" to "🙂", "Its own" to "y")
        val languages = listOf(Language("tr", "Türkçe", awkward), Language("ar", "العربية", other))
        assertEquals(mapOf("tr" to awkward, "ar" to other), unpacked(languages))
    }

    @Test
    fun everyAppsTablesMatchTheLanguageFiles() {
        val root = File("..")
        val all = readLanguages(File(root, "i18n"))
        assertTrue(all.size >= 34)
        val apps = File(root, "extensions").listFiles()!!.filter { File(it, "build.gradle.kts").isFile && it.name != "shared" }
        assertEquals(6, apps.size)
        for (app in apps) {
            // The same folders the app's build hands to the task.
            val folders = Regex("""code\.from\((.*)\)""").find(File(app, "build.gradle.kts").readText())!!.groupValues[1]
            val code = Regex(""""([^"]+)"""").findAll(folders)
                .flatMap { File(app, it.groupValues[1]).walk() }.filter { it.name.endsWith(".java") }
                .joinToString("\n") { it.readText() }
            val used = usedIn(code, all.flatMapTo(LinkedHashSet()) { it.table.keys })
            val languages = all.map { lang -> Language(lang.code, lang.name, lang.table.filterKeys { it in used }) }
            assertEquals(app.name, languages.associate { it.code to it.table }, unpacked(languages))
        }
    }

    @Test
    fun theSameTextsGiveTheSameSource() {
        val languages = readLanguages(File("..", "i18n"))
        assertEquals(trDataSource(languages), trDataSource(languages))
    }

    @Test
    fun damagedTextsLeaveTheMenuInEnglish() {
        val source = trDataSource(listOf(Language("tr", "Türkçe", mapOf("Off" to "Kapalı"))))
        val damaged = source.replaceFirst(Regex("""unpack\(\d+"""), "unpack(9999")
        assertEquals(0, chunks(compile(damaged), "tr").size)
        assertEquals(0, chunks(compile(source), "de").size)
    }

    /** Compiles TrData and reads each language back the way Tr does. */
    private fun unpacked(languages: List<Language>): Map<String, Map<String, String>> {
        val data = compile(trDataSource(languages))
        return languages.associate { lang ->
            val fields = chunks(data, lang.code).joinToString("").split('\u0001')
            lang.code to fields.dropLast(1).chunked(2).associate { it[0] to it[1] }
        }
    }

    private fun compile(source: String): Class<*> {
        val dir = Files.createTempDirectory("trdata").toFile()
        val file = File(dir, "TrData.java").apply { writeText(source) }
        val errors = ByteArrayOutputStream()
        val compiler = ToolProvider.getSystemJavaCompiler()
        assertEquals(errors.toString(), 0, compiler.run(null, null, errors, "-encoding", "utf-8", "-d", dir.path, file.path))
        val loader = URLClassLoader(arrayOf(dir.toURI().toURL()), null)
        return loader.loadClass("app.southstar21.extension.shared.settings.TrData")
    }

    @Suppress("UNCHECKED_CAST")
    private fun chunks(data: Class<*>, code: String): Array<String> = data.getDeclaredMethod("chunks", String::class.java).apply { isAccessible = true }.invoke(null, code) as Array<String>
}
