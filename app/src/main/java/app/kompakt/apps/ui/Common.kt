package app.kompakt.apps.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.Text
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.em
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mudita.mmd.components.text.TextMMD
import androidx.compose.ui.res.stringResource
import app.kompakt.apps.R

// Mudita's building blocks, as in Clearcast's ui/Common.kt: keep the measurements in step (Space.kt).

/**
 * Text sizes measured from Mudita's App Layout on the Kompakt (1 dp = 1.33 px): list labels and the words in
 * buttons both have a 21 px cap height, about 22 sp (Lato); buttons' words are bold.
 */
object Type {
    /** A screen's title, a sheet's title, a finished state's headline: 25 px caps, bold. */
    val Title = 26.sp
    val Label = 22.sp
    val Button = 22.sp
    /** A row's second line (Notes' preview line): 18 px caps. */
    val Small = 19.sp
    /** A name under an icon in the app screen's grid (18 px caps). */
    val Grid = 18.sp
}

/** The header, as in Mudita's own apps: a bold title, plain icons on the right, a thick rule underneath. */
@Composable
fun Header(title: String, onBack: (() -> Unit)? = null, close: Boolean = false, actions: @Composable () -> Unit = {}) {
    // 3 dp of the row above the middle, so title and ← sit 2 px lower, where Mudita's do.
    Row(Modifier.fillMaxWidth().height(Space.Header).padding(start = if (onBack != null) 0.dp else Space.Margin, end = 8.dp, top = 3.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) BackSlot(onBack, close)
        TextMMD(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, fontSize = 26.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically) { actions() }
    }
    Box(Modifier.fillMaxWidth().height(Space.Rule).background(Color.Black))
}

/** Notes' search header: ← and the search pill where the title would be. */
@Composable
fun SearchHeader(value: String, onValueChange: (String) -> Unit, hint: String, onBack: () -> Unit, autoFocus: Boolean = true) {
    Row(Modifier.fillMaxWidth().height(Space.Header).padding(end = Space.Margin, top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        BackSlot(onBack)
        SearchPill(value, onValueChange, hint, Modifier.weight(1f), autoFocus)
    }
    Box(Modifier.fillMaxWidth().height(Space.Rule).background(Color.Black))
}

/**
 * MuditaOS's ←, [Space.BackSlot] wide; nothing shows while it's pressed, as in Mudita's apps. [close] draws the ✕
 * Notes shows while choosing notes instead.
 */
@Composable
private fun BackSlot(onBack: () -> Unit, close: Boolean = false) {
    val label = stringResource(R.string.back)
    Box(Modifier.width(Space.BackSlot).fillMaxHeight()
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onBack)
        .semantics { contentDescription = label }, contentAlignment = Alignment.CenterStart) {
        if (close) Canvas(Modifier.padding(start = 21.dp).size(24.dp)) {
            val w = 2.25.dp.toPx()
            drawLine(Color.Black, Offset(w, w), Offset(size.width - w, size.height - w), w, StrokeCap.Square)
            drawLine(Color.Black, Offset(size.width - w, w), Offset(w, size.height - w), w, StrokeCap.Square)
        }
        // A long, thin arrow (35 × 31 px, 3 px lines), 25 px from the edge.
        else Canvas(Modifier.padding(start = 19.dp).size(width = 26.dp, height = 23.dp)) {
            val w = 2.25.dp.toPx()
            val mid = size.height / 2
            drawLine(Color.Black, Offset(w / 2, mid), Offset(size.width, mid), w, StrokeCap.Square)
            drawLine(Color.Black, Offset(w / 2, mid), Offset(mid, w / 2), w, StrokeCap.Square)
            drawLine(Color.Black, Offset(w / 2, mid), Offset(mid, size.height - w / 2), w, StrokeCap.Square)
        }
    }
}

