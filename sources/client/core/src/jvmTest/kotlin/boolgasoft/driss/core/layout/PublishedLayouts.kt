package boolgasoft.driss.core.layout

/**
 * The layout files Funcboard publishes (its funcboard-layouts jar, on the tests' class path):
 * the tests check DRISS's logic against the layouts the app really ships.
 */
internal object PublishedLayouts {

    /** A file of the layouts folder: "layouts-index.json", "<id>.json". */
    fun read(name: String): String {
        val lStream = PublishedLayouts::class.java.getResourceAsStream("/layouts/$name")
            ?: throw IllegalStateException("layout file not found on the class path: $name")
        return lStream.use { it.readBytes().toString(Charsets.UTF_8) }
    }
}
