package com.ipvio.stream

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.width
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay

class Profile(val id: Int, val name: String)

/**
 * Profiles separate everything personal: history, resume, favorites, view, player settings and parental control.
 * Playlist, login data, language and refresh schedule are the same for all profiles.
 * Profile 0 uses the previous file names so existing data is preserved.
 */
object Profiles {
    const val MAX = 5
    const val META = "ipvio_profiles"

    /**
     * Every file that is separate per profile (cleared when a profile is deleted: the next new profile gets the same id).
     * A new `Profiles.sp` file belongs here; `ProfileScopedFilesTest` checks it.
     */
    private val SCOPED = listOf(
        "ipvio_settings", "ipvio_general", "ipvio_lib", "ipvio_quality", "ipvio_hist", "ipvio_watch", "ipvio_eprog", "ipvio_resumelog",
        "ipvio_catfavs", "ipvio_vodcatfavs", "ipvio_chlists", "ipvio_importedlists", "ipvio_newep", "ipvio_trakt",
        "ipvio_variants", "ipvio_tracks", "ipvio_guide", "ipvio_browse", "ipvio_browselang", "ipvio_cat", "ipvio_catorder",
        "ipvio_lang", "ipvio_hidecats", "ipvio_ignored", "ipvio_privatecats",
        "ipvio_fallbacks", "ipvio_side", "ipvio_homelayout", "ipvio_boomerlayout", "ipvio_boomer",
        "ipvio_live", "ipvio_livequal", "ipvio_dual", "ipvio_playerbtns", "ipvio_audio", "ipvio_sync",
        "ipvio_sportfavs", "ipvio_sportalerts", "ipvio_sportleagues", "ipvio_sporthub", "ipvio_sportfix", "ipvio_sportset",
        DiscoverPrefsLogic.FILE, SmartCatPrefsLogic.FILE,
        "ipvio_kidslive", "ipvio_watchlist", "ipvio_tour"
    )

    /** The logs of [LiveSync], one file for all profiles (`PREFS` there; `ProfileStoredDataTest` compares the names). */
    private const val LIVE_LOGS = "ipvio_livesync"
    /** T-690: the logs of the other synced areas (`PREFS` in [ExtSync]). */
    private const val EXT_LOGS = "ipvio_livesync_ext"

    val list = mutableStateListOf<Profile>()
    /** The profile of this process. It never changes while the process runs: a switch restarts the app. */
    var active = 0
        private set
    /** The profile of the next start. Differs from [active] only between a switch and the end of this process. */
    private var nextStart = 0
    /** Files emptied with `apply()` in this process, see [awaitEmptied]. */
    private val emptied = LinkedHashSet<SharedPreferences>()
    var askAtStart by mutableStateOf(true)
        private set
    /** T-688: the Kids profiles ([KidsLogic.ids]). */
    var kids by mutableStateOf<Set<Int>>(emptySet())
        private set
    /** T-688: a profile with a PIN asks for it at start, also the one used last. Off by default. */
    var askAdultPin by mutableStateOf(false)
        private set
    private var ready = false

    private fun meta(c: Context) = c.applicationContext.getSharedPreferences(META, Context.MODE_PRIVATE)

    @Synchronized fun init(c: Context) {
        if (ready) return
        ready = true
        val m = meta(c)
        val ids = ProfileFilesLogic.ids(m.getString("ids", null))
        list.clear()
        ids.forEach { list.add(Profile(it, m.getString("name_$it", null) ?: defaultName(it))) }
        active = m.getInt("active", 0).takeIf { a -> list.any { it.id == a } } ?: 0
        nextStart = active
        askAtStart = m.getBoolean("ask", true)
        kids = KidsLogic.ids(m.getString("kids", null), ids)
        askAdultPin = m.getBoolean("strict", false)
    }

    /** T-690: reads the stored profile list again after the live sync added or renamed one (at the start of the app). */
    fun reload(c: Context) {
        ready = false
        init(c)
    }

    fun defaultName(id: Int) = if (id == 0) "Hauptprofil" else "Profil ${id + 1}"

    /** Display name: default names are translated, custom names stay as they are. */
    fun displayName(p: Profile): String = if (p.name == defaultName(p.id)) Lang.tr(p.name) else p.name

