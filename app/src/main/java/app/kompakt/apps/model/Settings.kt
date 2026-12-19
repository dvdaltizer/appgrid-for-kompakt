package app.kompakt.apps.model

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** What the user chose, kept on the phone only. Compose state, so the grid follows each change at once. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** Apps across the grid: 3 to 6. */
    var columns by mutableIntStateOf(prefs.getInt("columns", 4).coerceIn(MIN_COLUMNS, MAX_COLUMNS))
        private set
    /** Rows down the grid, or null to fill the page with as many as fit (the default). */
    var rows by mutableStateOf(prefs.getInt("rows", 0).takeIf { it > 0 })
        private set
    /** Names under the icons. */
    var names by mutableStateOf(prefs.getBoolean("names", true))
        private set
    /** The user's own order (keys), or null for A to Z. The own order is kept while A to Z is chosen. */
    var ownOrder by mutableStateOf(prefs.getString("own", null)?.split('\n')?.filter { it.isNotEmpty() })
        private set
    var useOwnOrder by mutableStateOf(prefs.getBoolean("useOwn", false))
        private set
    var hidden by mutableStateOf(prefs.getStringSet("hidden", emptySet())!!.toSet())
        private set
    /**
     * Apps whose icon shows today's date. Null until the user picks: then every calendar ([Catalog.isCalendar]) does,
     * so a calendar installed later gets the date too.
     */
    var dates by mutableStateOf(prefs.getStringSet("dates", null)?.toSet())
        private set

    /** Line icons: apps whose icon has colour show a line drawing instead ([LineIcons.automatic]). */
    var lineIcons by mutableStateOf(prefs.getBoolean("lineIcons", false))
        private set
    /**
     * The picture chosen for an app with Change icon, by its key: a [LineIcons] id. Today's date isn't kept here but in
     * [dates], so Settings › Today's date and Change icon say the same.
     */
    var icons by mutableStateOf(prefs.getString("icons", null).orEmpty().lines().mapNotNull { line ->
        line.split('\t').takeIf { it.size == 2 && it[0].isNotEmpty() && it[1].isNotEmpty() }?.let { it[0] to it[1] }
    }.toMap())
        private set

    /** Apps that show no badge, by the user's choice. Every other app shows how many notifications it has waiting. */
    var badgesOff by mutableStateOf(prefs.getStringSet("badgesOff", emptySet())!!.toSet())
        private set

    init {
        // 0.6.0 and 0.7.0 had a switch that showed the apps MuditaOS hides. They're never shown now: what it saved goes.
        if (prefs.contains("androidApps")) prefs.edit().remove("androidApps").apply()
    }

    /**
     * Names the user gave apps, by key. The app's own name is kept too ([AppItem.original]), so Line icons and the
     * calendar's date still know it.
     */
    var labels by mutableStateOf(prefs.getString("labels", null).orEmpty().lines().mapNotNull { line ->
        line.split('\t').takeIf { it.size == 2 && it[0].isNotEmpty() && it[1].isNotBlank() }?.let { it[0] to it[1] }
    }.toMap())
        private set

    fun chooseRows(n: Int?) { rows = n?.takeIf { it > 0 }; prefs.edit().putInt("rows", rows ?: 0).apply() }

    /** [app]'s name from now on; blank, or its own name, gives it its own name back. */
    fun rename(app: AppItem, name: String) {
        val clean = name.replace(Regex("\\s+"), " ").trim().take(MAX_NAME)
        labels = if (clean.isEmpty() || clean == app.original) labels - app.key else labels + (app.key to clean)
        prefs.edit().putString("labels", labels.entries.joinToString("\n") { "${it.key}\t${it.value}" }).apply()
    }

    /** [apps] with the names the user gave them, A to Z again by those names. */
    fun named(apps: List<AppItem>): List<AppItem> =
        if (labels.isEmpty()) apps else Catalog.alphabetical(apps.map { a -> labels[a.key]?.let { a.copy(label = it) } ?: a })

    fun chooseColumns(n: Int) { columns = n.coerceIn(MIN_COLUMNS, MAX_COLUMNS); prefs.edit().putInt("columns", columns).apply() }
    fun showNames(on: Boolean) { names = on; prefs.edit().putBoolean("names", on).apply() }

    fun chooseOwnOrder(on: Boolean) { useOwnOrder = on; prefs.edit().putBoolean("useOwn", on).apply() }
    fun saveOwnOrder(keys: List<String>) {
        ownOrder = keys; useOwnOrder = true
        prefs.edit().putString("own", keys.joinToString("\n")).putBoolean("useOwn", true).apply()
    }
    /** The order the grid uses now: the user's own, or null for A to Z. */
    val order: List<String>? get() = if (useOwnOrder) ownOrder.orEmpty() else null

    fun setHidden(key: String, hide: Boolean) {
        hidden = if (hide) hidden + key else hidden - key
        prefs.edit().putStringSet("hidden", hidden).apply()
    }

    fun setBadge(key: String, on: Boolean) {
        badgesOff = if (on) badgesOff - key else badgesOff + key
        prefs.edit().putStringSet("badgesOff", badgesOff).apply()
    }

    fun showsDate(app: AppItem) = dates?.contains(app.key) ?: Catalog.isCalendar(app)


    fun showLineIcons(on: Boolean) { lineIcons = on; prefs.edit().putBoolean("lineIcons", on).apply() }

    /** [app]'s picture from now on: [id] is a [LineIcons] id; [LineIcons.DATE] turns today's date on for it. */
    fun chooseIcon(app: AppItem, id: String, all: List<AppItem>) {
        val dated = id == LineIcons.DATE
        if (showsDate(app) != dated) setDate(app, dated, all)
        icons = if (dated) icons - app.key else icons + (app.key to id)
        prefs.edit().putString("icons", icons.entries.joinToString("\n") { "${it.key}\t${it.value}" }).apply()
    }

    /** Turns the date on or off for one app; the first time, the calendars found so far become the user's own list. */
    fun setDate(app: AppItem, on: Boolean, all: List<AppItem>) {
        val now = dates ?: all.filter { Catalog.isCalendar(it) }.mapTo(HashSet()) { it.key }
        dates = if (on) now + app.key else now - app.key
        prefs.edit().putStringSet("dates", dates).apply()
    }

    companion object {
        const val MIN_COLUMNS = 3
        const val MAX_COLUMNS = 6
        /** The longest name an app can be given: about two lines under a tile three across. */
        const val MAX_NAME = 30
    }
}
