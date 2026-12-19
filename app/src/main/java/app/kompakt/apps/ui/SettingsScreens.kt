package app.kompakt.apps.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import app.kompakt.apps.model.AppItem
import app.kompakt.apps.model.AppsModel
import app.kompakt.apps.model.Badges
import app.kompakt.apps.model.Settings
import kotlin.math.roundToInt
import androidx.compose.ui.res.stringResource
import app.kompakt.apps.R
import androidx.compose.ui.res.pluralStringResource

/** The grid's page as last measured, or the screen less the status bar and the bottom bar until then. */
@Composable
private fun gridArea(model: AppsModel): Pair<Float, Float> {
    val config = LocalConfiguration.current
    return model.gridArea ?: (config.screenWidthDp.toFloat() to config.screenHeightDp - 36f - BAR - GRID_TOP)
}

/** Settings, as Mudita's: one-line rows in the order they're needed, each opening its own screen. */
@Composable
fun SettingsScreen(model: AppsModel, all: List<AppItem>, shownCount: Int, onBack: () -> Unit, go: (String) -> Unit) {
    val s = model.settings
    val (w, h) = gridArea(model)
    val spec = gridSpec(w, h, s.columns, s.names, LocalDensity.current.fontScale, s.rows)
    val dated = all.filter { s.showsDate(it) }
    Column(Modifier.fillMaxSize()) {
        Header(stringResource(R.string.settings), onBack = onBack)
        PagedColumn(Modifier.weight(1f)) {
            item { ListRow(stringResource(R.string.grid), value = "${spec.columns} × ${spec.rows}", opens = true) { go(SIZE) } }
            item { ListRow(stringResource(R.string.order), value = stringResource(if (s.useOwnOrder) R.string.order_own else R.string.order_az), opens = true) { go(ORDER) } }
            item {
                ListRow(stringResource(R.string.todays_date), value = when (dated.size) {
                    0 -> stringResource(R.string.none)
                    1 -> dated[0].label
                    else -> pluralStringResource(R.plurals.apps, dated.size, dated.size)
                }, opens = true) { go(DATES) }
            }
            item {
                val on = all.size - all.count { it.key in s.badgesOff }
                ListRow(stringResource(R.string.badges), value = if (!Badges.allowed) stringResource(R.string.badges_off)
                    else if (on == all.size) stringResource(R.string.badges_on) else pluralStringResource(R.plurals.apps, on, on),
                    opens = true) { go(BADGES) }
            }
            item { ListRow(stringResource(R.string.show_apps), value = stringResource(R.string.count_of, shownCount, all.size), opens = true) { go(SHOWN) } }
            item { ListRow(stringResource(R.string.about), opens = true) { go(ABOUT) } }
        }
    }
}

/**
 * How many apps across, and how many down: as many as fill the page (the default), or a number of rows of the user's
 * own. Each choice says how many apps that puts on a page.
 */
@Composable
fun GridSizeScreen(model: AppsModel, onBack: () -> Unit) {
    val s = model.settings
    val (w, h) = gridArea(model)
    val scale = LocalDensity.current.fontScale
    val most = maxRows(w, h, s.columns, s.names, scale)
    val fill = gridSpec(w, h, s.columns, s.names, scale).rows
    Column(Modifier.fillMaxSize()) {
        Header(stringResource(R.string.grid), onBack = onBack)
        PagedColumn(Modifier.weight(1f), expectBar = true) {
            item("across") { Heading(stringResource(R.string.across)) }
            for (n in Settings.MIN_COLUMNS..Settings.MAX_COLUMNS) item(n) {
                val spec = gridSpec(w, h, n, s.names, scale, s.rows)
                ChoiceRow(n.toString(), selected = s.columns == n, value = stringResource(R.string.per_page, spec.perPage)) { s.chooseColumns(n) }
            }
            item("down") { Heading(stringResource(R.string.down)) }
            item("fill") {
                ChoiceRow(stringResource(R.string.rows_fill), selected = s.rows == null,
                    value = stringResource(R.string.per_page, fill * s.columns)) { s.chooseRows(null) }
            }
            for (r in 2..most) item("rows$r") {
                ChoiceRow(r.toString(), selected = s.rows != null && minOf(s.rows!!, most) == r,
                    value = stringResource(R.string.per_page, r * s.columns)) { s.chooseRows(r) }
            }
            // With the sizes, since names change how many rows each one fits; apart from them, since it isn't one of them.
            item {
                Column {
                    Spacer(Modifier.height(Space.Section))
                    SwitchRow(stringResource(R.string.names), checked = s.names) { s.showNames(it) }
                }
            }
            item { SwitchRow(stringResource(R.string.line_icons), checked = s.lineIcons) { s.showLineIcons(it) } }
        }
    }
}