    /** Settings file of the active profile. */
    fun sp(c: Context, name: String): SharedPreferences {
        init(c)
        return c.applicationContext.getSharedPreferences(scopedName(name, active), Context.MODE_PRIVATE)
    }

    fun scopedName(name: String, id: Int) = if (id == 0) name else name + "_p" + id

    /**
     * Settings files that are read before or with the first frame (see MainActivity.onCreate and AppContent).
     * T-069: the second line of each list adds the other files read on that path (boomer mode, sidebar, home layout,
     * private categories, A/V sync, sound levelling, language filter, category favorites, episode progress, category order; TLS hosts, DNS, Live TV,
     * phone layout, playlists, reminders, Drive). Opening them only starts the read earlier; names and contents stay as they are.
     */
    private val START_SCOPED = listOf("ipvio_settings", "ipvio_general", "ipvio_lib", "ipvio_quality", "ipvio_hist", "ipvio_watch", "ipvio_chlists",
        "ipvio_boomer", "ipvio_fallbacks", "ipvio_side", "ipvio_homelayout", "ipvio_boomerlayout", "ipvio_privatecats", "ipvio_sync", "ipvio_audio", "ipvio_lang", "ipvio_catfavs", "ipvio_eprog", "ipvio_catorder")
    private val START_PLAIN = listOf("ipvio_general", "ipvio_keys", "ipvio_playback", "ipvio_dead",
        "ipvio_tls", "ipvio_dns", "ipvio_livetv", "ipvio_mobile", "ipvio", "ipvio_reminders", "ipvio_drive")

    /**
     * Opens the settings files of the start-up path. Android begins to read each file on its own background thread as soon
     * as it is opened, so the files load in parallel while onCreate goes on, instead of one after the other when the first
     * value is read. Reads nothing and changes nothing; a name without a file costs nothing.
     */
    fun prewarm(c: Context) {
        init(c)
        val app = c.applicationContext
        START_SCOPED.forEach { app.getSharedPreferences(scopedName(it, active), Context.MODE_PRIVATE) }
        START_PLAIN.forEach { app.getSharedPreferences(it, Context.MODE_PRIVATE) }
    }

    fun activeName(): String = list.firstOrNull { it.id == active }?.name ?: defaultName(0)

    private fun save(c: Context) {
        meta(c).edit().putString("ids", list.joinToString(",") { it.id.toString() })
            .also { e -> list.forEach { e.putString("name_${it.id}", it.name) } }
            .putInt("active", nextStart).putBoolean("ask", askAtStart)
            // T-688: without a Kids profile and with the setting off the file stays as it was before
            .also { e -> if (kids.isEmpty()) e.remove("kids") else e.putString("kids", KidsLogic.encode(kids)) }
            .also { e -> if (askAdultPin) e.putBoolean("strict", true) else e.remove("strict") }
            .commit()
    }

    fun setAsk(c: Context, v: Boolean) { askAtStart = v; save(c) }

    fun setAskAdultPin(c: Context, v: Boolean) { askAdultPin = v; save(c) }

    /** On a cold start: show the selection if there are several profiles (except right after a switch). */
    fun needsPicker(c: Context): Boolean {
        init(c)
        val m = meta(c)
        val skip = m.getBoolean("skip", false)
        if (skip) m.edit().putBoolean("skip", false).commit()
        val activeHasPin = askAdultPin && active !in kids && Parental.hasPinFor(c, active)
        return !skip && KidsLogic.showPicker(list.size, askAtStart, askAdultPin, activeHasPin)
    }

    fun add(c: Context): Boolean {
        init(c)
        if (list.size >= MAX) return false
        val id = (list.maxOfOrNull { it.id } ?: 0) + 1
        // T-554: files left under this number (deleted by an older version, or a restored backup without this profile) are not the
        // new profile's. Not when a backup restored in this process has just brought the profile: the stored list names it then.
        if (id !in ProfileFilesLogic.ids(meta(c).getString("ids", null))) { clearFiles(c, id); awaitEmptied() }
        list.add(Profile(id, defaultName(id)))
        save(c)
        return true
    }

    /** T-688: a new profile marked as Kids profile. Existing profiles are never converted. Returns its id, -1 when there is no room. */
    fun addKids(c: Context, name: String): Int {
        if (!add(c)) return -1
        val id = list.last().id
        kids = kids + id
        rename(c, id, name)   // saves
        return id
    }

