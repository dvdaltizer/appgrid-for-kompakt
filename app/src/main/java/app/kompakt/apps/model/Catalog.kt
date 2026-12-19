package app.kompakt.apps.model

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Build
import java.text.Collator

/**
 * An app on the phone's app screen: one launcher entry ([key] is its package and activity, so an app with two entries,
 * like a phone with its contacts, shows both). [updated] changes when the app is updated, so its icon is drawn again.
 */
/** [removable]: the user can uninstall it (it didn't come with the phone). */
data class AppItem(val key: String, val pkg: String, val cls: String, val label: String, val updated: Long, val original: String = label,
                   val removable: Boolean = false)

/** Which apps the phone has, in the order the grid shows them. */
object Catalog {
    /** What [load] found: the apps to show, and how many of the phone's apps MuditaOS keeps off its own app screen. */
    class Found(val apps: List<AppItem>, val kept: Int)

    /**
     * Every app the launcher shows, but this one. On a Mudita phone the apps MuditaOS keeps off its own app screen
     * ([muditaHides]) are left out too, always: people choose that phone to have less on it, and nobody who
     * opens a grid of their apps asked to be shown Android's own search, gallery or web view.
     */
    fun load(context: Context): Found {
        val pm = context.packageManager
        val found = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        val mudita = isMudita(Build.DISPLAY, Build.MODEL, found.mapNotNull { it.activityInfo?.packageName })
        val kept = HashSet<String>()
        val apps = found.mapNotNull { r ->
            val ai = r.activityInfo ?: return@mapNotNull null
            if (ai.packageName == context.packageName) return@mapNotNull null
            val key = "${ai.packageName}/${ai.name}"
            val system = (ai.applicationInfo?.flags ?: 0) and ApplicationInfo.FLAG_SYSTEM != 0
            if (mudita && muditaHides(ai.packageName, system)) {
                kept += key
                return@mapNotNull null
            }
            val updated = runCatching { pm.getPackageInfo(ai.packageName, 0).lastUpdateTime }.getOrDefault(0L)
            val label = r.loadLabel(pm).toString().trim()
            AppItem(key, ai.packageName, ai.name, label, updated, removable = !system)
        }.distinctBy { it.key }.let(::alphabetical)
        return Found(apps, kept.size)
    }

    /**
     * A phone that runs MuditaOS: by what the system calls itself ("MuditaOS K 2.0.0" on a "Kompakt"), or by Mudita's
     * launcher being among its apps. On any other phone Android's clock, files and gallery are the phone's real apps,
     * and nothing is left out.
     */
    fun isMudita(display: String?, model: String?, packages: Collection<String>): Boolean =
        display.orEmpty().startsWith("MuditaOS", ignoreCase = true) || model.equals("Kompakt", ignoreCase = true) ||
            packages.any { it.startsWith(MUDITA_LAUNCHER) }

    /**
     * Whether MuditaOS keeps [pkg] off its app screen. It's on the launcher's own list ([MUDITA_HIDES]), or it's a
     * launcher of Mudita's, or it came with the system ([system]) and is neither Mudita's own nor Settings. That last
     * rule is for a later MuditaOS that brings an Android app the list doesn't know: on 2.0.0 every such app is on the
     * list already, so there it changes nothing.
     */
    fun muditaHides(pkg: String, system: Boolean): Boolean =
        pkg in MUDITA_HIDES || pkg.startsWith(MUDITA_LAUNCHER) ||
            (system && !pkg.startsWith("com.mudita.") && pkg != "com.android.settings")

    private const val MUDITA_LAUNCHER = "com.mudita.launcher"

    /**
     * The apps MuditaOS's app screen never lists, read out of its launcher (Kalm Launcher 1.1.0, MuditaOS K 2.0.0;
     * the launcher also skips itself): Android's own calendar, clock, gallery, files, FM radio, search and web view,
     * the chip maker's test tools, and three of Mudita's that are reached another way.
     */
    private val MUDITA_HIDES = setOf(
        "com.mudita.contacts", "at.bitfire.davdroid.mudita", "com.mudita.launcher",
        "com.android.calendar", "com.android.deskclock", "com.android.dreams.basic", "com.android.gallery3d",
        "com.android.musicfx", "com.android.webview", "org.chromium.webview_shell", "com.android.documentsui",
        "com.android.fmradio", "com.mediatek.gnss.nonframeworklbs", "com.phdtaui.mainactivity", "com.android.stk",
        "com.android.quicksearchbox", "com.debug.loggerui")

    /** A to Z as people read it: case and accents don't count, so "eBay" sits among the E's. */
    fun alphabetical(apps: List<AppItem>): List<AppItem> {
        val collator = Collator.getInstance().apply { strength = Collator.PRIMARY }
        return apps.sortedWith { a, b -> collator.compare(a.label, b.label).takeIf { it != 0 } ?: a.key.compareTo(b.key) }
    }

    /** A calendar, by its package or its name (Mudita's Calendar, Datebook, Google Calendar, an agenda or planner). */
    fun isCalendar(app: AppItem): Boolean =
        app.pkg.contains("calendar", ignoreCase = true) || CALENDAR.containsMatchIn(app.original)

    private val CALENDAR = Regex("(?i)calend|kalend|datebook|agenda|planner")

    /**
     * The grid's order: A to Z, or the user's own, where apps they haven't placed (new installs) come after the ones
     * they have, A to Z among themselves, so nothing already placed moves.
     */
    fun ordered(apps: List<AppItem>, own: List<String>?): List<AppItem> {
        if (own == null) return apps
        val byKey = apps.associateBy { it.key }
        val placed = own.mapNotNull { byKey[it] }
        val placedKeys = placed.mapTo(HashSet()) { it.key }
        return placed + apps.filter { it.key !in placedKeys }
    }

    /**
     * [shown] with [key] taken out and put in at [to] (where the user tapped: the app there moves along one), then the
     * hidden ones after them, so they keep a place for when they're shown again.
     */
    fun moved(shown: List<String>, hidden: List<String>, key: String, to: Int): List<String> {
        val rest = shown.filter { it != key }.toMutableList()
        rest.add(to.coerceIn(0, rest.size), key)
        return rest + hidden.filter { it !in rest }
    }
}
