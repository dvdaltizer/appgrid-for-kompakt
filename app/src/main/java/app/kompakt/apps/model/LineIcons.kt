package app.kompakt.apps.model

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.PathParser
import app.kompakt.apps.R

/**
 * Line icons: an app's picture drawn as Mudita draws its own, black lines in Mudita's rounded-square outline. They come
 * from Ink Icons (Kompakt Tiles' Pictures.kt and its library, assets/lines.txt here), so the two apps draw the same
 * picture for the same app, and from App Grid's own additions (assets/lines-more.txt: more drawings, and more apps for
 * Ink Icons' ones). Each picture is the tile alone, edge to edge, as [Icons] draws an app's own icon.
 *
 * A picture is named by an id: a drawing of the library or a logo, or one of [OWN], [LETTER] and [DATE].
 */
object LineIcons {
    /** The app's own icon, as it comes. */
    const val OWN = "own"
    /** The app's first letter in Mudita's outline. */
    const val LETTER = "letter"
    /** Today's date on a desk-calendar page ([Icons.date]). */
    const val DATE = "date"

    /** The group of logos drawn for particular apps; it comes last, by name. */
    const val LOGOS = "App logos"

    /** Logos drawn as whole tiles (res/drawable/line_*.xml, Mudita's outline drawn in), with the apps each is for. */
    private class Logo(val id: String, val name: String, val drawing: Int, vararg val pkg: String)
    private val logos = listOf(
        Logo("aurora", "Aurora Store", R.drawable.line_aurora, "com.aurora.store"),
        Logo("beeper", "Beeper", R.drawable.line_beeper, "com.beeper.android"),
        Logo("bible", "Bible", R.drawable.line_bible, "com.sirma.mobile.bible.android"),
        Logo("claude", "Claude", R.drawable.line_claude, "com.anthropic.claude"),
        Logo("grok", "Grok", R.drawable.line_grok, "app.kompakt.grok"),
        Logo("openbubbles", "Messages bubble", R.drawable.line_openbubbles, "com.openbubbles.messaging"),
        Logo("audiobooks", "Open book", R.drawable.line_audiobooks, "de.ph1b.audiobook"),
        Logo("tvremote", "TV Remote", R.drawable.line_tvremote, "app.kompaktremote"),
        Logo("usbank", "U.S. Bank", R.drawable.line_usbank, "com.usbank.mobilebanking"),
        Logo("waze", "Waze", R.drawable.line_waze, "com.waze"),
        Logo("x", "X", R.drawable.line_x, "com.twitter.android"),
    )

    /** One drawing of the library, as lines.txt describes it. */
    private class Drawing(val id: String, val name: String, val group: String, val packages: Set<String>, val words: List<String>, val parts: List<Part>)
    private class Part(val path: Path, val paint: Paint)

    @Volatile private var drawings: List<Drawing>? = null

    private fun library(context: Context): List<Drawing> = drawings ?: synchronized(this) {
        drawings ?: parse(LIBRARY.flatMap { name -> context.assets.open(name).bufferedReader().use { it.readLines() } }).also { drawings = it }
    }

    /** The library's files, in order: Ink Icons', then App Grid's additions. */
    private val LIBRARY = listOf("lines.txt", "lines-more.txt")

    private fun parse(lines: List<String>): List<Drawing> {
        val out = mutableListOf<Drawing>()
        // "also <id> | <packages>": more apps for a drawing, wherever it is in the files.
        val more = HashMap<String, MutableSet<String>>()
        var parts = mutableListOf<Part>()
        for (line in lines) {
            when {
                line.startsWith("also ") -> {
                    val f = line.removePrefix("also ").split("|").map { it.trim() }
                    more.getOrPut(f[0]) { HashSet() } += f.getOrElse(1) { "" }.split(" ").filter { it.isNotEmpty() }
                }
                line.startsWith("icon ") -> {
                    val f = line.removePrefix("icon ").split("|").map { it.trim() }
                    parts = mutableListOf()
                    out += Drawing(f[0], f[1], f[2], f.getOrElse(3) { "" }.split(" ").filter { it.isNotEmpty() }.toSet(),
                        f.getOrElse(4) { "" }.split(" ").filter { it.isNotEmpty() }, parts)
                }
                line.startsWith("s ") -> parts += Part(PathParser.createPathFromPathData(line.substring(2)), pen(2.5f, Paint.Cap.ROUND, Paint.Join.ROUND))
                line.startsWith("S ") -> {
                    val (w, cap, join, d) = line.substring(2).split(" ", limit = 4)
                    parts += Part(PathParser.createPathFromPathData(d), pen(w.toFloat(), Paint.Cap.valueOf(cap.uppercase()), Paint.Join.valueOf(join.uppercase())))
                }
                line.startsWith("f ") || line.startsWith("e ") -> parts += Part(PathParser.createPathFromPathData(line.substring(2)).apply {
                    if (line[0] == 'e') fillType = Path.FillType.EVEN_ODD
                }, ink)
            }
        }
        return if (more.isEmpty()) out else out.map { d ->
            more[d.id]?.let { Drawing(d.id, d.name, d.group, d.packages + it, d.words, d.parts) } ?: d
        }
    }

