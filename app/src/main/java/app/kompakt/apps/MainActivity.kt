package app.kompakt.apps

import android.app.ActivityOptions
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import app.kompakt.apps.model.AppItem
import app.kompakt.apps.model.AppsModel
import app.kompakt.apps.model.Badges
import app.kompakt.apps.ui.Actions
import app.kompakt.apps.ui.AppGrid
import com.mudita.mmd.ThemeMMD
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity(), Actions {
    private val model by lazy { AppsModel.get(this) }

    /** An app installed, updated or removed while the grid is open: read the apps again. */
    private val packages = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) { refresh() }
    }


    /** Midnight, or the clock or time zone changed: the calendars' icons show the new day. */
    private val clock = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) { model.checkDate() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ThemeMMD { AppGrid(model, this) } }
        holdFirstDraw()
    }

    /**
     * On a cold start the apps and their icons take a moment to read. Until they're in, nothing is drawn (the window
     * stays as it opened), so the panel goes straight to the full grid rather than to a blank page first. Three
     * seconds at most, whatever happens.
     */
    private fun holdFirstDraw() {
        if (model.apps != null) return
        val content = findViewById<View>(android.R.id.content)
        val since = SystemClock.uptimeMillis()
        content.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                val go = model.apps != null || SystemClock.uptimeMillis() - since > 3_000
                if (go) content.viewTreeObserver.removeOnPreDrawListener(this)
                return go
            }
        })
    }

    override fun onStart() {
        super.onStart()
        ContextCompat.registerReceiver(this, packages, IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }, ContextCompat.RECEIVER_NOT_EXPORTED)
        ContextCompat.registerReceiver(this, clock, IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }, ContextCompat.RECEIVER_NOT_EXPORTED)
        // Anything installed or removed while away, the day, and whether badges are still allowed: unchanged, they
        // draw nothing.
        model.checkDate()
        Badges.checkAccess(this)
        refresh()
    }

    override fun onStop() {
        // The badges for what the inbox took have been seen now. They go once the grid is out of sight, so leaving
        // draws nothing; what's still on the phone goes on counting.
        Badges.seen()
        unregisterReceiver(packages)
        unregisterReceiver(clock)
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN) model.home.value++
    }

    private fun refresh() { lifecycleScope.launch { model.refreshAgain() } }

    override fun open(app: AppItem) {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(ComponentName(app.pkg, app.cls))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        // No slide or fade: on E Ink each frame of one is a redraw.
        val still = ActivityOptions.makeCustomAnimation(this, 0, 0).toBundle()
        runCatching { startActivity(intent, still) }.onFailure { refresh() }
    }

    /** Android's Notification access: App Grid's own page there, or the list of apps where there's no such page. */
    override fun notificationAccess() {
        val me = ComponentName(this, BadgeListener::class.java).flattenToString()
        val pages = listOfNotNull(
            if (Build.VERSION.SDK_INT >= 30) Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, me) else null,
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        for (page in pages) if (runCatching { startActivity(page) }.isSuccess) return
    }

    /** Android's own Uninstall, which asks to be sure. The grid reads the apps again when it's gone. */
    override fun uninstall(app: AppItem) {
        val intent = Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.pkg, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { startActivity(intent) }
    }

    override fun appInfo(app: AppItem) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", app.pkg, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (packageManager.resolveActivity(intent, 0) != null) runCatching { startActivity(intent) }
    }
}
