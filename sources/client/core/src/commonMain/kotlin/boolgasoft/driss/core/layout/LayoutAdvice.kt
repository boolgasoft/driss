package boolgasoft.driss.core.layout

import boolgasoft.funcboard.LayoutCatalog
import kotlin.jvm.JvmField
import kotlin.jvm.JvmStatic

/**
 * "Follow the remote computer", out of the activity: when less than a quarter of
 * the letters of the layout are typable -- the remote computer changed input language, not
 * only AZERTY / QWERTY -- what to tell or do. With "follow the remote computer", one of my
 * layouts is taken without asking; one from the catalog is still only suggested.
 *
 * Three stages, so that the host keeps its threads: [precheck] at once, [coverage] off the
 * UI thread (it reads every layout), [decide] back on it.
 */
object LayoutAdvice {

    /** What to show or do. */
    sealed class Advice {
        /** No banner. */
        object Hidden : Advice()

        /** The server has no keyboard map: it could not compute one for its active layout. */
        object NoMap : Advice()

        /** Switch to this one of my layouts, without asking. */
        class Switch internal constructor(@JvmField val id: String) : Advice()

        /** The current layout is hardly typable: suggest [best]. */
        class Suggest internal constructor(
            @JvmField val current: LayoutCoverage.Result,
            @JvmField val best: LayoutCoverage.Result,
        ) : Advice()

        /** The current layout is hardly typable, and nothing better to suggest. */
        class Unsupported internal constructor(@JvmField val current: LayoutCoverage.Result) : Advice()
    }

    /** The current layout and the one to suggest (null if none), as [coverage] finds them. */
    class Coverage internal constructor(
        @JvmField val current: LayoutCoverage.Result,
        @JvmField val best: LayoutCoverage.Result?,
    )

    /**
     * What is known without reading the layouts, or null when [coverage] must be computed.
     *
     * @param charset what the server can type, null when unknown
     * @param layoutId the layout shown, null if none yet
     * @param bannerClosed the user closed the banner for this list of characters
     */
    @JvmStatic
    fun precheck(charset: Set<Int>?, layoutId: String?, bannerClosed: Boolean): Advice? {
        if (charset == null || layoutId == null || bannerClosed) {
            return Advice.Hidden
        }
        // No character at all: the server has no keyboard map -- not a layout it cannot
        // type: say so.
        if (charset.isEmpty()) {
            return Advice.NoMap
        }
        return null
    }

    /**
     * How much of the current layout the server types, and the best layout to suggest when
     * it is under LayoutCoverage.WARN_BELOW. Reads every layout: off the UI thread.
     *
     * @param phoneLayout the layout of the device's language, asked only to look for a
     *                    better layout (it only breaks a tie)
     */
    suspend fun coverage(catalog: List<LayoutCatalog.Entry>, loader: LayoutCoverage.Loader,
                         phoneLayout: () -> String, layoutId: String, charset: Set<Int>,
                         keys: Map<Int, Int>, mine: List<String>): Coverage {
        var lLabel: String? = layoutId
        for (lEntry in catalog) {
            if (lEntry.id == layoutId) {
                lLabel = lEntry.label
            }
        }
        val lCurrent = LayoutCoverage.of(loader, layoutId, lLabel, charset)
        val lBest = if (lCurrent.letters < LayoutCoverage.WARN_BELOW)
            LayoutCoverage.best(catalog, loader, phoneLayout(), charset, keys, mine) else null
        return Coverage(lCurrent, lBest)
    }

    /**
     * What to show or do, once [coverage] is known.
     *
     * @param autoSwitch the "follow the remote computer" setting
     * @param bannerClosed read again now: the user may have closed the banner meanwhile
     */
    @JvmStatic
    fun decide(coverage: Coverage, autoSwitch: Boolean, bannerClosed: Boolean): Advice {
        val lCurrent = coverage.current
        val lBest = coverage.best
        if (autoSwitch && lBest != null && lBest.mine && lBest.id != lCurrent.id) {
            return Advice.Switch(lBest.id)
        }
        if (lCurrent.letters >= LayoutCoverage.WARN_BELOW || bannerClosed) {
            return Advice.Hidden
        }
        if (lBest != null && lBest.id != lCurrent.id) {
            return Advice.Suggest(lCurrent, lBest)
        }
        return Advice.Unsupported(lCurrent)
    }
}