    fun rename(c: Context, id: Int, name: String) {
        val i = list.indexOfFirst { it.id == id }
        if (i < 0) return
        val n = name.trim().take(20).ifEmpty { defaultName(id) }
        list[i] = Profile(id, n)
        save(c)
    }

    /** Deletes a profile with its data. The main profile and the active profile remain. */
    fun remove(c: Context, id: Int): Boolean {
        if (id == 0 || id == active || id == nextStart) return false
        if (!list.removeAll { it.id == id }) return false
        kids = kids - id
        clearFiles(c, id)
        save(c)
        return true
    }

    /**
     * Empties everything stored for profile [id], which is not in [list] (never the main profile). In memory at once; the storage
     * follows in the background, so the click does not wait for a write per file. If the process ends before that, [add] finds
     * the rest.
     */
    private fun clearFiles(c: Context, id: Int) {
        if (id <= 0) return
        val app = c.applicationContext
        // Opened first, then read: Android loads them in parallel
        SCOPED.map { app.getSharedPreferences(scopedName(it, id), Context.MODE_PRIVATE) }
            .forEach { if (it.all.isNotEmpty()) { it.edit().clear().apply(); emptied += it } }
        // T-554: with the old logs, live sync would take the empty lists of the next profile with this id for "everything deleted"
        // and delete them on the other devices too
        val live = app.getSharedPreferences(LIVE_LOGS, Context.MODE_PRIVATE)
        val logs = ProfileFilesLogic.liveLogKeys(live.all.keys, id)
        if (logs.isNotEmpty()) { live.edit().also { e -> logs.forEach { e.remove(it) } }.apply(); emptied += live }
        val ext = app.getSharedPreferences(EXT_LOGS, Context.MODE_PRIVATE)
        val extLogs = ext.all.keys.filter { it.substringBefore('/').endsWith("_p$id") }
        if (extLogs.isNotEmpty()) { ext.edit().also { e -> extLogs.forEach { e.remove(it) } }.apply(); emptied += ext }
        // T-285c: the id is given to the next new profile; its home snapshot must not show this profile's rows
        runCatching { PlaylistStore.deleteProfileHomeFiles(c.applicationContext, id) }
    }

    /** Waits until [emptied] is on the storage (a commit waits for the writes before it), so no old data returns under a new profile. */
    private fun awaitEmptied() {
        emptied.forEach { it.edit().commit() }
        emptied.clear()
    }

    /** Switch profile: the app restarts so all data is loaded cleanly from the new profile. */
    fun switchTo(c: Context, id: Int) {
        init(c)
        if (id == nextStart || list.none { it.id == id }) return
        // T-554: [active] stays: until this process has ended, what it writes belongs to the old profile
        nextStart = id
        save(c)
        meta(c).edit().putBoolean("skip", true).commit()
        restart(c)
    }

    /** [note]: optional `BackupFlowLogic.NOTE_*` code (T-376d). It rides on the launch intent only; nothing is stored. */
    fun restart(c: Context, note: String? = null) {
        val ctx = c.applicationContext
        val next = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName) ?: return
        next.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        if (note != null) next.putExtra(BackupFlowLogic.EXTRA_NOTE, note)
        ctx.startActivity(
            Intent(ctx, RestartActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra("next", next).putExtra("pid", android.os.Process.myPid())
        )
    }
}

/** Runs in its own process: restarts the app and ends the old process. */
class RestartActivity : Activity() {
    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val next = intent.getParcelableExtra<Intent>("next")
        val pid = intent.getIntExtra("pid", -1)
        if (next != null) startActivity(next)
        if (pid > 0) android.os.Process.killProcess(pid)
        finish()
        Runtime.getRuntime().exit(0)
    }
}

