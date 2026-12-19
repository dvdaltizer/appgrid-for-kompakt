package app.kompakt.apps

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.ResolveInfo
import androidx.test.core.app.ApplicationProvider
import app.kompakt.apps.model.Catalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowBuild

/**
 * The apps MuditaOS keeps off its own app screen stay off the grid too, until the user asks for them. The phone here is
 * the Kompakt as its own package manager listed it (MuditaOS K, read over adb on Oct 19, 2026, with 2.0's additions).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class HiddenAppsTest {
    /** What came with the phone and has an icon: Android's own and the chip maker's, which MuditaOS never lists. */
    private val android = listOf("com.android.calendar", "com.android.deskclock", "com.android.documentsui", "com.android.fmradio",
        "com.android.gallery3d", "com.android.quicksearchbox", "com.android.stk", "com.android.webview",
        "com.mediatek.gnss.nonframeworklbs", "com.phdtaui.mainactivity", "org.chromium.webview_shell")
    /** Mudita's own that it reaches another way: both launchers, and Contacts' second entry. */
    private val mudita = listOf("com.mudita.launcher", "com.mudita.launcher2", "com.mudita.contacts")
    /** What MuditaOS's app screen does list of its own, and Android's Settings. */
    private val listed = listOf("com.mudita.alarm", "com.mudita.audio.player", "com.mudita.calc", "com.mudita.calendar", "com.mudita.camera",
        "com.mudita.chess", "com.mudita.dial", "com.mudita.ereader", "com.mudita.files", "com.mudita.inkapps", "com.mudita.maps",
        "com.mudita.meditation", "com.mudita.messages", "com.mudita.notes", "com.mudita.system.updater", "com.mudita.voicerecorder",
        "com.mudita.weather", "com.android.settings")
    /** What the user put on it. */
    private val installed = listOf("app.kompakt.clock", "app.kompakt.cast", "org.thoughtcrime.securesms", "com.spotify.music")

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private fun entry(pkg: String, system: Boolean) = ResolveInfo().apply {
        nonLocalizedLabel = pkg.substringAfterLast('.')
        activityInfo = ActivityInfo().apply {
            packageName = pkg
            name = "$pkg.Main"
            applicationInfo = ApplicationInfo().apply { packageName = pkg; flags = if (system) ApplicationInfo.FLAG_SYSTEM else 0 }
        }
    }

    /** Puts the Kompakt's apps on the phone, and App Grid itself. */
    private fun phone() {
        val all = (android + mudita + listed).map { entry(it, system = true) } + (installed + context.packageName).map { entry(it, system = false) }
        shadowOf(context.packageManager).addResolveInfoForIntent(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), all)
    }

    @Test fun onAKompaktTheGridShowsWhatMuditaOSShows() {
        ShadowBuild.setModel("Kompakt")
        phone()
        val found = Catalog.load(context)
        assertEquals((listed + installed).sorted(), found.apps.map { it.pkg }.sorted())
        assertEquals(android.size + mudita.size, found.kept)
    }

    @Test fun aMuditaPhoneIsKnownByItsLauncherToo() {
        // An emulator, or a later Mudita phone under another name: nothing in its name, but Mudita's launcher is on it.
        ShadowBuild.setModel("sdk_gphone64_arm64")
        phone()
        assertEquals((listed + installed).sorted(), Catalog.load(context).apps.map { it.pkg }.sorted())
    }

    @Test fun onAnyOtherPhoneNothingIsLeftOut() {
        ShadowBuild.setModel("Palma")
        val all = (android + listOf("com.android.settings")).map { entry(it, system = true) } + installed.map { entry(it, system = false) }
        shadowOf(context.packageManager).addResolveInfoForIntent(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), all)
        val found = Catalog.load(context)
        assertEquals((android + "com.android.settings" + installed).sorted(), found.apps.map { it.pkg }.sorted())
        assertEquals(0, found.kept)
    }

    @Test fun theRuleByItself() {
        for (p in android + mudita) assertTrue(p, Catalog.muditaHides(p, system = true))
        // The launcher's own list holds even where the system flag says nothing.
        for (p in android + mudita) assertTrue(p, Catalog.muditaHides(p, system = false))
        for (p in listed) assertFalse(p, Catalog.muditaHides(p, system = true))
        for (p in installed) assertFalse(p, Catalog.muditaHides(p, system = false))
        // A later MuditaOS that brings an Android app the list doesn't know: hidden all the same.
        assertTrue(Catalog.muditaHides("com.android.browser2", system = true))
        // The same app put there by the user is theirs to see.
        assertFalse(Catalog.muditaHides("org.mozilla.fennec_fdroid", system = false))

        assertTrue(Catalog.isMudita("MuditaOS K 2.0.0", "Kompakt", emptyList()))
        assertTrue(Catalog.isMudita("MuditaOS K 3.0", "Kompakt 2", emptyList()))
        assertTrue(Catalog.isMudita("SP1A.210812.016", "sdk_gphone64_arm64", listOf("com.android.settings", "com.mudita.launcher2")))
        assertFalse(Catalog.isMudita("TQ3A.230805.001", "Pixel 7", listOf("com.android.deskclock", "com.android.settings")))
        assertFalse(Catalog.isMudita(null, null, emptyList()))
    }
}