    private fun pen(width: Float, cap: Paint.Cap, join: Paint.Join) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK; style = Paint.Style.STROKE; strokeWidth = width; strokeCap = cap; strokeJoin = join
    }

    /** The library's groups in the order to show them, each with its drawings; the logos last, by name. */
    fun groups(context: Context): List<Pair<String, List<String>>> {
        val lib = library(context)
        val brands = (lib.filter { it.group == LOGOS }.map { it.id to it.name } + logos.map { it.id to it.name }).sortedBy { it.second.lowercase() }
        return lib.map { it.group }.distinct().filter { it != LOGOS }.map { g -> g to lib.filter { it.group == g }.map { it.id } } +
            (LOGOS to brands.map { it.first })
    }

    /** Whether [id] is a picture this app can draw now (a choice saved by a later version may not be). */
    fun known(context: Context, id: String) = id == OWN || id == LETTER || id == DATE || logos.any { it.id == id } || library(context).any { it.id == id }

    /**
     * The drawings made for [app], best first: a logo drawn for it, any drawing offered for its package (its own logo
     * before one for its kind), then those for words in its name ("Google Calendar" gets the calendar), best word first.
     */
    fun matches(context: Context, app: AppItem): List<String> {
        val lib = library(context)
        val words = words(app.original)
        val byName = lib.mapNotNull { d -> d.words.mapNotNull { strength(it, words) }.minOrNull()?.let { s ->
            // A drawing named as the app is ("Spotify", "Steps") first; then a whole word, a word's start, a word inside.
            val named = d.name.lowercase().let { n -> n == app.original.trim().lowercase() || n in words }
            Triple(d.id, if (named) -1 else s, -d.words.filter { strength(it, words) == s }.maxOf { it.length })
        } }.sortedWith(compareBy({ it.second }, { it.third })).map { it.first }
        return (logos.filter { app.pkg in it.pkg }.map { it.id } +
            lib.sortedBy { it.group != LOGOS }.filter { app.pkg in it.packages }.map { it.id } + byName).distinct()
    }

    /** An app's name as words, lower case, also split where a capital starts a word inside one ("CompactCamera"). */
    private fun words(label: String) = label.replace(Regex("(?<=\\p{Ll})(?=\\p{Lu})"), " ").lowercase()
        .split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }

    /**
     * How well [keyword] fits a name's [words]: 0 a whole word, 1 the start of one, 2 inside one ("book" in "audiobooks").
     * Short keywords have to be more: two letters a whole word ("ai", not the "me" in "Camera"), three a word's start
     * (not the "tor" in "Calculator"). Null if it doesn't fit.
     */
    private fun strength(keyword: String, words: List<String>): Int? = when {
        words.any { it == keyword } -> 0
        keyword.length >= 3 && words.any { it.startsWith(keyword) } -> 1
        keyword.length >= 4 && words.any { it.contains(keyword) } -> 2
        else -> null
    }

    /** The drawing's name in English, for a screen reader. */
    fun name(context: Context, id: String): String =
        logos.firstOrNull { it.id == id }?.name ?: library(context).firstOrNull { it.id == id }?.name ?: id

    fun letter(label: String) = label.trim().firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?"

    // ---- Which picture an app gets with Line icons on ---------------------------------------------------------------

    /**
     * What an app shows with Line icons on, when nobody chose for it: its own icon where that is already a line drawing
     * in Mudita's style, else a drawing made for it, else its own icon if that has no colour and isn't heavy, else its
     * first letter. [own] is its icon as the grid draws it.
     */
    fun automatic(context: Context, app: AppItem, own: Bitmap?): String {
        val look = own?.let(::look)
        if (look != null && look.fits) return OWN
        matches(context, app).firstOrNull()?.let { return it }
        return if (look != null && !look.colour && look.cover < HEAVY) OWN else LETTER
    }

    /** How an icon looks: whether it has colour, how much of it is ink, and whether it has an outline on all four sides. */
    class Look(val colour: Boolean, val cover: Float, val outline: Boolean) {
        /** Already like Mudita's: black lines in a tile's outline. */
        val fits get() = !colour && outline && cover < HEAVY
    }

    /** More ink than this, and an icon is a black block rather than lines (Mudita's own are about a fifth ink). */
    const val HEAVY = 0.45f

    fun look(icon: Bitmap): Look {
        val w = icon.width
        val h = icon.height
        val px = IntArray(w * h).also { icon.getPixels(it, 0, w, 0, 0, w, h) }
        var coloured = 0
        var solid = 0
        var dark = 0
        fun inked(c: Int) = Color.alpha(c) > 128 && luma(c) < 128
        for (c in px) {
            if (Color.alpha(c) <= 128) continue
            solid++
            if (maxOf(Color.red(c), Color.green(c), Color.blue(c)) - minOf(Color.red(c), Color.green(c), Color.blue(c)) > 48) coloured++
            if (luma(c) < 128) dark++
        }
        // An outline: ink across the middle of each side, near the edge.
        val band = maxOf(2, (w * 0.07f).toInt())
        fun side(at: (Int, Int) -> Int): Boolean {
            val from = (w * 0.35f).toInt()
            val to = (w * 0.65f).toInt()
            return (from until to).count { i -> (0 until band).any { d -> inked(at(i, d)) } } >= (to - from) * 0.8f
        }
        val outline = side { i, d -> px[d * w + i] } && side { i, d -> px[(h - 1 - d) * w + i] } &&
            side { i, d -> px[i * w + d] } && side { i, d -> px[i * w + (w - 1 - d)] }
        return Look(colour = solid > 0 && coloured > solid * 0.03f, cover = dark / (w * h).toFloat(), outline = outline)
    }

    private fun luma(c: Int) = (Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) / 1000

    // ---- Drawing ------------------------------------------------------------------------------------------------------

    private val memory = HashMap<Triple<String, String, Int>, Bitmap>()

    /** [id] for an app named [label], [px] square, kept for the next time (the grid's pictures). */
    fun tile(context: Context, id: String, label: String, px: Int): Bitmap {
        val key = Triple(id, if (id == LETTER) letter(label) else "", px)
        synchronized(memory) { memory[key] }?.let { return it }
        val b = draw(context, id, label, px)
        synchronized(memory) { memory[key] = b }
        return b
    }

    /** [id] for an app named [label], [px] square: the tile alone, edge to edge, on white. Not kept ([tile] keeps). */
    fun draw(context: Context, id: String, label: String, px: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        // A white tile behind it, as the launcher puts a tile on white.
        canvas.drawPath(Path(outer).apply { transform(Matrix().apply { setScale(px / 81f, px / 81f) }) }, white)
        val logo = logos.firstOrNull { it.id == id }
        if (logo != null) {
            // Drawn in the 108 icon layer, whose 18.4 to 89.6 is the tile.
            val layer = px * 108f / 71.2f
            canvas.translate(-layer * 18.4f / 108f, -layer * 18.4f / 108f)
            context.getDrawable(logo.drawing)?.apply { setBounds(0, 0, layer.toInt(), layer.toInt()); draw(canvas) }
            return bitmap
        }
        canvas.save()
        canvas.scale(px / 81f, px / 81f)
        canvas.drawPath(outline, ink)
        val drawing = library(context).firstOrNull { it.id == id }
        if (drawing != null) {
            drawing.parts.forEach { canvas.drawPath(it.path, it.paint) }
            canvas.restore()
            return bitmap
        }
        canvas.restore()
        // The first letter, Lato bold, about as tall as a drawing.
        val lato = context.resources.getIdentifier("lato_bold", "font", context.packageName)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textAlign = Paint.Align.CENTER
            textSize = px * 0.52f
            typeface = (if (lato != 0) runCatching { ResourcesCompat.getFont(context, lato) }.getOrNull() else null) ?: Typeface.DEFAULT_BOLD
        }
        canvas.drawText(letter(label), px * 0.5f, px * 0.5f - (paint.descent() + paint.ascent()) / 2, paint)
        return bitmap
    }

    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; style = Paint.Style.FILL }
    private val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }

    /** Mudita's tile outline on its 81 grid, and its outer edge (for the white behind it). */
    private val outline by lazy {
        PathParser.createPathFromPathData("M19.25,2.5C9.999,2.5 2.5,9.999 2.5,19.25V61.75C2.5,71.001 9.999,78.5 19.25,78.5H61.75C71.001,78.5 78.5,71.001 78.5,61.75V19.25C78.5,9.999 71.001,2.5 61.75,2.5H19.25ZM0,19.25C0,8.619 8.619,0 19.25,0H61.75C72.382,0 81,8.619 81,19.25V61.75C81,72.382 72.382,81 61.75,81H19.25C8.619,81 0,72.382 0,61.75V19.25Z")
            .apply { fillType = Path.FillType.EVEN_ODD }
    }
    private val outer by lazy {
        PathParser.createPathFromPathData("M0,19.25C0,8.619 8.619,0 19.25,0H61.75C72.382,0 81,8.619 81,19.25V61.75C81,72.382 72.382,81 61.75,81H19.25C8.619,81 0,72.382 0,61.75V19.25Z")
    }
}
