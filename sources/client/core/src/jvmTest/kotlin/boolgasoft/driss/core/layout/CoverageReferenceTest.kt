package boolgasoft.driss.core.layout

import boolgasoft.funcboard.JvmLanguageNames
import boolgasoft.funcboard.KeyboardDef
import boolgasoft.funcboard.KeyboardLoader
import boolgasoft.funcboard.LayoutCatalog
import kotlinx.coroutines.runBlocking
import java.io.File
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The coverage of every layout, and the layout suggested, for a few servers,
 * against what the Java code computed before it moved to Kotlin (client 1.10.6.6):
 * coverage-reference.txt. The text the Kotlin code writes is left in
 * build/coverage-reference.txt.
 */
class CoverageReferenceTest {

    private val mPlain = HashMap<String, KeyboardDef>()
    private val mLoader = LayoutCoverage.Loader { lId ->
        mPlain.getOrPut(lId) {
            KeyboardLoader.parse(PublishedLayouts.read("$lId.json"), lId, emptySet())
        }
    }

    @Test
    fun matchesTheJavaReference() = runBlocking<Unit> {
        val lText = StringBuilder()
        write(lText)
        File("build").mkdirs()
        File("build/coverage-reference.txt").writeText(lText.toString(), Charsets.UTF_8)
        // a clone on Windows (core.autocrlf=true, Git's default there) has the file in CRLF
        val lExpected = javaClass.getResourceAsStream("/coverage-reference.txt")!!
            .readBytes().toString(Charsets.UTF_8).replace("\r\n", "\n")
        assertEquals(lExpected, lText.toString())
    }

    @Suppress("DEPRECATION") // Locale(String): the constructor Android has
    private suspend fun write(out: StringBuilder) {
        val lIndex = PublishedLayouts.read("layouts-index.json")
        val lCatalog = LayoutCatalog.parse(lIndex, JvmLanguageNames(Locale("fr")))
        for (lEntry in lCatalog) {
            val lChars = LayoutCoverage.charactersOf(mLoader, lEntry.id)
            val lPlaces = LayoutCoverage.placesOf(mLoader, lEntry.id)
            out.append("== ${lEntry.id}\nletters ${codePoints(lChars[0])}\nall " +
                    "${codePoints(lChars[1])}\nplaces ${codePoints(lPlaces[0])} " +
                    "${lPlaces[1].contentToString()}\n")
        }
        val lPhone = LayoutCatalog.resolveSystem(lCatalog, "fr", "FR")
        val lServers = listOf("layout-qwerty-en_US", "layout-azerty-fr", "layout-arabic-ar",
            "layout-east_slavic-ru", "layout-dubeolsik-ko", "layout-greek-el")
        val lMines = listOf(listOf(), listOf("layout-azerty-fr"),
            listOf("layout-arabic-ar", "layout-qwerty-en_US"),
            listOf("layout-unknown", "layout-greek-el"))
        for (lServer in lServers) {
            // the server's characters: all those of a layout, at the keys of its letters
            val lAvailable = LayoutCoverage.charactersOf(mLoader, lServer)[1].toHashSet()
            val lPlaces = LayoutCoverage.placesOf(mLoader, lServer)
            val lKeys = HashMap<Int, Int>()
            for (lIdx in lPlaces[0].indices) {
                lKeys[lPlaces[0][lIdx]] = lPlaces[1][lIdx]
            }
            out.append("== server $lServer\n")
            for (lEntry in lCatalog) {
                val lResult = LayoutCoverage.of(mLoader, lEntry.id, lEntry.label, lAvailable)
                out.append("of ${lEntry.id} ${lResult.letters} ${lResult.all} " +
                        "${lResult.typableLetters} ${lResult.typableAll}\n")
            }
            for (lKeyMap in listOf(lKeys, HashMap())) {
                for (lMine in lMines) {
                    val lBest = LayoutCoverage.best(lCatalog, mLoader, lPhone, lAvailable, lKeyMap, lMine)
                    out.append("best keys=${lKeyMap.isNotEmpty()} mine=$lMine -> " +
                            (if (lBest == null) "~" else "${lBest.id} ${q(lBest.label)} " +
                                    "${lBest.letters} ${lBest.all} ${lBest.mine} ${lBest.sameKeys}") + "\n")
                }
            }
        }
    }

    private fun q(text: String?): String = if (text == null) "~"
    else "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\""

    private fun codePoints(codePoints: IntArray): String =
        codePoints.joinToString(",", "[", "]") { Integer.toHexString(it) }
}