/** A to Z, or the order the user made by moving apps. */
@Composable
fun OrderScreen(model: AppsModel, all: List<AppItem>, shown: List<AppItem>, onBack: () -> Unit) {
    val s = model.settings
    Column(Modifier.fillMaxSize()) {
        Header(stringResource(R.string.order), onBack = onBack)
        PagedColumn(Modifier.weight(1f)) {
            item { ChoiceRow(stringResource(R.string.order_az), selected = !s.useOwnOrder) { s.chooseOwnOrder(false) } }
            item {
                ChoiceRow(stringResource(R.string.order_own), selected = s.useOwnOrder) {
                    // The first time, your own order starts as A to Z.
                    if (s.ownOrder == null) s.saveOwnOrder(shown.map { it.key } + all.map { it.key }.filter { k -> shown.none { it.key == k } })
                    else s.chooseOwnOrder(true)
                }
            }
            item { Info(stringResource(R.string.order_note)) }
        }
    }
}

/**
 * Badges: the number of notifications an app has waiting, on its icon. They're on while App Grid has Android's
 * Notification access, which is turned on and off on Android's own screen; then each app can go without, and every
 * notification can be cleared at once. That asks first, in Mudita's sheet with Cancel in black; [asking] is kept by
 * the caller, so the phone's back key closes the sheet before the screen.
 */
@Composable
fun BadgesScreen(model: AppsModel, all: List<AppItem>, asking: Boolean, onAsk: (Boolean) -> Unit, onAccess: () -> Unit,
                 onBack: () -> Unit, go: (String) -> Unit) {
    val s = model.settings
    val allowed = Badges.allowed
    val on = all.size - all.count { it.key in s.badgesOff }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Header(stringResource(R.string.badges), onBack = onBack)
            PagedColumn(Modifier.weight(1f)) {
                item { ListRow(stringResource(R.string.notification_access), value = stringResource(if (allowed) R.string.access_on else R.string.access_off), opens = true, onClick = onAccess) }
                if (allowed) {
                    item { ListRow(stringResource(R.string.apps_row), value = if (on == all.size) stringResource(R.string.all) else stringResource(R.string.count_of, on, all.size), opens = true) { go(BADGE_APPS) } }
                    // Faded while nothing is waiting, rather than coming and going.
                    item {
                        val any = Badges.counts.isNotEmpty()
                        Box(Modifier.alpha(if (any) 1f else 0.3f)) {
                            ListRow(stringResource(R.string.clear_all), onClick = if (any) { { onAsk(true) } } else null)
                        }
                    }
                }
                else item { Info(stringResource(R.string.badges_note, stringResource(R.string.app_name))) }
            }
        }
        if (asking) Sheet(stringResource(R.string.clear_all_ask), if (model.kept > 0) stringResource(R.string.clear_all_inbox) else null,
            onDismiss = { onAsk(false) }) {
            BigButton(stringResource(R.string.clear)) { Badges.clear(null); onAsk(false) }
            BigButton(stringResource(R.string.cancel), filled = true) { onAsk(false) }
        }
    }
}

/**
 * Every app with a switch, as Mudita's App Layout: which show on the grid (Show apps), which show today's date, or
 * which have badges. [first] is a row of the screen's own before the apps.
 */
@Composable
fun AppSwitchesScreen(model: AppsModel, title: String, all: List<AppItem>, isOn: (AppItem) -> Boolean,
                      onChange: (AppItem, Boolean) -> Unit, first: (@Composable () -> Unit)? = null, onBack: () -> Unit) {
    val px = with(LocalDensity.current) { Space.Tile.toPx().roundToInt() }
    // The icons are read before the list shows, so it draws once with them in it.
    val icons by produceState<Map<String, Bitmap>?>(null, all, px) { value = model.icons(px) }
    Column(Modifier.fillMaxSize()) {
        Header(title, onBack = onBack)
        val ready = icons ?: return@Column
        PagedColumn(Modifier.weight(1f), expectBar = all.size > if (first == null) 6 else 5) {
            if (first != null) item("first") { first() }
            items(all, key = { it.key }) { app ->
                val picture = remember(ready[app.key]) { ready[app.key]?.asImageBitmap() }
                val drawn: (@Composable () -> Unit)? = picture?.let { p -> @Composable { Image(p, null, Modifier.fillMaxSize(), filterQuality = FilterQuality.High) } }
                SwitchRow(breakable(app.label), checked = isOn(app), picture = drawn) { onChange(app, it) }
            }
        }
    }
}

/**
 * A long name written as one word ("CompactCamera") may wrap where its words join, never in the middle of one: an
 * invisible break is put before each capital that follows a small letter.
 */
internal fun breakable(label: String) = label.replace(Regex("(?<=\\p{Ll})(?=\\p{Lu})"), "\u200B")