/** Mudita's pencil (Notes' header): choose things to remove. */
@Composable
fun Pencil(description: String, onClick: () -> Unit) = PressIcon(description, onClick) {
    Canvas(Modifier.size(28.dp)) {
        val k = size.width / 34f
        fun o(x: Float, y: Float) = Offset((x - 23.5f) * k, (y - 24.5f) * k)
        val w = 2.25.dp.toPx()
        val body = androidx.compose.ui.graphics.Path().apply {
            moveTo(o(45f, 27f).x, o(45f, 27f).y); lineTo(o(54f, 36f).x, o(54f, 36f).y); lineTo(o(35f, 55f).x, o(35f, 55f).y)
            lineTo(o(26f, 55f).x, o(26f, 55f).y); lineTo(o(26f, 46f).x, o(26f, 46f).y); close()
        }
        drawPath(body, Color.Black, style = Stroke(w, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        drawLine(Color.Black, o(41f, 31f), o(50f, 40f), w)
    }
}

/** Order: an arrow up beside an arrow down, line-drawn like the pencil and sliders beside it. */
@Composable
fun OrderIcon(description: String, onClick: () -> Unit) = PressIcon(description, onClick) {
    Canvas(Modifier.size(28.dp)) {
        val w = size.width * 0.085f
        val (l, r) = size.width * 0.3f to size.width * 0.7f
        val (top, bottom) = size.height * 0.12f to size.height * 0.88f
        val a = size.width * 0.17f
        drawLine(Color.Black, Offset(l, bottom), Offset(l, top), w, StrokeCap.Round)
        drawLine(Color.Black, Offset(l - a, top + a), Offset(l, top), w, StrokeCap.Round)
        drawLine(Color.Black, Offset(l + a, top + a), Offset(l, top), w, StrokeCap.Round)
        drawLine(Color.Black, Offset(r, top), Offset(r, bottom), w, StrokeCap.Round)
        drawLine(Color.Black, Offset(r - a, bottom - a), Offset(r, bottom), w, StrokeCap.Round)
        drawLine(Color.Black, Offset(r + a, bottom - a), Offset(r, bottom), w, StrokeCap.Round)
    }
}

/** A small outlined square key with ▲ or ▼, as Mudita's steppers; faded where there's no further to go. */
@Composable
fun StepKey(up: Boolean, enabled: Boolean, description: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Box(Modifier.size(48.dp).clickable(enabled = enabled, interactionSource = remember { MutableInteractionSource() }, indication = null,
        role = Role.Button, onClick = onClick).semantics { contentDescription = description }, contentAlignment = Alignment.Center) {
        Box(Modifier.size(40.dp).alpha(if (enabled) 1f else 0.3f).border(2.25.dp, Color.Black, shape), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(14.dp, 10.dp)) {
                val path = androidx.compose.ui.graphics.Path().apply {
                    if (up) { moveTo(size.width / 2, 0f); lineTo(size.width, size.height); lineTo(0f, size.height) }
                    else { moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width / 2, size.height) }
                    close()
                }
                drawPath(path, Color.Black)
            }
        }
    }
}

/** Notes' checkbox while choosing: a square with a 3 px line; black with a white tick when chosen. */
@Composable
fun Checkbox(checked: Boolean) {
    val shape = RoundedCornerShape(4.dp)
    Box(Modifier.size(26.dp).then(if (checked) Modifier.background(Color.Black, shape) else Modifier.border(2.25.dp, Color.Black, shape)),
        contentAlignment = Alignment.Center) {
        if (checked) Canvas(Modifier.size(16.dp)) {
            val w = 2.25.dp.toPx()
            drawLine(Color.White, Offset(size.width * 0.08f, size.height * 0.52f), Offset(size.width * 0.38f, size.height * 0.82f), w, StrokeCap.Round)
            drawLine(Color.White, Offset(size.width * 0.38f, size.height * 0.82f), Offset(size.width * 0.92f, size.height * 0.2f), w, StrokeCap.Round)
        }
    }
}

/** A header icon: a 48 dp target, no pressed look, acting when the finger lifts. */
@Composable
fun PressIcon(description: String, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Box(Modifier.size(48.dp)
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onClick)
        .semantics { contentDescription = description }, contentAlignment = Alignment.Center) { icon() }
}

