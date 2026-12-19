package app.kompakt.apps.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mudita.mmd.components.text.TextMMD
import kotlin.math.abs
import androidx.compose.ui.res.stringResource
import app.kompakt.apps.R
import androidx.compose.ui.res.pluralStringResource

/** One app on the grid: its name, its picture (its icon, or today's date) and how many notifications it has waiting. */
data class GridApp(val key: String, val label: String, val picture: Bitmap?, val dated: Boolean = false, val badge: Int = 0)

/** The bar along the bottom: settings, then the page keys and dots in the middle. */
const val BAR = 64f
/** White between the status bar and the first row. */
const val GRID_TOP = 6f

/**
 * Every app as a grid of icons, a page at a time, as Mudita's own app screen: no header, so the icons get the room;
 * along the bottom Mudita's round ← → keys with the page dots between them, and the settings sliders.
 * A swipe either way turns a page (left or up for the next). A tap opens an app; holding one offers its options.
 * While an app is being [moving], a tap on another place puts it there.
 */
@Composable
fun GridScreen(
    apps: List<GridApp>, columns: Int, names: Boolean, page: Int, onPage: (Int) -> Unit,
    moving: String?, onOpen: (String) -> Unit, onHold: (String) -> Unit, onPlace: (Int) -> Unit, onStopMoving: () -> Unit,
    onSettings: () -> Unit, onMeasured: (Float, Float) -> Unit = { _, _ -> }, rows: Int? = null,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val fontScale = LocalDensity.current.fontScale
        val gridHeight = maxHeight.value - BAR - GRID_TOP
        val spec = remember(maxWidth, maxHeight, columns, names, fontScale, rows) { gridSpec(maxWidth.value, gridHeight, columns, names, fontScale, rows) }
        remember(maxWidth, gridHeight) { onMeasured(maxWidth.value, gridHeight); 0 }
        val pages = spec.pages(apps.size)
        // How many page dots fit between the keys (14 dp each, 10 dp apart). More pages than that are told in figures.
        val dotsFit = ((maxWidth.value - 2 * BAR_SIDE - 2 * BAR_END - 2 * KEY - 2 * DOTS_SIDE + 10f) / 24f).toInt().coerceIn(1, 7)
        val at = page.coerceIn(0, pages - 1)
        val forward = { if (at < pages - 1) onPage(at + 1) }
        val back = { if (at > 0) onPage(at - 1) }
        val previousPage = stringResource(R.string.page_previous)
        val nextPage = stringResource(R.string.page_next)
        val putLast = stringResource(R.string.move_put_last)
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.padding(top = GRID_TOP.dp, start = GRID_SIDE.dp, end = GRID_SIDE.dp).fillMaxWidth().weight(1f)
                .pageTurns(forward, back)
                .semantics {
                    customActions = listOf(
                        CustomAccessibilityAction(previousPage) { back(); true },
                        CustomAccessibilityAction(nextPage) { forward(); true },
                    )
                }) {
                for (r in 0 until spec.rows) Row(Modifier.fillMaxWidth().height(spec.rowHeight.dp)) {
                    for (c in 0 until spec.columns) {
                        val index = at * spec.perPage + r * spec.columns + c
                        val app = apps.getOrNull(index)
                        val cell = Modifier.width(spec.cellWidth.dp).fillMaxHeight()
                        if (app == null) {
                            // While moving, the empty places after the last app take it to the end.
                            if (moving != null) Box(cell.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null,
                                role = Role.Button) { onPlace(apps.size - 1) }.semantics { contentDescription = putLast })
                            else Spacer(cell)
                        } else Cell(app, spec, cell, moving = app.key == moving, choosingPlace = moving != null,
                            onClick = { if (moving != null) onPlace(index) else onOpen(app.key) }, onHold = { onHold(app.key) })
                    }
                }
            }
            Row(Modifier.fillMaxWidth().height(BAR.dp).padding(horizontal = BAR_SIDE.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(BAR_END.dp), contentAlignment = Alignment.CenterStart) {
                    if (moving != null) CloseIcon(stringResource(R.string.move_stop), onStopMoving) else Sliders(stringResource(R.string.settings), onSettings)
                }
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    if (pages > 1) {
                        RoundKey(forward = false, enabled = at > 0, onClick = back)
                        Dots(at, pages, dotsFit, Modifier.padding(horizontal = DOTS_SIDE.dp))
                        RoundKey(forward = true, enabled = at < pages - 1, onClick = forward)
                    }
                }
                Spacer(Modifier.width(BAR_END.dp))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Cell(app: GridApp, spec: GridSpec, modifier: Modifier, moving: Boolean, choosingPlace: Boolean, onClick: () -> Unit, onHold: () -> Unit) {
    val picture = remember(app.picture) { app.picture?.asImageBitmap() }
    // What a screen reader says of the app: how to get its options, and whether it's moving, shows the date or has
    // notifications waiting.
    val options = stringResource(R.string.options)
    val movingWord = stringResource(R.string.state_moving)
    val dateWord = stringResource(R.string.todays_date)
    val waiting = if (app.badge > 0) pluralStringResource(R.plurals.notifications, app.badge, app.badge) else null
    Column(modifier
        .combinedClickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button,
            onLongClickLabel = if (choosingPlace) null else options, onLongClick = if (choosingPlace) null else onHold, onClick = onClick)
        .semantics(mergeDescendants = true) {
            // With names showing, the name below is what's read.
            if (spec.nameSize == 0f) contentDescription = app.label
            if (moving) stateDescription = movingWord
            else listOfNotNull(if (app.dated) dateWord else null, waiting).takeIf { it.isNotEmpty() }?.let { stateDescription = it.joinToString(", ") }
        }
        .drawBehind {
            // The app being moved: a rounded box round its place, drawn over nothing else so the grid doesn't shift.
            if (moving) {
                val w = 2.25.dp.toPx()
                val inset = 2.dp.toPx() + w / 2
                drawRoundRect(Color.Black, Offset(inset, inset), Size(size.width - 2 * inset, size.height - 2 * inset),
                    CornerRadius(12.dp.toPx()), style = Stroke(w))
            }
        },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(spec.tile.dp)) {
            if (picture != null) Image(picture, null, Modifier.fillMaxSize(), filterQuality = FilterQuality.High)
            if (app.badge > 0) Badge(app.badge, spec.tile)
        }
        if (spec.nameSize > 0f) TextMMD(app.label, style = MaterialTheme.typography.bodyMedium, fontSize = spec.nameSize.sp, maxLines = 1,
            overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = spec.nameGap.dp, start = 2.dp, end = 2.dp))
    }
}

