package app.kompakt.apps.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import app.kompakt.apps.model.AppItem
import app.kompakt.apps.model.AppsModel
import app.kompakt.apps.model.Badges
import app.kompakt.apps.model.Catalog
import app.kompakt.apps.model.Icons
import app.kompakt.apps.model.LineIcons
import androidx.compose.ui.platform.LocalContext
import kotlin.math.roundToInt
import androidx.compose.ui.res.stringResource
import app.kompakt.apps.R

/** What the app does to the phone: open an app, its page in Android's settings, or Android's Notification access. */
interface Actions {
    fun open(app: AppItem)
    fun appInfo(app: AppItem)
    fun uninstall(app: AppItem)
    fun notificationAccess()
}

/** The grid, and Settings behind the sliders. Screens stack; ← and the phone's back key go back one. */
@Composable
fun AppGrid(model: AppsModel, actions: Actions) {
    val s = model.settings
    var stack by rememberSaveable { mutableStateOf(listOf(GRID)) }
    var page by rememberSaveable { mutableIntStateOf(0) }
    var moving by rememberSaveable { mutableStateOf<String?>(null) }
    var holding by rememberSaveable { mutableStateOf<String?>(null) }
    // Badges is asking whether to clear every notification.
    var asking by rememberSaveable { mutableStateOf(false) }
    // Each screen in the stack keeps its lists' places, so ← from a document lands on the page of About it was opened
    // from. A screen that's left forgets its place: opened again, it starts at the top.
    val places = rememberSaveableStateHolder()
    fun go(screen: String) { stack = stack + screen }
    fun back() { places.removeState(stack.last()); stack = stack.dropLast(1); asking = false }

    LaunchedEffect(model) {
        // Opened again from the home screen: the first page of the grid, as a launcher's app screen does.
        var first = true
        model.home.collect { if (first) first = false else { stack.forEach(places::removeState); stack = listOf(GRID); page = 0; moving = null; holding = null; asking = false } }
    }

    // The tile's size in pixels: from the screen's width, and from its height too when the user chose the rows.
    val density = LocalDensity.current
    val config = LocalConfiguration.current
    val area = model.gridArea ?: (config.screenWidthDp.toFloat() to config.screenHeightDp - 36f - BAR - GRID_TOP)
    val px = (gridSpec(area.first, area.second, s.columns, s.names, density.fontScale, s.rows).tile * density.density).roundToInt()
    // Read again when Android apps is turned on or off: the apps MuditaOS hides come and go as one.
    LaunchedEffect(px) { model.refresh(px) }
    // Line icons turned on or off: work out what each app shows with them.
    LaunchedEffect(s.lineIcons) { model.refreshLineIcons() }
    val context = LocalContext.current

    // With the names the user gave apps, A to Z by those.
    val all = remember(model.apps, s.labels) { model.apps?.let(s::named) } ?: return Box(Modifier.fillMaxSize())
    val shown = Catalog.ordered(all, s.order).filter { it.key !in s.hidden }

    places.SaveableStateProvider(stack.last()) { when (stack.last()) {
        GRID -> Box(Modifier.fillMaxSize()) {
            val day = model.today.dayOfMonth
            val dated = all.filter { s.showsDate(it) }.mapTo(HashSet()) { it.key }
            val date = remember(px, day) { Icons.date(px, day) }
            // Read here and not above, so a notification that arrives while Settings is open composes nothing.
            val waiting = Badges.counts
            val items = remember(shown, model.pictures, dated, date, waiting, s.badgesOff, s.icons, s.lineIcons, model.auto, px) {
                shown.map {
                    val picture = when (val id = model.pictureOf(it)) {
                        LineIcons.DATE -> date
                        LineIcons.OWN -> model.pictures[it.key]
                        else -> LineIcons.tile(context, id, it.label, px)
                    }
                    GridApp(it.key, it.label, picture, it.key in dated, badge = if (it.key in s.badgesOff) 0 else waiting[it.pkg] ?: 0)
                }
            }
            GridScreen(items, s.columns, s.names, page, { page = it }, moving,
                onOpen = { key -> all.firstOrNull { it.key == key }?.let(actions::open) },
                onHold = { holding = it },
                onPlace = { to ->
                    val key = moving
                    moving = null
                    if (key != null && shown.indexOfFirst { it.key == key } != to) {
                        s.saveOwnOrder(Catalog.moved(shown.map { it.key }, all.filter { it.key in s.hidden }.map { it.key }, key, to))
                    }
                },
                onStopMoving = { moving = null },
                onSettings = { go(SETTINGS) },
                onMeasured = { w, h -> model.gridArea = w to h }, rows = s.rows)
            val app = all.firstOrNull { it.key == holding }
            // Clear notifications only while its badge shows; Uninstall only for an app that didn't come with the phone.
            val hasBadge = app != null && app.key !in s.badgesOff && (waiting[app.pkg] ?: 0) > 0
            if (app != null) Sheet(app.label, onDismiss = { holding = null }, tight = hasBadge && app.removable) {
                BigButton(stringResource(R.string.move)) { moving = app.key; holding = null }
                BigButton(stringResource(R.string.change_icon)) { holding = null; go(ICON + app.key) }
                BigButton(stringResource(R.string.rename)) { holding = null; go(RENAME + app.key) }
                if (hasBadge) BigButton(stringResource(R.string.clear_notifications)) { Badges.clear(app.pkg); holding = null }
                BigButton(stringResource(R.string.hide)) { s.setHidden(app.key, true); holding = null }
                BigButton(stringResource(R.string.app_info)) { holding = null; actions.appInfo(app) }
                if (app.removable) BigButton(stringResource(R.string.uninstall)) { holding = null; actions.uninstall(app) }
                BigButton(stringResource(R.string.cancel), filled = true) { holding = null }
            }
        }
        SETTINGS -> SettingsScreen(model, all, shown.size, onBack = ::back, go = ::go)
        SIZE -> GridSizeScreen(model, onBack = ::back)
        ORDER -> OrderScreen(model, all, shown, onBack = ::back)
        DATES -> AppSwitchesScreen(model, stringResource(R.string.todays_date), all, isOn = { s.showsDate(it) }, onChange = { app, on -> s.setDate(app, on, all) }, onBack = ::back)
        BADGES -> BadgesScreen(model, all, asking, onAsk = { asking = it }, onAccess = actions::notificationAccess, onBack = ::back, go = ::go)
        BADGE_APPS -> AppSwitchesScreen(model, stringResource(R.string.apps_with_badges), all, isOn = { it.key !in s.badgesOff }, onChange = { app, on -> s.setBadge(app.key, on) }, onBack = ::back)
        SHOWN -> AppSwitchesScreen(model, stringResource(R.string.show_apps), all, isOn = { it.key !in s.hidden }, onChange = { app, on -> s.setHidden(app.key, !on) }, onBack = ::back)
        ABOUT -> AboutScreen(onBack = ::back, go = ::go)
        COFFEE -> CoffeeScreen(onBack = ::back)
        else -> {
            val top = stack.last()
            // Change icon, for an app by its key; or a document from About, by its name.
            val app = if (top.startsWith(ICON)) all.firstOrNull { it.key == top.removePrefix(ICON) } else null
            val renaming = if (top.startsWith(RENAME)) all.firstOrNull { it.key == top.removePrefix(RENAME) } else null
            val document = Document.entries.firstOrNull { top == DOC + it.name }
            when {
                renaming != null -> RenameScreen(renaming, onSave = { name -> s.rename(renaming, name); back() }, onBack = ::back)
                app != null -> IconScreen(model, app, current = model.pictureOf(app),
                    onPick = { id -> s.chooseIcon(app, id, all); back() }, onBack = ::back)
                document != null -> DocumentScreen(document, onBack = ::back)
                else -> Box(Modifier.fillMaxSize())
            }
        }
    } }

    BackHandler(enabled = holding != null || moving != null || asking || stack.size > 1) {
        when {
            asking -> asking = false
            holding != null -> holding = null
            moving != null -> moving = null
            else -> back()
        }
    }
}

const val GRID = "grid"
const val SETTINGS = "settings"
const val SIZE = "size"
const val ORDER = "order"
const val DATES = "dates"
const val SHOWN = "shown"
const val BADGES = "badges"
const val BADGE_APPS = "badgeApps"
const val ABOUT = "about"
/** Change icon: [ICON] and the app's key. */
const val ICON = "icon:"
/** Rename: [RENAME] and the app's key. */
const val RENAME = "rename:"