/** Mudita's "add": a white plus on a black rounded square. */
@Composable
fun AddSquare(description: String, onClick: () -> Unit) = PressIcon(description, onClick) {
    Box(Modifier.size(34.dp).background(Color.Black, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(18.dp)) {
            val w = 2.dp.toPx()
            drawLine(Color.White, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), w)
            drawLine(Color.White, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), w)
        }
    }
}

/** Mudita's settings icon: three lines, each with a knob at a different place (not a gear). */
@Composable
fun Sliders(description: String, onClick: () -> Unit) = PressIcon(description, onClick) {
    Canvas(Modifier.size(28.dp)) {
        val w = size.width
        val line = w * 0.085f
        for ((y, x) in listOf(0.24f to 0.64f, 0.50f to 0.36f, 0.76f to 0.60f)) {
            drawLine(Color.Black, Offset(w * 0.12f, w * y), Offset(w * 0.88f, w * y), strokeWidth = line, cap = StrokeCap.Round)
            drawCircle(Color.White, radius = w * 0.10f, center = Offset(w * x, w * y))
            drawCircle(Color.Black, radius = w * 0.10f, center = Offset(w * x, w * y), style = Stroke(line))
        }
    }
}

/**
 * A word in an outlined box at the top right, as App Layout has "Preview": 36 dp high, a 3 px line, 9 dp corners,
 * the word bold, 10 dp in from the sides.
 */
@Composable
fun HeaderButton(label: String, onClick: () -> Unit) {
    Box(Modifier.heightIn(min = 48.dp).padding(end = 4.dp)
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center) {
        Box(Modifier.height(36.dp).border(2.25.dp, Color.Black, RoundedCornerShape(9.dp)).padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center) {
            TextMMD(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, fontSize = Type.Button, maxLines = 1)
        }
    }
}

/** The words in a button, as Mudita's: bold. */
@Composable
fun ButtonText(label: String) = TextMMD(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
    fontSize = Type.Button, maxLines = 1, overflow = TextOverflow.Ellipsis)

/** Mudita's text tabs: the chosen one bold over a thick line, a thin rule under them all. */
@Composable
fun Tabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = Space.Margin)) {
        labels.forEachIndexed { i, label ->
            Column(Modifier.weight(1f)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Tab) { onSelect(i) }
                .semantics { this.selected = i == selected }, horizontalAlignment = Alignment.CenterHorizontally) {
                TextMMD(label, style = MaterialTheme.typography.titleMedium, fontWeight = if (i == selected) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.padding(vertical = 12.dp))
                Box(Modifier.fillMaxWidth().height(Space.Rule).background(if (i == selected) Color.Black else Color.Transparent))
            }
        }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(Color.Black))
}

/** The fine dotted line Mudita's lists use between rows: black, 3 px on, 2 px off. */
@Composable
fun Dotted(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(1.dp)) {
        drawLine(Color.Black, Offset(0f, 0.5f), Offset(size.width, 0.5f), strokeWidth = 1f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 2f)))
    }
}

/** A row's dotted divider: from under its text to just short of the scroll bar. */
@Composable
fun RowDivider(start: Dp = Space.Margin) = Dotted(Modifier.padding(start = start, end = Space.DividerEnd))

