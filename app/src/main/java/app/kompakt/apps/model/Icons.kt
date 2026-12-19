package app.kompakt.apps.model

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import androidx.core.graphics.PathParser
import java.io.File

/**
 * App icons drawn once at the size the grid shows them, kept in memory and on disk (opening every app's resources
 * again on each start is what's slow). Each picture is the tile alone, edge to edge: [px] square.
 */
object Icons {
    private val memory = HashMap<String, Bitmap>()

    /** [app]'s icon, [px] across. Safe on any thread; call it off the main one, as the first time reads the app. */
    fun icon(context: Context, app: AppItem, px: Int): Bitmap {
        val name = safe(app.key) + "_${px}_${app.updated}.png"
        synchronized(memory) { memory[name] }?.let { return it }
        val file = File(dir(context), name)
        val bitmap = file.takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) } ?: draw(context, app, px).also { b ->
            runCatching { file.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        }
        synchronized(memory) { memory[name] = bitmap }
        return bitmap
    }

    private fun dir(context: Context) = File(context.cacheDir, "icons").apply { mkdirs() }

    private fun safe(key: String) = key.replace(Regex("[^A-Za-z0-9._]"), "_")

    /** Forgets the pictures of apps that were updated or removed since; the next [icon] draws an updated one again. */
    fun forget(context: Context, keep: Collection<AppItem>) {
        if (keep.isEmpty()) return
        val live = keep.map { safe(it.key) + "_" to "_${it.updated}.png" }
        fun stale(name: String) = live.none { (start, end) -> name.startsWith(start) && name.endsWith(end) }
        dir(context).listFiles().orEmpty().filter { stale(it.name) }.forEach { it.delete() }
        synchronized(memory) { memory.keys.retainAll { !stale(it) } }
    }

    /**
     * As Mudita's launcher shows an icon: an adaptive icon's layers unmasked, the part where Mudita's tile outline sits
     * (18.4 to 89.6 of its 108) filling the picture, cut to a tile's rounded corners; any other icon as it is.
     */
    fun draw(context: Context, app: AppItem, px: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val pm = context.packageManager
        val icon: Drawable = runCatching { pm.getActivityIcon(ComponentName(app.pkg, app.cls)) }.getOrNull()
            ?: runCatching { pm.getApplicationIcon(app.pkg) }.getOrNull() ?: return bitmap
        if (icon is AdaptiveIconDrawable) {
            val layer = px * 108f / 71.2f
            val at = -layer * 18.4f / 108f
            // Just outside the outline's own curve (radius 16 + half its line), so a tile-style icon keeps its corners.
            val r = px * 17.2f / 71.2f
            canvas.clipPath(Path().apply { addRoundRect(0f, 0f, px.toFloat(), px.toFloat(), r, r, Path.Direction.CW) })
            canvas.translate(at, at)
            for (part in listOfNotNull(icon.background, icon.foreground)) {
                part.setBounds(0, 0, layer.toInt(), layer.toInt())
                part.draw(canvas)
            }
        } else {
            icon.setBounds(0, 0, px, px)
            icon.draw(canvas)
        }
        return bitmap
    }

    // ---- Today's date ---------------------------------------------------------------------------------------------
    // Datebook's desk-calendar page, from Kompakt Tiles' Pictures.kt: Mudita's outline, the page with its band and two
    // rings, and the day in single-stroke figures, all in the tile's line weight (mudita-app-icons).

    private val dates = HashMap<Pair<Int, Int>, Bitmap>()

    /** Today's [day] on a desk-calendar page in Mudita's tile, [px] square. */
    fun date(px: Int, day: Int): Bitmap = synchronized(dates) {
        dates.getOrPut(px to day) {
            val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            // A white tile behind it, as the launcher puts a tile on white.
            canvas.drawPath(Path(outlineOuter).apply { transform(Matrix().apply { setScale(px / 81f, px / 81f) }) }, white)
            canvas.save()
            canvas.scale(px / 81f, px / 81f)
            canvas.drawPath(outline, ink)
            canvas.restore()
            // The page is drawn in the 108 icon layer, whose 18.4 to 89.6 is the tile. Bigger than a launcher glyph
            // (Datebook's is 0.66), so the day can be read at a glance in a grid of small icons; its lines stay the
            // outline's weight.
            canvas.scale(px / 71.2f, px / 71.2f)
            canvas.translate(-18.4f, -18.4f)
            canvas.scale(PAGE, PAGE, 54f, 54.5f)
            canvas.drawPath(page, pen)
            canvas.drawPath(band, pen)
            // The figures a little taller than Datebook's too, centred under the band.
            canvas.scale(1.1f, 1.1f, CENTRE_X, TOP + 12.5f)
            for (f in figures(day)) canvas.drawPath(f, figurePen)
            bitmap
        }
    }

    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; style = Paint.Style.FILL }
    private val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
    /** The page's scale in the tile: 0.84 of the 108 layer, so the page is about two thirds of the tile. */
    private const val PAGE = 0.84f
    /** Lines the weight of the tile's outline (2.3 of the 108 layer) at the page's scale. */
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK; style = Paint.Style.STROKE; strokeWidth = 2.3f / PAGE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val figurePen = Paint(pen).apply { strokeWidth = 2.3f / PAGE / 1.1f }

    /** Mudita's tile outline on its 81 grid. */
    private val outline by lazy {
        PathParser.createPathFromPathData("M19.25,2.5C9.999,2.5 2.5,9.999 2.5,19.25V61.75C2.5,71.001 9.999,78.5 19.25,78.5H61.75C71.001,78.5 78.5,71.001 78.5,61.75V19.25C78.5,9.999 71.001,2.5 61.75,2.5H19.25ZM0,19.25C0,8.619 8.619,0 19.25,0H61.75C72.382,0 81,8.619 81,19.25V61.75C81,72.382 72.382,81 61.75,81H19.25C8.619,81 0,72.382 0,61.75V19.25Z")
            .apply { fillType = Path.FillType.EVEN_ODD }
    }
    private val outlineOuter by lazy {
        PathParser.createPathFromPathData("M0,19.25C0,8.619 8.619,0 19.25,0H61.75C72.382,0 81,8.619 81,19.25V61.75C81,72.382 72.382,81 61.75,81H19.25C8.619,81 0,72.382 0,61.75V19.25Z")
    }
    private val page by lazy { PathParser.createPathFromPathData("M34,34 H74 A6,6 0 0 1 80,40 V76 A6,6 0 0 1 74,82 H34 A6,6 0 0 1 28,76 V40 A6,6 0 0 1 34,34 Z") }
    private val band by lazy { PathParser.createPathFromPathData("M28,45 H80 M41,27 V39 M67,27 V39") }

    /** Each figure's width and single-stroke path in a box 25 high, top left at 0,0, in the page's units. */
    private val FIGURES = mapOf(
        '0' to (13f to "M6.5,0 C2.4,0 0,4.6 0,12.5 C0,20.4 2.4,25 6.5,25 C10.6,25 13,20.4 13,12.5 C13,4.6 10.6,0 6.5,0 Z"),
        '1' to (6f to "M0.5,4.5 L6,0 L6,25"),
        '2' to (13f to "M0.6,5.2 C1.6,1.8 4,0 6.8,0 C10.3,0 12.8,2.5 12.8,6.2 C12.8,9.2 11.2,11.4 8.7,14 L0.3,25 H13"),
        '3' to (13.5f to "M0.5,4 C2,0.5 12.5,-0.5 12.5,6 C12.5,10 9,12 6,12 C10,12 13.5,14 13.5,18.5 C13.5,25.5 2,26 0,22"),
        '4' to (13.5f to "M9.8,25 V0 L0,16.8 H13.5"),
        '5' to (13f to "M12,0 H2.2 L1,10.6 C2.6,9.5 4.5,9 6.4,9 C10.4,9 13,11.9 13,16.6 C13,21.8 10.1,25 6.2,25 C3.4,25 1.2,23.7 0,21.6"),
        '6' to (13f to "M11.2,1.8 C10,0.6 8.6,0 7,0 C2.7,0 0,4.6 0,12.8 C0,20.6 2.6,25 6.6,25 C10.5,25 13,22 13,17.6 C13,13.3 10.5,10.3 6.8,10.3 C3.6,10.3 1.1,12.6 0.1,15.6"),
        '7' to (13f to "M0,0 H13 C8.8,6.5 6,14.5 5,25"),
        '8' to (13f to "M6.5,11.6 C3.2,11.6 1,9.5 1,6 C1,2.4 3.4,0 6.5,0 C9.6,0 12,2.4 12,6 C12,9.5 9.8,11.6 6.5,11.6 C2.7,11.6 0,14.3 0,18.3 C0,22.4 2.7,25 6.5,25 C10.3,25 13,22.4 13,18.3 C13,14.3 10.3,11.6 6.5,11.6 Z"),
        '9' to (13f to "M1.8,23.2 C3,24.4 4.4,25 6,25 C10.3,25 13,20.4 13,12.2 C13,4.4 10.4,0 6.4,0 C2.5,0 0,3 0,7.4 C0,11.7 2.5,14.7 6.2,14.7 C9.4,14.7 11.9,12.4 12.9,9.4"),
    )
    private const val GAP = 6f
    private const val CENTRE_X = 53.75f
    private const val TOP = 51f
    /** Two wide figures ("28") are narrowed to this, so they keep clear of the page's sides. */
    private const val WIDEST = 29f

    /** The day's figures, placed on the page. */
    fun figures(day: Int): List<Path> {
        val text = day.toString()
        val inked = text.sumOf { FIGURES.getValue(it).first.toDouble() }.toFloat()
        val gaps = GAP * (text.length - 1)
        val sx = minOf(1f, (WIDEST - gaps) / inked)
        var x = CENTRE_X - (inked * sx + gaps) / 2
        return text.map { c ->
            val (w, d) = FIGURES.getValue(c)
            val path = PathParser.createPathFromPathData(d).apply { transform(Matrix().apply { setScale(sx, 1f); postTranslate(x, TOP) }) }
            x += w * sx + GAP
            path
        }
    }
}