/**
 * How many notifications an app has waiting: a black disc on its tile's top right corner with the number in white, and
 * a white ring round it so it stands clear of the icon's own lines. Past nine it says "9+". Black and white only, and
 * it sits over the tile without moving anything.
 */
@Composable
private fun BoxScope.Badge(count: Int, tile: Float) {
    val disc = (tile * 0.36f).coerceIn(BADGE_SMALLEST, BADGE_BIGGEST)
    val many = count > 9
    // In dp, not sp: the disc doesn't grow with the phone's text size, so the number mustn't either.
    val size = with(LocalDensity.current) { (disc * if (many) 0.58f else 0.72f).dp.toSp() }
    Box(Modifier.align(Alignment.TopEnd).offset(x = (disc * BADGE_OUT).dp, y = (-disc * BADGE_OUT).dp).size((disc + 2 * BADGE_RING).dp)
        .background(Color.White, CircleShape).padding(BADGE_RING.dp).background(Color.Black, CircleShape)
        // The cell says "3 notifications" itself; a bare "3" after the app's name would only puzzle.
        .clearAndSetSemantics {},
        contentAlignment = Alignment.Center) {
        TextMMD(if (many) "9+" else count.toString(), style = MaterialTheme.typography.titleMedium.copy(lineHeight = size),
            fontWeight = FontWeight.Bold, fontSize = size, color = Color.White, maxLines = 1, softWrap = false)
    }
}