/**
 * A list row, as Mudita's: [label] left and [value] right on one baseline, or [subtitle] under a bold [label] (as
 * Notes lists its notes), after [picture] when there is one, and a › when the row opens another screen. Rows are
 * 74 dp at least (App Layout 74, Favorites 80): Mudita's lists breathe. [bold] marks the chosen row; [onLongClick] is
 * a hold, read out as [longClickLabel].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ListRow(label: String, value: String? = null, picture: (@Composable () -> Unit)? = null, bold: Boolean = false,
            subtitle: String? = null, opens: Boolean = false, state: String? = null, longClickLabel: String? = null,
            onLongClick: (() -> Unit)? = null, onClick: (() -> Unit)? = null) {
    val start = if (picture != null) Space.TileColumn else Space.Margin
    Row(Modifier.fillMaxWidth().heightIn(min = Space.RowTall)
        .then(if (onClick != null) Modifier.combinedClickable(interactionSource = remember { MutableInteractionSource() }, indication = null,
            role = Role.Button, onLongClickLabel = longClickLabel, onLongClick = onLongClick, onClick = onClick) else Modifier)
        .semantics(mergeDescendants = true) { if (state != null) stateDescription = state }
        .padding(end = Space.Margin), verticalAlignment = Alignment.CenterVertically) {
        // App Layout's rows: a 48 dp tile, 16 dp of white above it and 10 dp below to the dotted line, the text 16 dp after it.
        if (picture != null) Box(Modifier.padding(start = Space.Margin, end = Space.Margin, top = 16.dp, bottom = 10.dp).size(Space.Tile)) { picture() }
        Column(Modifier.weight(1f).padding(start = if (picture != null) 0.dp else Space.Margin, top = 12.dp, bottom = 12.dp)) {
            Row {
                TextMMD(label, style = MaterialTheme.typography.titleMedium, fontSize = Type.Label,
                    fontWeight = if (bold || subtitle != null) FontWeight.Bold else FontWeight.Normal, maxLines = 2,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).alignByBaseline())
                if (value != null) TextMMD(value, style = MaterialTheme.typography.titleMedium, fontSize = Type.Label, textAlign = TextAlign.End,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 12.dp).widthIn(max = 190.dp).alignByBaseline())
            }
            if (subtitle != null) TextMMD(subtitle, style = MaterialTheme.typography.bodyLarge, fontSize = Type.Small, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
        }
        if (opens) Chevron(Modifier.padding(start = 12.dp))
    }
    RowDivider(start)
}

/** Mudita's ›: a thin chevron, 6 × 13 dp, at the end of a row that opens another screen. */
@Composable
fun Chevron(modifier: Modifier = Modifier) {
    Canvas(modifier.size(width = 8.dp, height = 14.dp)) {
        val w = 1.6.dp.toPx()
        drawLine(Color.Black, Offset(w, w), Offset(size.width - w, size.height / 2), w, StrokeCap.Round)
        drawLine(Color.Black, Offset(size.width - w, size.height / 2), Offset(w, size.height - w), w, StrokeCap.Round)
    }
}

/**
 * A sentence of explanation, as App Layout's "Hide apps using the switches to change how your app screen looks": a
 * dashed, rounded box with ⓘ before the words, which are smaller than a row's label, so the rows lead and the note
 * reads as a note. Measured from App Layout on the Kompakt: the box 15 dp from the screen's edges and 19 dp under what's
 * above it, a 2 px line in 4 px dashes with 10 dp corners; the words 14 dp in from its sides, 18 px capitals on 30 px
 * lines, the ⓘ 21 px across.
 */
@Composable
fun Info(text: String) {
    val style = MaterialTheme.typography.bodyLarge.copy(fontSize = Type.Small, lineHeight = 22.5.sp, color = Color.Black)
    val words = buildAnnotatedString { appendInlineContent("mark", "i"); append(" "); append(text) }
    val mark = mapOf("mark" to InlineTextContent(Placeholder(0.84.em, 0.84.em, PlaceholderVerticalAlign.TextCenter)) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.minDimension * 0.085f
            val middle = Offset(size.width / 2, size.height / 2)
            drawCircle(Color.Black, radius = (size.minDimension - w) / 2, center = middle, style = Stroke(w))
            drawCircle(Color.Black, radius = w * 0.8f, center = Offset(middle.x, size.height * 0.3f))
            drawLine(Color.Black, Offset(middle.x, size.height * 0.46f), Offset(middle.x, size.height * 0.72f), w * 1.25f, StrokeCap.Round)
        }
    })
    Box(Modifier.fillMaxWidth().padding(start = 15.dp, end = 15.dp, top = 19.dp, bottom = 13.dp)
        .drawBehind {
            val w = 1.5.dp.toPx()
            drawRoundRect(Color.Black, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), CornerRadius(10.dp.toPx()),
                style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))))
        }
        // Read out as the sentence alone, without the mark before it.
        .clearAndSetSemantics { contentDescription = text }) {
        Text(words, style = style, inlineContent = mark, modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp))
    }
}

