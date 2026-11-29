package boolgasoft.driss.core.layout

import boolgasoft.funcboard.KeyDef
import boolgasoft.funcboard.KeyboardDef
import boolgasoft.funcboard.LayoutCatalog
import boolgasoft.funcboard.Letters
import kotlin.jvm.JvmField
import kotlin.jvm.Synchronized

/**
 * How much of a layout the server can type, given the characters it declares: to warn
 * when the chosen layout is hardly typable on that PC, and to suggest a better one.
 *
 * Only LETTERS decide: digits and punctuation exist on almost every PC and would make
 * any layout look typable.
 *
 * The suggestion: the first of "my layouts" typable enough (SUGGEST_FROM) -- back
 * to latin, the usual layout. Else the catalog, where the suggestion is NOT the highest
 * share: a share favours the poorest layouts. On a French Windows PC, AZERTY reaches only
 * ~86 % of its letters (Shift on é gives É, which Windows AZERTY cannot type), while a plain
 * QWERTY reaches 100 % with a-z alone — the first test suggested Afrikaans. Hence, among the
 * layouts typable enough: the most letters on the same keys as the PC (the geometry, from
 * the keys of protocol 6: AZERTY and QWERTY, or two Arabic layouts, told apart), then the
 * most letters typable IN NUMBER, then the most characters, the phone's language last.
 */
object LayoutCoverage {

    /** Below this share of its letters, the layout is reported as not typable. */
    const val WARN_BELOW = 0.25f

    /** From this share of its letters, a layout may be suggested. */
    const val SUGGEST_FROM = 0.75f

    /** Loads a layout by its id, with no setting. */
    fun interface Loader {
        suspend fun load(id: String): KeyboardDef
    }

    class Result internal constructor(
        /** File name of the layout: "layout-azerty-fr". */
        @JvmField val id: String,
        @JvmField val label: String?,
        /** Share of its letters the server can type, 0 to 1. */
        @JvmField val letters: Float,
        /** Share of all its characters the server can type, 0 to 1. */
        @JvmField val all: Float,
        /** Number of its letters, then of all its characters, the server can type. */
        internal val typableLetters: Int,
        internal val typableAll: Int,
    ) {
        /** Number of its letters on the same key as on the PC. */
        internal var sameKeys = 0

        /** True when it comes from "my layouts": the automatic switch may take it. */
        @JvmField
        var mine = false

        /** Ranking of the catalog's candidates, the phone's language set apart (see the class). */
        internal fun isBetterThan(other: Result?): Boolean {
            if (other == null) {
                return true
            }
            if (sameKeys != other.sameKeys) {
                return sameKeys > other.sameKeys
            }
            if (typableLetters != other.typableLetters) {
                return typableLetters > other.typableLetters
            }
            return typableAll > other.typableAll
        }
    }

    /**
     * The evdev keys of the three letter rows of a phone layout, from the left: the top row
     * of a PC keyboard starts at Q (16), the middle one at A (30), the bottom one at Z (44).
     */
    private val ROW_FIRST_KEYS = intArrayOf(16, 30, 44)

    /** Letters of each layout on its letter rows, with the PC key at their place: {code points, keys}. */
    private val sPlaces = Cache()

    /** Characters of each layout, read once: {letters, all}. */
    private val sCharacters = Cache()

    /** No lock around the reading: two readers at once find the same thing. */
    private class Cache {
        private val mValues = HashMap<String, Array<IntArray>>()

        @Synchronized
        operator fun get(id: String): Array<IntArray>? = mValues[id]

        @Synchronized
        operator fun set(id: String, value: Array<IntArray>) {
            mValues[id] = value
        }
    }

    suspend fun of(loader: Loader, id: String, label: String?, available: Set<Int>): Result {
        val lChars = charactersOf(loader, id)
        val lLetters = countTypable(lChars[0], available)
        val lAll = countTypable(lChars[1], available)
        return Result(id, label, share(lLetters, lChars[0].size), share(lAll, lChars[1].size),
            lLetters, lAll)
    }

