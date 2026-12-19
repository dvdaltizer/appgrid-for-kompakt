package app.kompakt.apps.model

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.service.notification.NotificationListenerService
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.kompakt.apps.BadgeListener
import org.json.JSONArray
import java.security.MessageDigest

/**
 * Which notifications are waiting, by the rules the badges go by. Plain Kotlin, so the rules can be tested.
 *
 * A notification counts while it's on the phone. MuditaOS K 2.0's Notification Inbox takes most of them off the moment
 * they arrive (it captures a notification by clearing it), so one taken off by a listener goes on counting: it's
 * [kept] until its badge has been seen ([seen]: the user had App Grid open and left it). Nothing tells App Grid that
 * a notification was read in the inbox or in its app opened from the home screen, so a badge kept any longer would
 * sit there for good (0.6.0 did, and a review said so). One the app or the user takes off is dealt with, and stops
 * counting.
 * A notification posted again under the same key (a second message in the same conversation) still counts once.
 */
class BadgeBook(kept: Map<String, String> = emptyMap()) {
    /** On the phone now: the notification's key to its app's package. */
    private val showing = HashMap<String, String>()
    /** Taken off by a listener and not looked at since, oldest first. */
    private val kept = LinkedHashMap(kept)

    /** The listener has just connected and read what's on the phone: [now] replaces what was thought to be showing. */
    fun connected(now: Map<String, String>) {
        showing.clear()
        showing.putAll(now)
        now.keys.forEach(kept::remove)
    }

    /** A notification arrived or changed. [counts] is false for the kinds that get no badge (see [BadgeListener]). */
    fun posted(key: String, pkg: String, counts: Boolean) {
        kept.remove(key)
        if (counts) showing[key] = pkg else showing.remove(key)
    }

    /** A notification left the phone; [taken] when a listener (the inbox) took it rather than its app or the user. */
    fun removed(key: String, taken: Boolean) {
        val pkg = showing.remove(key) ?: return
        if (!taken) return
        kept[key] = pkg
        // An app nobody opens from the grid mustn't grow this without end: the oldest go first.
        while (kept.size > MOST_KEPT) kept.remove(kept.keys.first())
    }

    /** The app was opened from the grid: what the inbox took from it has been seen. */
    fun opened(pkg: String) { kept.values.removeAll { it == pkg } }

    /** The user had App Grid open and has left it: every badge for what the inbox took has been seen, and goes. */
    fun seen() { kept.clear() }

    fun forgetAll() { showing.clear(); kept.clear() }

    /**
     * The user cleared [pkg]'s notifications, or everyone's when it's null. They stop counting at once, and when the
     * phone then says each one has gone it finds nothing to keep (so a clear isn't mistaken for the inbox taking it).
     */
    fun cleared(pkg: String?) {
        if (pkg == null) { forgetAll(); return }
        showing.values.removeAll { it == pkg }
        kept.values.removeAll { it == pkg }
    }

    /** How many are waiting for each app (its package). */
    fun counts(): Map<String, Int> = (showing.values + kept.values).groupingBy { it }.eachCount()

    fun kept(): Map<String, String> = kept

    companion object {
        const val MOST_KEPT = 300
    }
}

/**
 * The badges' numbers, for the life of the process: [BadgeListener] writes them as notifications come and go, and the
 * grid draws them. Everything runs on the main thread (a listener's calls arrive there). [counts] is Compose state
 * that changes only when a number does, so a notification that changes nothing draws nothing.
 *
 * Only a notification's app and a scrambled code made from its key ([id]) are ever kept or saved, never what it
 * says. The key itself isn't kept: it carries the tag its app chose, which can name a conversation.
 */
object Badges {
    /** Notifications waiting, by package. */
    var counts by mutableStateOf<Map<String, Int>>(emptyMap())
        private set
    /** Whether the phone lets App Grid see notifications (Android's Notification access), as last checked. */
    var allowed by mutableStateOf(false)
        private set

    private var book = BadgeBook()
    private var prefs: SharedPreferences? = null
    private var saved: Map<String, String> = emptyMap()
    private var listening = false
    /** The listener while it's connected, to clear notifications through. */
    private var listener: java.lang.ref.WeakReference<BadgeListener>? = null

    /** Reads what the inbox took before the process last ended. Once; later calls do nothing. */
    fun load(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences("badges", Context.MODE_PRIVATE)
        prefs = p
        val kept = LinkedHashMap<String, String>()
        runCatching {
            val list = JSONArray(p.getString("kept", "[]"))
            // 0.2.0 saved the keys as Android gives them ("0|package|id|tag|uid"): scrambled here, once.
            for (i in 0 until list.length() - 1 step 2) kept[list.getString(i).let { if ('|' in it) id(it) else it }] = list.getString(i + 1)
        }
        saved = kept
        book = BadgeBook(kept)
        counts = book.counts()
        if ('|' in p.getString("kept", "").orEmpty()) save(kept)
    }

    /**
     * What a notification is told apart by: a code scrambled from its key (SHA-256, the first 16 hex figures), so the
     * same notification always gets the same one and nothing of the key can be read back.
     */
    fun id(key: String): String = MessageDigest.getInstance("SHA-256").digest(key.toByteArray())
        .take(8).joinToString("") { "%02x".format(it) }

    /** The listener connected. [now] is what's on the phone, or null if Android couldn't hand it over. */
    fun listening(now: Map<String, String>?, by: BadgeListener? = null) {
        listening = true
        listener = by?.let { java.lang.ref.WeakReference(it) }
        if (now != null) change { connected(now) }
    }

    fun notListening() { listening = false; listener = null }

    /**
     * Clears [pkg]'s notifications, or every app's when it's null: those still on the phone are taken off through the
     * listener (only the kinds a badge counts), and what the inbox took is forgotten, so the badges go.
     */
    fun clear(pkg: String?) {
        listener?.get()?.clear(pkg)
        change { cleared(pkg) }
    }

    fun posted(key: String, pkg: String, counts: Boolean) = change { posted(key, pkg, counts) }
    fun removed(key: String, taken: Boolean) = change { removed(key, taken) }
    fun opened(pkg: String) = change { opened(pkg) }
    fun seen() = change { seen() }

    /**
     * Looks up whether App Grid may still see notifications (it's turned on and off in Android's settings, away from
     * the app). Without it there's nothing to count, so nothing is left showing. With it, a listener the phone
     * stopped (the Kompakt closes background apps and won't restart them until they're opened) is asked for again.
     */
    fun checkAccess(context: Context) {
        load(context)
        val me = ComponentName(context, BadgeListener::class.java)
        val on = runCatching { context.getSystemService(NotificationManager::class.java).isNotificationListenerAccessGranted(me) }
            .getOrDefault(false)
        allowed = on
        if (!on) change { forgetAll() }
        else if (!listening) runCatching { NotificationListenerService.requestRebind(me) }
    }

    private inline fun change(what: BadgeBook.() -> Unit) {
        book.what()
        counts = book.counts()
        val kept = book.kept()
        if (kept == saved) return
        saved = LinkedHashMap(kept)
        save(kept)
    }

    private fun save(kept: Map<String, String>) {
        val list = JSONArray()
        for ((id, pkg) in kept) { list.put(id); list.put(pkg) }
        prefs?.edit()?.putString("kept", list.toString())?.apply()
    }
}
