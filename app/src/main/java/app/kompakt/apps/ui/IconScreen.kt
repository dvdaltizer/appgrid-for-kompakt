package app.kompakt.apps.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kompakt.apps.R
import app.kompakt.apps.model.AppItem
import app.kompakt.apps.model.AppsModel
import app.kompakt.apps.model.Icons
import app.kompakt.apps.model.LineIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Pictures a row in Change icon. */
private const val PER_ROW = 5
/** A row of pictures: App Layout's 48 dp tile with room round it. */
private val PickRow = 66.dp
/** White before the first column, so its tiles line up with the headings' words, 16 dp in. */
private val PickStart = 10.dp

/** Change icon's sections: the suggestions first, then the library's groups. */
private const val SUGGESTED = "suggested"

/**
 * Change icon, for one app: its own icon, its first letter, today's date and the drawings made for it first, then every
 * drawing in the library by group. The picture it shows now has a box round it, as an app being moved does. A tap
 * chooses and goes back to the grid. Pictures only, no names: they read the same in every language, and a screen reader
 * says each one's name.
 */
@Composable
fun IconScreen(model: AppsModel, app: AppItem, current: String, onPick: (String) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val px = with(LocalDensity.current) { Space.Tile.toPx().roundToInt() }
    val day = model.today.dayOfMonth
    // Every picture is drawn before the list shows, so it draws once with them in it.
    val ready by produceState<Pair<List<Pair<String, List<String>>>, Map<String, ImageBitmap>>?>(null, app, px, day) {
        value = withContext(Dispatchers.IO) {
            val suggested = listOf(LineIcons.OWN, LineIcons.LETTER, LineIcons.DATE) + LineIcons.matches(context, app).take(7)
            val sections = listOf(SUGGESTED to suggested) + LineIcons.groups(context)
            val pictures = sections.flatMap { it.second }.distinct().associateWith { id ->
                when (id) {
                    LineIcons.OWN -> Icons.icon(context, app, px)
                    LineIcons.DATE -> Icons.date(px, day)
                    else -> LineIcons.draw(context, id, app.label, px)
                }.asImageBitmap()
            }
            sections to pictures
        }
    }
    Column(Modifier.fillMaxSize()) {
        Header(stringResource(R.string.change_icon), onBack = onBack)
        val (sections, pictures) = ready ?: return@Column
        PagedLazyColumn(Modifier.weight(1f)) {
            for ((name, ids) in sections) {
                item("heading:$name", contentType = PageHeading) { Heading(stringResource(sectionName(name))) }
                ids.chunked(PER_ROW).forEachIndexed { r, row ->
                    item("$name:$r") { Pictures(row, pictures, current, onPick) }
                }
            }
        }
    }
}

@Composable
private fun Pictures(ids: List<String>, pictures: Map<String, ImageBitmap>, current: String, onPick: (String) -> Unit) {
    val context = LocalContext.current
    Row(Modifier.fillMaxWidth().height(PickRow).padding(start = PickStart)) {
        for (id in ids) {
            val said = when (id) {
                LineIcons.OWN -> stringResource(R.string.show_own_icon)
                LineIcons.LETTER -> stringResource(R.string.show_letter)
                LineIcons.DATE -> stringResource(R.string.show_todays_date)
                else -> remember(id) { LineIcons.name(context, id) }
            }
            val chosen = id == current
            Box(Modifier.weight(1f).fillMaxHeight()
                .selectable(selected = chosen, interactionSource = remember { MutableInteractionSource() }, indication = null,
                    role = Role.RadioButton) { onPick(id) }
                .semantics { contentDescription = said }
                .drawBehind {
                    // The picture it shows now: a rounded box round it, as an app being moved has on the grid.
                    if (chosen) {
                        val w = 2.25.dp.toPx()
                        val inset = 3.dp.toPx() + w / 2
                        drawRoundRect(Color.Black, Offset(inset, inset), Size(size.width - 2 * inset, size.height - 2 * inset),
                            CornerRadius(12.dp.toPx()), style = Stroke(w))
                    }
                },
                contentAlignment = Alignment.Center) {
                pictures[id]?.let { Image(it, null, Modifier.size(Space.Tile), filterQuality = FilterQuality.High) }
            }
        }
        // A short last row keeps its places, so its pictures sit under the ones above.
        repeat(PER_ROW - ids.size) { Spacer(Modifier.weight(1f)) }
    }
}

@StringRes
private fun sectionName(name: String): Int = when (name) {
    SUGGESTED -> R.string.icons_suggested
    "Talk" -> R.string.group_talk
    "Everyday" -> R.string.group_everyday
    "Listen & watch" -> R.string.group_listen
    "Read & learn" -> R.string.group_read
    "Travel" -> R.string.group_travel
    "Money & shopping" -> R.string.group_money
    "Home & life" -> R.string.group_home
    "Work & tools" -> R.string.group_work
    "Games & fun" -> R.string.group_games
    "Nature & weather" -> R.string.group_nature
    "Health & fitness" -> R.string.group_health
    "Faith" -> R.string.group_faith
    else -> R.string.group_logos
}