/** A section's heading, as Storage's "Phone" and "SD Card": bold, the size of a row's label, with room above. */
@Composable
fun Heading(text: String) {
    TextMMD(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, fontSize = Type.Label,
        modifier = Modifier.padding(start = Space.Margin, end = Space.Margin, top = Space.Section, bottom = 2.dp).semantics { heading() })
}

/**
 * A finished or empty state, as Software Update's "MuditaOS K is up to date": a 64 dp tile in the middle, a bold
 * headline, a line or two of plain text under it.
 */
@Composable
fun Centered(headline: String, lines: List<String>, picture: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(start = Space.Margin, end = Space.Margin, top = 40.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(64.dp)) { picture() }
        TextMMD(headline, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, fontSize = Type.Title,
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 32.dp).semantics { heading() })
        for (line in lines) TextMMD(line, style = MaterialTheme.typography.bodyLarge, fontSize = Type.Label, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp))
    }
}

/**
 * A full-width button as in Mudita's sheets: 48 dp high, a 3 px line and rounded corners, the word bold. [filled] is
 * the black one (Cancel in "Create new", or a screen's one commit).
 */
@Composable
fun BigButton(label: String, filled: Boolean = false, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    // Faded whole (box and word) while it can't be used, as Mudita shows "unavailable".
    Box(modifier.fillMaxWidth().height(48.dp).alpha(if (enabled) 1f else 0.3f)
        .then(if (filled) Modifier.background(Color.Black, shape) else Modifier.border(2.25.dp, Color.Black, shape))
        .clickable(enabled = enabled, interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center) {
        TextMMD(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, fontSize = Type.Button, maxLines = 1,
            overflow = TextOverflow.Ellipsis, color = if (filled) Color.White else Color.Black)
    }
}

/**
 * A sheet over the bottom of the screen, as Notes' "Create new": a thick black rule, a bold title in the middle,
 * an optional line, then its buttons one under another, Cancel (black) last. Tapping above it closes it.
 */
@Composable
fun Sheet(title: String, line: String? = null, onDismiss: () -> Unit, tight: Boolean = false, buttons: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss))
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.White)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}) {
            Box(Modifier.fillMaxWidth().height(Space.Rule).background(Color.Black))
            TextMMD(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, fontSize = Type.Title,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(start = Space.Margin, end = Space.Margin, top = 28.dp).semantics { heading() })
            if (line != null) TextMMD(line, style = MaterialTheme.typography.bodyLarge, fontSize = Type.Label, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(start = Space.Margin, end = Space.Margin, top = 6.dp))
            // [tight]: eight buttons, which fit under the status bar only a little closer together.
            Column(Modifier.padding(start = 12.dp, end = 12.dp, top = if (tight) 20.dp else 28.dp, bottom = 13.dp),
                verticalArrangement = Arrangement.spacedBy(if (tight) 10.dp else 16.dp)) { buttons() }
        }
    }
}

/** A search field as Notes': a rounded pill with a magnifier, 46 dp high, ready to type in as soon as it shows. */
@Composable
fun SearchPill(value: String, onValueChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier, autoFocus: Boolean = true) {
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(Unit) { if (autoFocus) focus.requestFocus() }
    Row(modifier.fillMaxWidth().height(46.dp).border(2.25.dp, Color.Black, RoundedCornerShape(23.dp)).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(20.dp)) {
            val w = 2.dp.toPx()
            val r = size.width * 0.36f
            drawCircle(Color.Black, r, Offset(r + w, r + w), style = Stroke(w))
            drawLine(Color.Black, Offset(r * 1.75f + w, r * 1.75f + w), Offset(size.width - w / 2, size.height - w / 2), w, StrokeCap.Round)
        }
        Box(Modifier.weight(1f).padding(start = 10.dp), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) TextMMD(hint, style = MaterialTheme.typography.titleMedium, fontSize = Type.Label, color = Color(0xFF8A8A8A))
            androidx.compose.foundation.text.BasicTextField(value, onValueChange, singleLine = true,
                textStyle = MaterialTheme.typography.titleMedium.copy(fontSize = Type.Label, color = Color.Black),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(Color.Black),
                modifier = Modifier.fillMaxWidth().focusRequester(focus))
        }
    }
}

