package app.kompakt.apps.model

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * The apps and their pictures, for the life of the process (so turning the phone or reopening the app doesn't read
 * every app again). Everything here is Compose state that only changes when something really did: an unchanged list
 * and the same pictures compare equal, so coming back to the app draws nothing new.
 */
class AppsModel(context: Context) {
    private val context = context.applicationContext
    val settings = Settings(this.context)

    /** Every app on the app screen, A to Z; null until first read. */
    var apps by mutableStateOf<List<AppItem>?>(null)
        private set
    /**
     * How many of the phone's apps MuditaOS keeps off its own app screen, whether or not they show here now: none on
     * any other phone. Settings offers Android apps only when there are some.
     */
    var kept by mutableIntStateOf(0)
        private set
    /** Each app's icon at the grid's size. */
    var pictures by mutableStateOf<Map<String, Bitmap>>(emptyMap())
        private set
    var today by mutableStateOf(LocalDate.now())
        private set
    /** What each app shows with Line icons on, when nobody chose for it ([LineIcons.automatic]); empty while it's off. */
    var auto by mutableStateOf<Map<String, String>>(emptyMap())
        private set

    /** The grid's last size in dp, for Settings to say how many apps fit a page. Not state: nothing redraws by it. */
    var gridArea: Pair<Float, Float>? = null

    /** Asks the screen to go back to the grid's first page (the app was opened again from the home screen). */
    val home = MutableStateFlow(0)

    private val reading = Mutex()
    /** The grid's icon size last asked for. */
    private var px = 0

    /** Reads the apps again at the size last used (an app was installed or removed). */
    suspend fun refreshAgain() { if (px > 0) refresh(px) }

    /** Reads the apps and draws their icons [px] across, off the main thread, then shows them all at once. */
    suspend fun refresh(px: Int) = reading.withLock {
        if (px <= 0) return@withLock
        this.px = px
        val found = withContext(Dispatchers.IO) { Catalog.load(context) }
        val list = found.apps
        val icons = withContext(Dispatchers.IO) { list.associate { it.key to Icons.icon(context, it, px) } }
        val picks = if (settings.lineIcons) withContext(Dispatchers.IO) { automatic(list, icons, px) } else emptyMap()
        // All at once, so the grid draws once.
        apps = list
        kept = found.kept
        pictures = icons
        auto = picks
        withContext(Dispatchers.IO) { Icons.forget(context, list) }
    }

    /**
     * The picture [app] shows, as a [LineIcons] id: today's date, else the one chosen for it with Change icon, else with
     * Line icons on the one picked for it, else its own icon.
     */
    fun pictureOf(app: AppItem): String = when {
        settings.showsDate(app) -> LineIcons.DATE
        else -> settings.icons[app.key]?.takeIf { LineIcons.known(context, it) }
            ?: if (settings.lineIcons) auto[app.key] ?: LineIcons.OWN else LineIcons.OWN
    }

    /** Line icons was turned on or off: what each app shows with it, worked out off the main thread. */
    suspend fun refreshLineIcons() = reading.withLock {
        val list = apps ?: return@withLock
        auto = if (settings.lineIcons && px > 0) withContext(Dispatchers.IO) { automatic(list, pictures, px) } else emptyMap()
    }

    /** Each app's automatic picture, with the drawings drawn ahead at the grid's size, so the grid draws them at once. */
    private fun automatic(list: List<AppItem>, icons: Map<String, Bitmap>, px: Int): Map<String, String> =
        list.associate { app ->
            val id = LineIcons.automatic(context, app, icons[app.key])
            if (id != LineIcons.OWN) LineIcons.tile(context, id, app.label, px)
            app.key to id
        }

    /** Icons at another size (a settings row's), drawn off the main thread. */
    suspend fun icons(px: Int): Map<String, Bitmap> = withContext(Dispatchers.IO) {
        apps.orEmpty().associate { it.key to Icons.icon(context, it, px) }
    }

    fun checkDate() { today = LocalDate.now() }

    companion object {
        @Volatile private var made: AppsModel? = null
        fun get(context: Context): AppsModel = made ?: synchronized(this) { made ?: AppsModel(context).also { made = it } }
    }
}