/** "Who is watching?" at start if there are several profiles. */
@Composable
fun ProfilePicker(atStart: Boolean = false, onPick: (Int) -> Unit) {
    val ctx = LocalContext.current
    // Last active profile locked (parental control with PIN)? Then another profile can only be left with the PIN.
    // a profile with a PIN also opens only with its PIN (before, any other profile could open it). [needs] = the
    // profiles whose PIN is still to be entered, in order (ParentalLogic.pinsToSwitch).
    var pending by remember { mutableStateOf<Int?>(null) }
    var needs by remember { mutableStateOf<List<Int>>(emptyList()) }
    var pinErr by remember { mutableStateOf<String?>(null) }
    val pid = pending
    val askFor = needs.firstOrNull()
    if (pid != null && askFor != null) {
        Box(Modifier.fillMaxSize().background(Bg).keepCursor(), contentAlignment = Alignment.Center) {
            Box(Modifier.width(420.dp)) {
                // T-688: a Kids profile is left with the main PIN; a start-up question for the profile used last is not a locked one
                val leavingKids = Profiles.active in Profiles.kids && askFor == 0
                val leaving = leavingKids || (askFor == Profiles.active && pid != Profiles.active)
                val askName = Profiles.list.firstOrNull { it.id == askFor }?.let { Profiles.displayName(it) } ?: ""
                // New pad per step: no typed digits or focus carried over from the previous PIN
                androidx.compose.runtime.key(askFor) {
                    PinPad(
                        if (leaving) "PIN eingeben" else Lang.tr("Aktuelle PIN für „{0}“").replace("{0}", askName),
                        if (leavingKids) Lang.tr("Zum Verlassen des Kinderprofils die PIN des Hauptprofils eingeben.")
                        else if (leaving) "Das zuletzt genutzte Profil ist durch den Jugendschutz gesperrt. Zum Wechseln bitte dessen PIN eingeben." else Lang.tr("4 Ziffern. Ein Profil mit PIN öffnest du nur mit dieser PIN."),
                        pinErr,
                        {
                            if (Parental.verifyFor(ctx, askFor, it)) {
                                pinErr = null
                                val rest = needs.drop(1)
                                needs = rest
                                if (rest.isEmpty()) { pending = null; onPick(pid) }
                            } else pinErr = Parental.pinError()
                        },
                        { pending = null; needs = emptyList(); pinErr = null }
                    )
                }
            }
        }
        return
    }
    val pick: (Int) -> Unit = { id ->
        val steps = KidsLogic.pinsToSwitch(
            Profiles.active, id, Profiles.kids, Parental.profileLocked(ctx, Profiles.active), { Parental.hasPinFor(ctx, it) },
            atStart, Profiles.askAdultPin
        )
        if (steps.isEmpty()) onPick(id) else { needs = steps; pending = id }
    }
    val first = remember { FocusRequester() }
    val start = remember { Profiles.list.indexOfFirst { it.id == Profiles.active }.coerceAtLeast(0) }
    LaunchedEffect(Unit) {
        delay(150)
        repeat(8) { if (runCatching { first.requestFocus() }.getOrDefault(false)) return@LaunchedEffect; delay(80) }
    }
    Box(Modifier.fillMaxSize().background(Bg).keepCursor(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(36.dp)) {
            Text("Wer schaut?", color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                Profiles.list.forEachIndexed { i, p ->
                    var f by remember { mutableStateOf(false) }
                    Column(
                        Modifier.clip(RoundedCornerShape(DS.RadiusL))
                            .then(if (i == start) Modifier.focusRequester(first) else Modifier)
                            .onFocusChanged { f = it.isFocused }
                            .clickable { pick(p.id) }
                            .padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            Modifier.size(110.dp).clip(CircleShape).background(focusFill(f, Surf2)).focusOutline(f, CircleShape)
                                .then(if (f) Modifier.border(DS.PictureFocusBorder, Color.White, CircleShape) else Modifier),
                            contentAlignment = Alignment.Center
                        ) {
                            androidx.compose.foundation.text.BasicText(
                                Profiles.displayName(p).take(1).uppercase(),
                                style = androidx.compose.ui.text.TextStyle(color = if (f) focusInk() else Color.White, fontSize = 48.sp, fontWeight = FontWeight.ExtraBold)
                            )
                        }
                        androidx.compose.foundation.text.BasicText(
                            Profiles.displayName(p),
                            style = androidx.compose.ui.text.TextStyle(color = if (f) Color.White else Tok.TextMid, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                        )
                        // T-688
                        if (p.id in Profiles.kids) Badge("Kinderprofil")
                    }
                }
            }
        }
    }
}

/** T-601 (S19-02): the picker covers the page, so the cursor does not leave it. It stays drawn where it is. */
private fun Modifier.keepCursor(): Modifier = focusProperties { onExit = { cancelFocusChange() } }.focusGroup()