    /**
     * The layout to suggest, or null if none is typable enough (then the user is told to
     * install a layout on the PC): the first of my layouts reaching SUGGEST_FROM, else the
     * best of the catalog (see the class). [keys]: the PC key of each character, maybe empty.
     *
     * @param phoneLayout the layout of the phone's language (LayoutCatalog.resolveSystem)
     */
    suspend fun best(catalog: List<LayoutCatalog.Entry>, loader: Loader, phoneLayout: String,
                     available: Set<Int>, keys: Map<Int, Int>, mine: List<String>): Result? {
        val lLabels = HashMap<String, String?>()
        for (lEntry in catalog) {
            lLabels[lEntry.id] = lEntry.label
        }
        for (lId in mine) {
            if (!lLabels.containsKey(lId)) {
                continue   // no longer in the catalog
            }
            val lResult = of(loader, lId, lLabels[lId], available)
            if (lResult.letters >= SUGGEST_FROM) {
                lResult.mine = true
                return lResult
            }
        }

        val lBest = ArrayList<Result>()
        for (lEntry in catalog) {
            val lResult = of(loader, lEntry.id, lEntry.label, available)
            if (lResult.letters < SUGGEST_FROM) {
                continue
            }
            lResult.sameKeys = sameKeys(loader, lEntry.id, keys)
            if (lBest.isEmpty() || lResult.isBetterThan(lBest[0])) {
                lBest.clear()
                lBest.add(lResult)
            } else if (!lBest[0].isBetterThan(lResult)) {
                lBest.add(lResult)   // a tie
            }
        }
        // the phone's language only breaks a tie
        for (lResult in lBest) {
            if (lResult.id == phoneLayout) {
                return lResult
            }
        }
        return lBest.firstOrNull()
    }

    /** How many letters of a layout are on the same key as on the PC. */
    private suspend fun sameKeys(loader: Loader, id: String, keys: Map<Int, Int>): Int {
        if (keys.isEmpty()) {
            return 0
        }
        val lPlaces = placesOf(loader, id)
        var lCount = 0
        for (lIdx in lPlaces[0].indices) {
            val lKey = keys[lPlaces[0][lIdx]]
            if (lKey != null && lKey == lPlaces[1][lIdx]) {
                lCount++
            }
        }
        return lCount
    }

    /**
     * The letters of the letter rows -- the first three rows with at least five letters --
     * and the PC key at their place, counted from the left, special keys (Shift) apart.
     */
    internal suspend fun placesOf(loader: Loader, id: String): Array<IntArray> {
        sPlaces[id]?.let { return it }
        val lDef = loader.load(id)
        val lCodePoints = ArrayList<Int>()
        val lKeys = ArrayList<Int>()
        var lRow = 0
        for (lKeysOfRow in lDef.rows) {
            if (lRow >= ROW_FIRST_KEYS.size) {
                break
            }
            val lCharacters = lKeysOfRow.filter { !it.isSpecial }
            val lLetters = lCharacters.count {
                val lChars = it.codePoints()
                lChars.isNotEmpty() && Letters.isLetter(lChars[0])
            }
            if (lLetters < 5) {
                continue
            }
            for (lCol in lCharacters.indices) {
                val lChars = lCharacters[lCol].codePoints()
                if (lChars.size == 1 && Letters.isLetter(lChars[0])) {
                    lCodePoints.add(lChars[0])
                    lKeys.add(ROW_FIRST_KEYS[lRow] + lCol)
                }
            }
            lRow++
        }
        val lResult = arrayOf(lCodePoints.toIntArray(), lKeys.toIntArray())
        sPlaces[id] = lResult
        return lResult
    }

    private fun countTypable(chars: IntArray, available: Set<Int>): Int = chars.count { available.contains(it) }

    private fun share(count: Int, total: Int): Float = if (total == 0) 1f else count.toFloat() / total

    /**
     * The characters of the keys of a layout, as typed and with Shift. Variants of the
     * long press are left out: rare characters there would lower every layout alike.
     */
    internal suspend fun charactersOf(loader: Loader, id: String): Array<IntArray> {
        sCharacters[id]?.let { return it }

        val lDef = loader.load(id)
        val lLetters = LinkedHashSet<Int>()
        val lAll = LinkedHashSet<Int>()
        for (lRow in lDef.rows) {
            for (lKey in lRow) {
                if (lKey.isSpecial) {
                    continue
                }
                addCharacters(lKey, lLetters, lAll)
                addCharacters(lKey.withShift(lDef.shiftCase()), lLetters, lAll)
            }
        }

        val lResult = arrayOf(lLetters.toIntArray(), lAll.toIntArray())
        sCharacters[id] = lResult
        return lResult
    }

    private fun addCharacters(key: KeyDef, letters: MutableSet<Int>, all: MutableSet<Int>) {
        for (lCodePoint in key.codePoints()) {
            all.add(lCodePoint)
            if (Letters.isLetter(lCodePoint)) {
                letters.add(lCodePoint)
            }
        }
    }
}