/** One line of fixed height for "Installing…" and the like, so a message never moves anything. */
@Composable
fun StatusLine(text: String) {
    Box(Modifier.fillMaxWidth().height(24.dp).padding(horizontal = Space.Margin), contentAlignment = Alignment.CenterStart) {
        if (text.isNotEmpty()) TextMMD(text, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Who made it, and the verse it was made under: centred, quiet, as in Clearcast's About. */
@Composable
fun Credits() {
    Column(Modifier.fillMaxWidth().padding(start = Space.Margin, end = Space.Margin, top = 22.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Top) {
        TextMMD(stringResource(R.string.credits_made_with_love), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        TextMMD(stringResource(R.string.credits_by), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 2.dp))
        Box(Modifier.padding(vertical = 16.dp).width(48.dp).height(1.dp).background(Color.Black))
        TextMMD(stringResource(R.string.credits_verse), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        TextMMD(stringResource(R.string.credits_verse_reference), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp))
        TextMMD("2026", style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 16.dp))
    }
}

/** Mudita's radio circle, measured from System Language: 35 px across, a 3 px ring, a 19 px dot. */
@Composable
fun RadioCircle(selected: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier.size(26.dp)) {
        val ring = 2.25.dp.toPx()
        drawCircle(Color.Black, radius = (size.minDimension - ring) / 2, style = Stroke(ring))
        if (selected) drawCircle(Color.Black, radius = 7.dp.toPx())
    }
}

/** One choice of several: the circle on the margin, the label at 80 px, the whole row the control. */
@Composable
fun ChoiceRow(label: String, selected: Boolean, value: String? = null, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = Space.Row)
        .selectable(selected = selected, interactionSource = remember { MutableInteractionSource() }, indication = null,
            role = Role.RadioButton, onClick = onClick).padding(end = Space.Margin),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(60.dp).padding(start = Space.Margin), contentAlignment = Alignment.CenterStart) { RadioCircle(selected) }
        TextMMD(label, style = MaterialTheme.typography.titleMedium, fontSize = Type.Label, modifier = Modifier.weight(1f).padding(vertical = 8.dp))
        if (value != null) TextMMD(value, style = MaterialTheme.typography.titleMedium, fontSize = Type.Label, modifier = Modifier.padding(start = 12.dp))
    }
    Dotted(Modifier.padding(start = 57.dp, end = Space.DividerEnd))
}

/**
 * A setting that's on or off, as App Layout's switches: the whole row is the switch, so a screen reader says the name
 * and the state as one. [picture] puts App Layout's 48 dp icon before the name.
 */
@Composable
fun SwitchRow(label: String, checked: Boolean, picture: (@Composable () -> Unit)? = null, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = if (picture != null) Space.RowTall else Space.Row)
        .toggleable(value = checked, interactionSource = remember { MutableInteractionSource() }, indication = null,
            role = Role.Switch) { onChange(it) }
        .padding(end = Space.Margin), verticalAlignment = Alignment.CenterVertically) {
        if (picture != null) Box(Modifier.padding(start = Space.Margin, end = Space.Margin, top = 16.dp, bottom = 10.dp).size(Space.Tile)) { picture() }
        TextMMD(label, style = MaterialTheme.typography.titleMedium, fontSize = Type.Label, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = if (picture != null) 0.dp else Space.Margin, end = 12.dp, top = 10.dp, bottom = 10.dp))
        com.mudita.mmd.components.switcher.SwitchMMD(checked = checked, onCheckedChange = null)
    }
    RowDivider(if (picture != null) Space.TileColumn else Space.Margin)
}

/** The ✕ a sheet or a mode closes with: two 3 px lines. */
@Composable
fun CloseIcon(description: String, onClick: () -> Unit) = PressIcon(description, onClick) {
    Canvas(Modifier.size(22.dp)) {
        val w = 2.25.dp.toPx()
        drawLine(Color.Black, Offset(w, w), Offset(size.width - w, size.height - w), w, StrokeCap.Square)
        drawLine(Color.Black, Offset(size.width - w, w), Offset(w, size.height - w), w, StrokeCap.Square)
    }
}