/** The badge's disc in dp, whatever the grid's size: big enough to read its number at six across. */
private const val BADGE_SMALLEST = 17f
private const val BADGE_BIGGEST = 26f
/** White round the disc. */
private const val BADGE_RING = 2f
/** How far the disc hangs past the tile's corner, as a share of the disc. */
private const val BADGE_OUT = 0.3f

/** The bar's measurements in dp: white at its ends, the room the sliders take (and its match on the right), a key, and the white between a key and the dots. */
private const val BAR_SIDE = 8f
private const val BAR_END = 56f
private const val KEY = 48f
private const val DOTS_SIDE = 12f

/**
 * Mudita's round page key (the app screen's ← and →): a 3 px circle with an arrow. Where there's no page that way the
 * key isn't drawn, and its place stays empty so nothing else moves: Mudita shows no faded "can't use" look.
 */
@Composable
private fun RoundKey(forward: Boolean, enabled: Boolean, onClick: () -> Unit) {
    if (!enabled) { Spacer(Modifier.size(KEY.dp)); return }
    val label = stringResource(if (forward) R.string.page_next else R.string.page_previous)
    Box(Modifier.size(KEY.dp)
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onClick)
        .semantics { contentDescription = label },
        contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(40.dp)) {
            val w = 2.25.dp.toPx()
            drawCircle(Color.Black, radius = (size.minDimension - w) / 2, style = Stroke(w))
            val y = size.height / 2
            val (tail, tip) = if (forward) size.width * 0.27f to size.width * 0.73f else size.width * 0.73f to size.width * 0.27f
            val head = size.width * 0.19f * (if (forward) -1 else 1)
            drawLine(Color.Black, Offset(tail, y), Offset(tip, y), w, StrokeCap.Round)
            drawLine(Color.Black, Offset(tip, y), Offset(tip + head, y - abs(head)), w, StrokeCap.Round)
            drawLine(Color.Black, Offset(tip, y), Offset(tip + head, y + abs(head)), w, StrokeCap.Round)
        }
    }
}

/**
 * The page dots: this page filled, the others dotted rings, as on Mudita's app screen. With more pages than [most]
 * dots fit between the keys, "3 / 9".
 */
@Composable
private fun Dots(page: Int, pages: Int, most: Int, modifier: Modifier = Modifier) {
    val said = stringResource(R.string.page_of, page + 1, pages)
    if (pages > most) {
        TextMMD("${page + 1} / $pages", style = MaterialTheme.typography.titleMedium, fontSize = Type.Grid,
            modifier = modifier.semantics { contentDescription = said })
        return
    }
    Row(modifier.semantics(mergeDescendants = true) { contentDescription = said }, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(pages) { i ->
            Canvas(Modifier.size(14.dp)) {
                if (i == page) drawCircle(Color.Black)
                else {
                    val w = 1.5.dp.toPx()
                    drawCircle(Color.Black, radius = (size.minDimension - w) / 2,
                        style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 1.6.dp.toPx()))))
                }
            }
        }
    }
}

/**
 * One page per swipe, whichever way the finger mostly went: left or up for the next page, right or down for the one
 * before. Nothing moves while the finger does, and a swipe that started on an app doesn't open it.
 */
@Composable
private fun Modifier.pageTurns(forward: () -> Unit, back: () -> Unit): Modifier {
    val ahead by rememberUpdatedState(forward)
    val previous by rememberUpdatedState(back)
    return pointerInput(Unit) {
        var total = Offset.Zero
        // Counted from where the finger passes Android's touch slop, so about 32 dp of travel turns a page.
        val min = 24.dp.toPx()
        detectDragGestures(
            onDragStart = { total = Offset.Zero },
            onDragEnd = {
                val along = if (abs(total.x) > abs(total.y)) total.x else total.y
                if (along < -min) ahead() else if (along > min) previous()
            },
            onDragCancel = { total = Offset.Zero },
        ) { change, amount -> change.consume(); total += amount }
    }
}
