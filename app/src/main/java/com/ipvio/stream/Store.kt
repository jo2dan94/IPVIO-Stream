package com.ipvio.stream

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

object Langs {
    val AUDIO = listOf(
        "" to "Automatisch", "de" to "Deutsch", "en" to "Englisch", "ja" to "Japanisch", "ko" to "Koreanisch",
        "fr" to "Französisch", "es" to "Spanisch", "it" to "Italienisch", "tr" to "Türkisch", "hr" to "Kroatisch", "sr" to "Serbisch",
        "bs" to "Bosnisch", "pt" to "Portugiesisch", "pl" to "Polnisch", "ru" to "Russisch", "ar" to "Arabisch", "nl" to "Niederländisch"
    )
    /** Second audio language: used when the first is not available. */
    val AUDIO2 = listOf("" to "Keine") + AUDIO.drop(1)
    val SUB_MODES = listOf("Aus", "Immer an", "Nur bei fremder Tonspur")
}

object SubStyle {
    val SIZES = listOf("Klein" to 0.7f, "Normal" to 1f, "Groß" to 1.3f, "Sehr groß" to 1.7f, "Riesig" to 2.1f)
    val COLORS = listOf("Weiß" to 0xFFFFFFFFL, "Gelb" to 0xFFFFEB3BL, "Grün" to 0xFF69F0AEL, "Cyan" to 0xFF18FFFFL, "Pink" to 0xFFFF80ABL)
    val BGS = listOf("Keiner" to 0x00000000L, "Halbtransparent" to 0x99000000L, "Schwarz" to 0xFF000000L)
    val EDGES = listOf("Kein", "Schatten", "Kontur")
}

val MENU_LABELS = listOf("Home", "Filme", "Serien", "Live TV", "Suche", "Einstellungen", "EPG", "Favoriten", "Meine Liste", "Verlauf", "Sport", "Downloads", "Archiv", "Discover", "Anime", "Kinder")

object AppSettings {
    var ipvioFilter by mutableStateOf(false)
    /** #151: Xtream series that a provider lists season by season are shown as one series. Off by default (it changes the series id). */
    var mergeSeasons by mutableStateOf(false)
    /** T-109c: ask which languages and categories to load whenever a playlist is added. Off by default. */
    var chooseContent by mutableStateOf(true)
    /** T-109d: Xtream logins download only the chosen categories through the provider's API (needs [chooseContent]). Off by default. */
    var chooseOnlyDownload by mutableStateOf(false)
    /** T-652: hide provider prefixes in front of titles (display only). Off by default. */
    var hidePrefixes by mutableStateOf(false)
    /** T-652: further prefixes typed by the user, separated by commas. */
    var ownPrefixes by mutableStateOf("")
    var gridCols by mutableIntStateOf(4)
    var gridRows by mutableIntStateOf(3)
    var cardW by mutableIntStateOf(150)
    /** Sort every list opens with: -1 = as before (per tab), otherwise an index from [SORTS]. */
    var browseSort by mutableIntStateOf(-1)
    var subSize by mutableIntStateOf(1)
    var subColor by mutableIntStateOf(0)
    var subBg by mutableIntStateOf(1)
    var subEdge by mutableIntStateOf(2)
    var audioLang by mutableStateOf("")
    /** Second audio language (fallback when the first is not available). */
    var audioLang2 by mutableStateOf("")
    /** Subtitle language ("" = same as the app). Whether they are on is controlled by [subMode]. */
    var subLang by mutableStateOf("")
    /** T-238: further subtitle languages in order of preference (at most two), see [SubLangLogic]. */
    var subLangsExtra by mutableStateOf(emptyList<String>())
    /** T-238: the subtitle search asks only for the chosen languages (not the app language and English). */
    var subOnlyChosen by mutableStateOf(false)
    /** T-362: title pages open with the playback options (language, quality, source) already shown. Off by default. */
    var playOptsOpen by mutableStateOf(false)
    /** T-533: a movie starts in its original language when the provider has it, before the audio language. Off by default. */
    var originalFirst by mutableStateOf(false)
    /** [TrackLogic.SUB_OFF], [TrackLogic.SUB_ALWAYS] or [TrackLogic.SUB_FOREIGN]. */
    var subMode by mutableIntStateOf(TrackLogic.SUB_OFF)
    /** Prefer subtitles for the hard of hearing (CC/SDH). */
    var ccPref by mutableStateOf(false)
    var skipIntro by mutableStateOf(true)
    var showInfo by mutableStateOf(true)
    /** Search with the device's own keyboard (e.g. Gboard: other languages, voice input) instead of the built-in one. */
    var systemKeyboard by mutableStateOf(false)
    var seekStep by mutableIntStateOf(10)
    var autoNext by mutableStateOf(true)
    /** T-686 (#584): queue the next episode near the end of the running one. */
    var preloadNext by mutableStateOf(true)
    var hideSec by mutableIntStateOf(4)
    var showEndTime by mutableStateOf(true)
    /** Time zone for program times: 0 = Germany (Berlin), 1 = time zone of the device. Many TVs are set to UTC. */
    var tzMode by mutableIntStateOf(0)
    var autoSkipIntro by mutableStateOf(false)
    /** Start the next episode right when the credits begin (only if credits times are known). */
    var autoSkipOutro by mutableStateOf(false)
    /** Clock on screen: on/off, corner (0 top right, 1 top left, 2 bottom right, 3 bottom left), opacity in %, size (0 small, 1 medium, 2 large). */
    var clockOn by mutableStateOf(false)
    /** Match the frame rate to the movie (ExoPlayer: only if the switch is possible seamlessly). */
    var autoFps by mutableStateOf(true)
    /** Clock: background box on/off and its opacity in % (the opacity of the text is clockOpacity). */
    var clockBg by mutableStateOf(true)
    var clockBgOpacity by mutableIntStateOf(40)
    /** Buffer: 0 Automatic (learns on stutter), 1 Normal, 2 Large, 3 Very large. [bufferLearned] = level 0..2 learned by the automatic mode. */
    var bufferMode by mutableIntStateOf(0)
    var bufferLearned by mutableIntStateOf(0)
    /** T-069e: clean playbacks in a row since the last stutter (the automatic mode steps down after [BufferLogic.RELAX_AFTER]). */
    private var bufferClean = 0
    var clockPos by mutableIntStateOf(0)
    var clockOpacity by mutableIntStateOf(70)
    var clockSize by mutableIntStateOf(1)
    /** T-208: end time on the picture. Own switch, corner (same numbers as clockPos, default bottom right), opacity, size and background box. */
    var endOverlayOn by mutableStateOf(false)
    var endOverlayPos by mutableIntStateOf(2)
    var endOverlayOpacity by mutableIntStateOf(70)
    var endOverlaySize by mutableIntStateOf(1)
    var endOverlayBg by mutableStateOf(true)
    var endOverlayBgOpacity by mutableIntStateOf(40)
    /** T-258: "Endet um" text in front of the end time on the picture. Off = only the time. */
    var endOverlayLabel by mutableStateOf(true)
    val menuOrder = mutableStateListOf(*MenuLogic.DEFAULT_ORDER.toTypedArray())
    val menuHidden = mutableStateListOf(*MenuLogic.parseHidden(MenuLogic.DEFAULT_HIDDEN).toTypedArray())
    val searchHistory = mutableStateListOf<String>()
    private fun prefs(c: Context) = Profiles.sp(c, "ipvio_settings")

    fun init(c: Context) {
        val p = prefs(c)
        // Default: provider categories; automatic genres only if chosen (setting or view "Categories")
        ipvioFilter = p.getBoolean("ipvio_filter", false)
        // #151: "Combine seasons" is on for new installs only. Users with a saved playlist keep off (their series ids stay).
        // The first start decides and stores the value once, so it does not change when a playlist is added later.
        if (!p.contains("merge_seasons")) {
            val old = c.getSharedPreferences("ipvio", Context.MODE_PRIVATE)
            val existingUser = old.contains("lists_enc") || old.contains("lists")
            p.edit().putBoolean("merge_seasons", !existingUser).apply()
        }
        mergeSeasons = p.getBoolean("merge_seasons", false)
        // T-109: the content question is on until the user switches it by hand ("choose_content_set" marks that choice).
        // An earlier build stored "choose_content" = false for users with a saved playlist; that value is ignored.
        chooseContent = if (p.getBoolean("choose_content_set", false)) p.getBoolean("choose_content", true) else true
        chooseOnlyDownload = p.getBoolean("choose_only_download", false)
        hidePrefixes = p.getBoolean("hide_title_prefixes", false)
        ownPrefixes = p.getString("title_prefixes", "").orEmpty()
        gridCols = p.getInt("grid_cols", 6).coerceIn(3, 10)
        gridRows = p.getInt("grid_rows", 3).coerceIn(2, 8)
        cardW = p.getInt("card_w", 150).coerceIn(110, 220)
        browseSort = p.getInt("browse_sort", -1).coerceIn(-1, SORTS.lastIndex)
        subSize = p.getInt("sub_size", 1).coerceIn(0, SubStyle.SIZES.lastIndex)
        subColor = p.getInt("sub_color", 0).coerceIn(0, SubStyle.COLORS.lastIndex)
        subBg = p.getInt("sub_bg", 1).coerceIn(0, SubStyle.BGS.lastIndex)
        subEdge = p.getInt("sub_edge", 2).coerceIn(0, SubStyle.EDGES.lastIndex)
        audioLang = p.getString("audio_lang", "") ?: ""
        audioLang2 = p.getString("audio_lang2", "") ?: ""
        subLang = p.getString("sub_lang", "") ?: ""
        // T-238: second and third subtitle language, and the search without the app language and English
        subLangsExtra = SubLangLogic.decodeExtra(p.getString("sub_langs_extra", ""), subLang)
        subOnlyChosen = p.getBoolean("sub_only_chosen", false)
        playOptsOpen = p.getBoolean("play_opts_open", false)
        originalFirst = p.getBoolean("original_first", false)
        // Before: subtitle language empty = off. Derive from that without a new setting.
        subMode = if (p.contains("sub_mode")) p.getInt("sub_mode", 0).coerceIn(0, 2) else if (subLang.isEmpty()) TrackLogic.SUB_OFF else TrackLogic.SUB_ALWAYS
        ccPref = p.getBoolean("cc_pref", false)
        skipIntro = p.getBoolean("skip_intro", true)
        showInfo = p.getBoolean("show_info", true)
        systemKeyboard = p.getBoolean("sys_kb", false)
        seekStep = p.getInt("seek_step", 10).coerceIn(5, 120)
        autoNext = p.getBoolean("auto_next", true)
        preloadNext = p.getBoolean("preload_next", true)
        hideSec = p.getInt("hide_sec", 4).coerceIn(3, 15)
        showEndTime = p.getBoolean("show_end", true)
        tzMode = p.getInt("tz_mode", 0).coerceIn(0, 1)
        autoSkipIntro = p.getBoolean("auto_skip", false)
        autoSkipOutro = p.getBoolean("auto_outro", false)
        clockOn = p.getBoolean("clock_on", false)
        autoFps = p.getBoolean("auto_fps", true)
        clockBg = p.getBoolean("clock_bg", true)
        clockBgOpacity = p.getInt("clock_bg_op", 40).coerceIn(10, 100)
        bufferMode = p.getInt("buf_mode", 0).coerceIn(0, 3)
        bufferLearned = p.getInt("buf_learned", 0).coerceIn(0, 2)
        bufferClean = p.getInt("buf_clean", 0).coerceAtLeast(0)
        clockPos = p.getInt("clock_pos", 0).coerceIn(0, 3)
        clockOpacity = p.getInt("clock_opacity", 70).coerceIn(20, 100)
        clockSize = p.getInt("clock_size", 1).coerceIn(0, 2)
        endOverlayOn = p.getBoolean("endov_on", false)
        endOverlayPos = p.getInt("endov_pos", 2).coerceIn(0, 3)
        endOverlayOpacity = p.getInt("endov_opacity", 70).coerceIn(20, 100)
        endOverlaySize = p.getInt("endov_size", 1).coerceIn(0, 2)
        endOverlayBg = p.getBoolean("endov_bg", true)
        endOverlayBgOpacity = p.getInt("endov_bg_op", 40).coerceIn(10, 100)
        endOverlayLabel = p.getBoolean("endov_label", true)
        menuOrder.clear(); menuOrder.addAll(MenuLogic.parseOrder(p.getString("menu_order", null)))
        menuHidden.clear(); menuHidden.addAll(MenuLogic.parseHidden(p.getString("menu_hidden", MenuLogic.DEFAULT_HIDDEN)))
        // One-time (round 14): remove "EPG" from the sidebar (it only opened the TV guide, which exists in Live TV)
        if (p.getInt("menu_ver", 1) < 2) {
            if (MenuLogic.EPG !in menuHidden) menuHidden.add(MenuLogic.EPG)
            p.edit().putInt("menu_ver", 2).putString("menu_hidden", menuHidden.joinToString(",")).apply()
        }
        // One-time (T-178): the new Archive entry starts hidden, so the sidebar of existing installs stays as it is
        if (p.getInt("menu_ver", 1) < 3) {
            if (MenuLogic.ARCHIVE !in menuHidden) menuHidden.add(MenuLogic.ARCHIVE)
            p.edit().putInt("menu_ver", 3).putString("menu_hidden", menuHidden.joinToString(",")).apply()
        }
        searchHistory.clear()
        searchHistory.addAll((p.getString("search_hist", "") ?: "").split("\n").filter { it.isNotBlank() })
        // T-126: decided before the one-time steps below write anything. Only a fresh install gets the new default background;
        // every install that already stored a look setting keeps the one it has (or the former default).
        val freshLook = LookDefaultsLogic.isFreshInstall(p.contains("look_accent"), p.contains("look_bg"), p.contains("look_ver"))
        if (p.getInt("look_ver", 1) < 2) {
            // One-time: set company colors (IPVIO green on navy) as the new default design. A custom color is kept.
            p.edit().putInt("look_accent", 0).putInt("look_bg", LookDefaultsLogic.startBg(freshLook)).putInt("look_ver", 2).commit()
        }
        if (p.getInt("look_ver", 1) < 4) {
            // One-time: replace earlier default greens (#39FF13, #22C55E) as custom color with the current one.
            val e = p.edit().putInt("look_ver", 4)
            val old = setOf(0x39FF13, 0x22C55E)
            if ((p.getInt("look_custom", Look.BRAND_GREEN) and 0xFFFFFF) in old) e.putInt("look_custom", Look.BRAND_GREEN)
            val c2 = p.getInt("look_custom2", -1)
            if (c2 >= 0 && (c2 and 0xFFFFFF) == 0x39FF13) e.putInt("look_custom2", Look.BRAND_GREEN_HI)
            e.commit()
        }
        if (p.getInt("look_ver", 1) < 5) {
            // One-time (round 13): colors of the design (orange on black). New preset at position 12 –
            // the custom color therefore moves from 12 to 13 (it is kept). Going back is possible under Settings > Design.
            val e = p.edit().putInt("look_ver", 5)
            if (p.getInt("look_accent", 0) == 12) e.putInt("look_custom_was", 1)
            e.putInt("look_accent", 12).putInt("look_bg", 5).commit()
        }
        if (p.getInt("look_ver", 1) < 6) {
            // One-time (round 13e): back to the default colors (IPVIO green on navy). The design presets no longer exist,
            // the custom color is at position 12 again. Whoever had the custom color before gets it back.
            val e = p.edit().putInt("look_ver", 6)
            val acc = p.getInt("look_accent", 0)
            val newAcc = when {
                acc == 13 -> Look.CUSTOM
                acc == 12 -> if (p.getInt("look_custom_was", 0) == 1) Look.CUSTOM else Look.DEFAULT_ACCENT
                else -> acc
            }
            val bg = p.getInt("look_bg", 0)
            e.putInt("look_accent", newAcc).putInt("look_bg", if (bg >= 5) LookDefaultsLogic.startBg(freshLook) else bg).remove("look_custom_was").commit()
        }
        Look.accentIdx = p.getInt("look_accent", Look.DEFAULT_ACCENT).coerceIn(0, Look.ACCENTS.size)
        Look.custom = p.getInt("look_custom", Look.BRAND_GREEN) and 0xFFFFFF
        Look.custom2 = p.getInt("look_custom2", -1).let { if (it < 0) -1 else it and 0xFFFFFF }
        Look.bgIdx = p.getInt("look_bg", Look.LEGACY_BG).coerceIn(0, Look.BGS.lastIndex)
        Look.motionChoice = p.getInt("look_motion", 2).coerceIn(0, 2)
        Look.uiScale = p.getInt("look_scale", Look.DEFAULT_SCALE).coerceIn(0, Look.SCALES.lastIndex)
        // T-212: missing key = IPVIO (today's look); nothing is written until the user picks a style
        Look.styleIdx = StyleLogic.sanitize(p.getInt(StyleLogic.KEY, StyleLogic.IPVIO))
        Look.focusStyle = FocusLogic.sanitize(p.getInt("look_focus", FocusLogic.WHITE))
    }

    /** Focus look (Appearance > Design and color). */
    fun setFocusStyle(c: Context, style: Int) {
        Look.focusStyle = FocusLogic.sanitize(style)
        prefs(c).edit().putInt("look_focus", Look.focusStyle).apply()
    }

    /** T-212: stores the chosen style id only. [applyStyle] also writes the style's settings. */
    fun setStyle(c: Context, style: Int) {
        Look.styleIdx = StyleLogic.sanitize(style)
        prefs(c).edit().putInt(StyleLogic.KEY, Look.styleIdx).apply()
    }

    /** T-212b: the settings a style can change, as they are now (background, menu, home screen, cards). */
    fun styleValues(): StyleLogic.Values = StyleLogic.Values(
        bg = Look.bgIdx, menuPos = SidebarPrefs.pos, menuLabels = SidebarPrefs.labels, homeClassic = General.homeClassic,
        heroSec = General.heroSec, trailerHome = General.trailerHome, cardArt = General.cardArt, previewStyle = General.previewStyle, cardSize = General.cardSize
    )

    /**
     * T-212b: applies a style through the existing setters, so every value lands in its usual key, and stores the style id.
     * The colour theme, animations, display size and everything else stay as they are (plan decision D3; T-430 added card size).
     */
    fun applyStyle(c: Context, style: Int) {
        val s = StyleLogic.of(style)
        applyValues(c, Look.accentIdx, s.values)
        setStyle(c, s.id)
    }

    /**
     * T-497: applies a ready-made design. A colour design changes colour theme and background only; a complete one also style,
     * font, text size and focus, all through the usual setters. Custom colours, animations and display size stay.
     */
    fun applyDesign(c: Context, d: Look.ReadyDesign) {
        val f = d.full ?: return setLook(c, d.accent, Look.custom, d.bg, Look.motionChoice, Look.uiScale, Look.custom2)
        applyValues(c, d.accent, f.values)
        setStyle(c, f.style)
        General.setFont(c, f.font)
        General.setTextScale(c, f.textScale)
        setFocusStyle(c, f.focus)
    }

    /** The settings of a style or design, with colour theme [accent]. */
    private fun applyValues(c: Context, accent: Int, v: StyleLogic.Values) {
        setLook(c, accent, Look.custom, v.bg, Look.motionChoice, Look.uiScale, Look.custom2)
        SidebarPrefs.set(c, pos = v.menuPos, labels = v.menuLabels)
        General.setHomeClassic(c, v.homeClassic)
        General.setHeroSec(c, v.heroSec)
        General.setTrailerHome(c, v.trailerHome)
        General.setCardView(c, v.cardSize, v.cardArt)
        General.setPreviewStyle(c, v.previewStyle)
    }

    /** Saves color theme, background, animation level and display size. */
    fun setLook(c: Context, accent: Int, custom: Int, bg: Int, motion: Int, scale: Int, custom2: Int = Look.custom2) {
        Look.accentIdx = accent.coerceIn(0, Look.ACCENTS.size)
        Look.custom = custom and 0xFFFFFF
        Look.custom2 = if (custom2 < 0) -1 else custom2 and 0xFFFFFF
        Look.bgIdx = bg.coerceIn(0, Look.BGS.lastIndex)
        Look.motionChoice = motion.coerceIn(0, 2)
        Look.uiScale = scale.coerceIn(0, Look.SCALES.lastIndex)
        prefs(c).edit().putInt("look_accent", Look.accentIdx).putInt("look_custom", Look.custom).putInt("look_custom2", Look.custom2).putInt("look_bg", Look.bgIdx).putInt("look_ver", 6)
            .putInt("look_motion", Look.motionChoice).putInt("look_scale", Look.uiScale).apply()
    }

    fun setTz(c: Context, mode: Int) {
        tzMode = mode.coerceIn(0, 1)
        prefs(c).edit().putInt("tz_mode", tzMode).apply()
    }

    /**
     * Resets ALL settings to the defaults (view, menu, player, audio, design).
     * Playlists, favorites, history and saved positions are left untouched.
     */
    fun resetAll(c: Context) {
        val hist = searchHistory.toList()
        // "Combine seasons" decides the ids of series (#151): a reset must not change them under favorites and history
        val merge = mergeSeasons
        prefs(c).edit().clear().putBoolean("merge_seasons", merge).apply()
        init(c)
        searchHistory.clear(); searchHistory.addAll(hist)
        if (hist.isNotEmpty()) prefs(c).edit().putString("search_hist", hist.joinToString("\n")).apply()
    }

    /**
     * Resets only the given preference keys to their defaults: removes them and reloads every value from storage
     * (the defaults are the ones in [init]). All other settings keep their saved value.
     */
    fun resetKeys(c: Context, keys: Set<String>) {
        if (keys.isEmpty()) return
        val e = prefs(c).edit()
        keys.forEach { e.remove(it) }
        e.apply()
        init(c)
    }

    fun setChooseOnlyDownload(c: Context, v: Boolean) {
        chooseOnlyDownload = v
        prefs(c).edit().putBoolean("choose_only_download", v).apply()
    }

    fun setChooseContent(c: Context, v: Boolean) {
        chooseContent = v
        prefs(c).edit().putBoolean("choose_content", v).putBoolean("choose_content_set", true).apply()
    }

    fun setHidePrefixes(c: Context, v: Boolean) {
        hidePrefixes = v
        prefs(c).edit().putBoolean("hide_title_prefixes", v).apply()
    }

    fun setOwnPrefixes(c: Context, v: String) {
        ownPrefixes = v.take(200)
        prefs(c).edit().putString("title_prefixes", ownPrefixes).apply()
    }

    fun setMergeSeasons(c: Context, v: Boolean) {
        mergeSeasons = v
        prefs(c).edit().putBoolean("merge_seasons", v).apply()
    }

    fun set(c: Context, v: Boolean) {
        ipvioFilter = v
        prefs(c).edit().putBoolean("ipvio_filter", v).apply()
    }

    fun setSystemKeyboard(c: Context, on: Boolean) {
        systemKeyboard = on
        prefs(c).edit().putBoolean("sys_kb", on).apply()
    }

    fun setPlayer(c: Context, skip: Boolean, info: Boolean, step: Int) {
        skipIntro = skip; showInfo = info; seekStep = step
        prefs(c).edit().putBoolean("skip_intro", skip).putBoolean("show_info", info).putInt("seek_step", step).apply()
    }

    fun setPlayerExtra(c: Context, autoNext: Boolean, hideSec: Int, endTime: Boolean, autoSkip: Boolean) {
        this.autoNext = autoNext
        this.hideSec = hideSec.coerceIn(3, 15)
        showEndTime = endTime
        autoSkipIntro = autoSkip
        prefs(c).edit().putBoolean("auto_next", autoNext).putInt("hide_sec", this.hideSec)
            .putBoolean("show_end", endTime).putBoolean("auto_skip", autoSkip).apply()
    }

    fun setPreloadNext(c: Context, on: Boolean) {
        preloadNext = on
        prefs(c).edit().putBoolean("preload_next", on).apply()
    }

    fun setAutoOutro(c: Context, on: Boolean) {
        autoSkipOutro = on
        prefs(c).edit().putBoolean("auto_outro", on).apply()
    }

    fun setClockBg(c: Context, on: Boolean, opacity: Int) {
        clockBg = on; clockBgOpacity = opacity.coerceIn(10, 100)
        prefs(c).edit().putBoolean("clock_bg", on).putInt("clock_bg_op", clockBgOpacity).apply()
    }

    /** Changing the mode resets the learned level. */
    fun setBufferMode(c: Context, mode: Int) {
        bufferMode = mode.coerceIn(0, 3); bufferLearned = 0; bufferClean = 0
        prefs(c).edit().putInt("buf_mode", bufferMode).putInt("buf_learned", 0).putInt("buf_clean", 0).apply()
    }

    /** T-069e: a playback ended; [clean] = ran long enough without stutter. Clean ones in a row lower the learned level again. */
    fun bufferPlayback(c: Context, clean: Boolean) {
        val r = BufferLogic.afterPlayback(bufferMode, bufferLearned, bufferClean, clean)
        if (r[0] == bufferLearned && r[1] == bufferClean) return
        bufferLearned = r[0]; bufferClean = r[1]
        prefs(c).edit().putInt("buf_learned", r[0]).putInt("buf_clean", r[1]).apply()
    }

    /** The automatic mode noticed stutter: next playback with a larger buffer. */
    fun learnBuffer(c: Context) {
        val n = BufferLogic.bump(bufferMode, bufferLearned)
        // T-069e: stutter starts the count of clean playbacks again
        if (n == bufferLearned) { if (bufferClean != 0) { bufferClean = 0; prefs(c).edit().putInt("buf_clean", 0).apply() }; return }
        bufferLearned = n; bufferClean = 0
        prefs(c).edit().putInt("buf_learned", n).putInt("buf_clean", 0).apply()
    }

    fun setAutoFps(c: Context, on: Boolean) {
        autoFps = on
        prefs(c).edit().putBoolean("auto_fps", on).apply()
    }

    fun setClock(c: Context, on: Boolean, pos: Int, opacity: Int, size: Int) {
        clockOn = on; clockPos = pos.coerceIn(0, 3); clockOpacity = opacity.coerceIn(20, 100); clockSize = size.coerceIn(0, 2)
        prefs(c).edit().putBoolean("clock_on", on).putInt("clock_pos", clockPos).putInt("clock_opacity", clockOpacity).putInt("clock_size", clockSize).apply()
    }

    /** T-208: end time on the picture (on/off, corner, opacity, size). */
    fun setEndOverlay(c: Context, on: Boolean, pos: Int, opacity: Int, size: Int) {
        endOverlayOn = on; endOverlayPos = pos.coerceIn(0, 3); endOverlayOpacity = opacity.coerceIn(20, 100); endOverlaySize = size.coerceIn(0, 2)
        prefs(c).edit().putBoolean("endov_on", on).putInt("endov_pos", endOverlayPos).putInt("endov_opacity", endOverlayOpacity)
            .putInt("endov_size", endOverlaySize).apply()
    }

    /** T-208: background box of the end time. */
    fun setEndOverlayBg(c: Context, on: Boolean, opacity: Int) {
        endOverlayBg = on; endOverlayBgOpacity = opacity.coerceIn(10, 100)
        prefs(c).edit().putBoolean("endov_bg", on).putInt("endov_bg_op", endOverlayBgOpacity).apply()
    }

    /** T-258: show the "Endet um" text on the picture (on) or only the time (off). */
    fun setEndOverlayLabel(c: Context, on: Boolean) {
        endOverlayLabel = on
        prefs(c).edit().putBoolean("endov_label", on).apply()
    }

    /** 0..8 = fixed default sort for all lists, -1 = each list keeps its own (as before). */
    fun setBrowseSort(c: Context, i: Int) {
        browseSort = i.coerceIn(-1, SORTS.lastIndex)
        prefs(c).edit().putInt("browse_sort", browseSort).apply()
    }

    fun setSub(c: Context, size: Int, color: Int, bg: Int, edge: Int) {
        subSize = size; subColor = color; subBg = bg; subEdge = edge
        prefs(c).edit().putInt("sub_size", size).putInt("sub_color", color)
            .putInt("sub_bg", bg).putInt("sub_edge", edge).apply()
    }

    fun setLangs(c: Context, audio: String, sub: String) {
        audioLang = audio; subLang = sub
        subLangsExtra = SubLangLogic.decodeExtra(SubLangLogic.encodeExtra(subLangsExtra), sub)   // T-238: no duplicate of the first
        prefs(c).edit().putString("audio_lang", audio).putString("sub_lang", sub).apply()
    }

    fun setTrackExtra(c: Context, audio2: String, mode: Int, cc: Boolean) {
        audioLang2 = audio2; subMode = mode.coerceIn(0, 2); ccPref = cc
        prefs(c).edit().putString("audio_lang2", audio2).putInt("sub_mode", subMode).putBoolean("cc_pref", cc).apply()
    }

    /** Subtitle language that applies: the configured one or the app's. */
    fun subLangEffective(): String = subLang.ifEmpty { Lang.code() }

    /** T-238: languages of the subtitle search (OpenSubtitles, SubDL). */
    fun subSearchLangs(): List<String> = SubLangLogic.searchLangs(subLang, subLangsExtra, Lang.code(), subOnlyChosen)

    /** T-238: second ([slot] 0) or third ([slot] 1) subtitle language; "" removes it. */
    fun setSubExtra(c: Context, slot: Int, code: String) {
        subLangsExtra = SubLangLogic.setExtra(subLangsExtra, slot, code, subLang)
        prefs(c).edit().putString("sub_langs_extra", SubLangLogic.encodeExtra(subLangsExtra)).apply()
    }

    fun setSubOnlyChosen(c: Context, on: Boolean) {
        subOnlyChosen = on
        prefs(c).edit().putBoolean("sub_only_chosen", on).apply()
    }

    /** T-362: see [playOptsOpen]. */
    fun setPlayOptsOpen(c: Context, on: Boolean) {
        playOptsOpen = on
        prefs(c).edit().putBoolean("play_opts_open", on).apply()
    }

    /** T-533: see [originalFirst]. */
    fun setOriginalFirst(c: Context, on: Boolean) {
        originalFirst = on
        prefs(c).edit().putBoolean("original_first", on).apply()
    }

    private fun saveMenu(c: Context) {
        prefs(c).edit().putString("menu_order", menuOrder.joinToString(","))
            .putString("menu_hidden", menuHidden.joinToString(",")).apply()
    }

    /** T-388: order and hidden entries at once (undo of the Appearance studio). */
    fun setMenu(c: Context, order: List<Int>, hidden: List<Int>) {
        menuOrder.clear(); menuOrder.addAll(order)
        menuHidden.clear(); menuHidden.addAll(hidden)
        saveMenu(c)
    }

    fun moveMenu(c: Context, id: Int, delta: Int, absent: Set<Int> = emptySet()) {
        val moved = MenuLogic.move(menuOrder.toList(), id, delta, absent)
        if (moved == menuOrder.toList()) return
        menuOrder.clear(); menuOrder.addAll(moved)
        saveMenu(c)
    }

    fun toggleMenu(c: Context, id: Int) {
        val next = MenuLogic.toggle(menuHidden.toList(), id)
        if (next == menuHidden.toList()) return
        menuHidden.clear(); menuHidden.addAll(next)
        saveMenu(c)
    }

    fun addSearch(c: Context, q: String) {
        val t = q.trim()
        if (t.length < 2) return
        searchHistory.removeAll { it.equals(t, true) }
        searchHistory.add(0, t)
        while (searchHistory.size > 10) searchHistory.removeAt(searchHistory.lastIndex)
        prefs(c).edit().putString("search_hist", searchHistory.joinToString("\n")).apply()
    }

    /** Removes one entry from the search history. */
    fun removeSearch(c: Context, q: String) {
        searchHistory.removeAll { it.equals(q, true) }
        prefs(c).edit().putString("search_hist", searchHistory.joinToString("\n")).apply()
    }

    fun clearSearch(c: Context) {
        searchHistory.clear()
        prefs(c).edit().remove("search_hist").apply()
    }
}

object Library {
    val favs = mutableStateListOf<String>()
    val watch = mutableStateListOf<String>()
    private fun prefs(c: Context) = Profiles.sp(c, "ipvio_lib")

    fun init(c: Context) {
        if (favs.isEmpty()) favs.addAll((prefs(c).getString("favs", "") ?: "").split("\n").filter { it.isNotBlank() })
        if (watch.isEmpty()) watch.addAll((prefs(c).getString("watch", "") ?: "").split("\n").filter { it.isNotBlank() })
    }

    fun isFav(id: String) = favs.contains(id)
    fun isWatch(id: String) = watch.contains(id)

    fun toggleFav(c: Context, id: String) {
        if (!favs.remove(id)) { favs.add(0, id); PlaylistStore.adopt(c, id) }   // T-108f (F4)
        prefs(c).edit().putString("favs", favs.joinToString("\n")).apply()
    }

    /** Moves favorite [id] by [delta] places inside [shown] (the favorites on screen); all other entries keep their place. */
    fun moveFav(c: Context, shown: List<String>, id: String, delta: Int) = setFavs(c, FavOrderLogic.move(favs.toList(), shown, id, delta))

    /** Moves favorite [id] to the first place inside [shown]. */
    fun favToTop(c: Context, shown: List<String>, id: String) = setFavs(c, FavOrderLogic.toTop(favs.toList(), shown, id))

    private fun setFavs(c: Context, list: List<String>) {
        if (list == favs.toList()) return
        favs.clear(); favs.addAll(list)
        prefs(c).edit().putString("favs", favs.joinToString("\n")).apply()
    }

    fun toggleWatch(c: Context, id: String) {
        if (!watch.remove(id)) { watch.add(0, id); PlaylistStore.adopt(c, id) }   // T-108f (F4)
        prefs(c).edit().putString("watch", watch.joinToString("\n")).apply()
    }

    /** Reads the lists again after the live sync (W-010b) has written merged data into the file. Main thread. */
    fun reload(c: Context) {
        val f = (prefs(c).getString("favs", "") ?: "").split("\n").filter { it.isNotBlank() }
        val w = (prefs(c).getString("watch", "") ?: "").split("\n").filter { it.isNotBlank() }
        if (f != favs.toList()) { favs.clear(); favs.addAll(f) }
        if (w != watch.toList()) { watch.clear(); watch.addAll(w) }
    }
}

object QualityStore {
    private val map = HashMap<String, String>()
    private fun prefs(c: Context) = Profiles.sp(c, "ipvio_quality")

    fun init(c: Context) {
        if (map.isNotEmpty()) return
        for ((k, v) in prefs(c).all) if (v is String) map[k] = v
    }

    fun get(id: String): String? = map[id]

    fun put(c: Context, id: String, label: String) {
        if (map[id] == label) return
        map[id] = label
        prefs(c).edit().putString(id, label).apply()
    }
}

object History {
    val ids = mutableStateListOf<String>()
    private fun prefs(c: Context) = Profiles.sp(c, "ipvio_hist")

    /** T-563: [add] for a title that is started: its category decides, also when the title is not in the in-memory list. */
    fun add(c: Context, item: Item) { PrivateCats.noteStarted(item); add(c, item.id) }

    fun init(c: Context) {
        if (ids.isNotEmpty()) return
        ids.addAll((prefs(c).getString("ids", "") ?: "").split("\n").filter { it.isNotBlank() })
    }

    fun add(c: Context, id: String) {
        if (PrivateCats.isPrivateId(id)) return   // private categories are never recorded (T-028)
        if (id.startsWith(JellyfinLogic.ID_PREFIX)) return   // T-709: its address holds the server token, nothing of it is stored
        PlaylistStore.adopt(c, id)   // T-108f (F4): a title read from the database stays in memory for the history rows
        ids.remove(id)
        ids.add(0, id)
        while (ids.size > 80) ids.removeAt(ids.lastIndex)
        prefs(c).edit().putString("ids", ids.joinToString("\n")).apply()
    }

    /** Removes a single title from "Recently watched". */
    fun remove(c: Context, id: String) {
        if (!ids.remove(id)) return
        prefs(c).edit().putString("ids", ids.joinToString("\n")).apply()
    }

    /** Reads the list again after the live sync (W-010b). Main thread. */
    fun reload(c: Context) {
        val l = (prefs(c).getString("ids", "") ?: "").split("\n").filter { it.isNotBlank() }
        if (l != ids.toList()) { ids.clear(); ids.addAll(l) }
    }

    /** Removes several titles at once (a category was made private). */
    fun removeAll(c: Context, remove: Set<String>) {
        init(c)
        if (!ids.removeAll { it in remove }) return
        prefs(c).edit().putString("ids", ids.joinToString("\n")).apply()
    }
}

/**
 * Resume point. For series: season/episode ([season]/[ep]); [next] = the previous episode has been watched to the end,
 * the next one is offered (position 0).
 */
data class Entry(
    val itemId: String, val title: String, val url: String, val pos: Long, val dur: Long, val ts: Long,
    val season: Int = 0, val ep: Int = 0, val next: Boolean = false
)

/**
 * Small log for troubleshooting "Continue watching" (Settings > Diagnostics): what was remembered, skipped and resumed.
 * Contains only titles and times, no addresses.
 */
object ResumeLog {
    val lines = mutableStateListOf<String>()
    private var loaded = false
    private fun prefs(c: Context) = Profiles.sp(c, "ipvio_resumelog")
    fun init(c: Context) {
        if (loaded) return
        loaded = true
        prefs(c).getString("l", null)?.split('\n')?.filter { it.isNotBlank() }?.let { lines.addAll(it) }
    }
    /** One log line. New lines are written in English (T-247); lines stored by older versions are German and are still translated (see DictO). */
    fun display(line: String): String {
        val i = line.indexOf("  ")
        return if (i < 0) Lang.tr(line) else line.substring(0, i) + "  " + Lang.tr(line.substring(i + 2))
    }

    /** Drops lines about these titles (a category was made private). Lines name a title by "#" + the last 4 id characters. */
    fun removeFor(c: Context, ids: Set<String>) {
        init(c)
        val tails = ids.mapTo(HashSet()) { it.takeLast(4) }
        if (lines.removeAll { l -> TAIL_RE.findAll(l).any { it.groupValues[1] in tails } })
            prefs(c).edit().putString("l", lines.joinToString("\n")).apply()
    }
    private val TAIL_RE = Regex("#([^\\s:]{1,4})")

    fun add(c: Context, msg: String) {
        init(c)
        val t = java.text.SimpleDateFormat("dd.MM. HH:mm:ss", java.util.Locale.US).format(java.util.Date())
        lines.add(0, "$t  $msg")
        while (lines.size > 25) lines.removeAt(lines.lastIndex)
        prefs(c).edit().putString("l", lines.joinToString("\n")).apply()
    }
}

object WatchStore {
    val entries = mutableStateListOf<Entry>()
    private fun prefs(c: Context) = Profiles.sp(c, "ipvio_watch")

    fun init(c: Context) {
        if (entries.isNotEmpty()) return
        entries.addAll(read(c))
    }

    private fun read(c: Context): List<Entry> {
        val s = prefs(c).getString("e", null) ?: return emptyList()
        val out = ArrayList<Entry>()
        try {
            val a = JSONArray(s)
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                out.add(Entry(o.getString("i"), o.getString("t"), o.getString("u"), o.getLong("p"), o.getLong("d"), o.getLong("ts"),
                    o.optInt("s"), o.optInt("e"), o.optBoolean("n")))
            }
        } catch (e: Exception) {
        }
        return out
    }

    /** Reads the entries again after the live sync (W-010b). Main thread. */
    fun reload(c: Context) {
        val l = read(c)
        if (l != entries.toList()) { entries.clear(); entries.addAll(l) }
    }

    /**
     * Remembers the state. Watched to the end: for series [next] (the next episode) is offered, otherwise the entry disappears.
     * Under 30 seconds nothing changes – a short peek does not delete an old resume point.
     */
    fun save(c: Context, e: Entry, next: Entry? = null) {
        if (PrivateCats.isPrivateId(e.itemId)) return   // private categories: no resume point, no log line (T-028)
        if (e.itemId.startsWith(JellyfinLogic.ID_PREFIX)) return   // T-709: the address holds the server token
        val fin = ResumeLogic.finished(e.pos, e.dur)
        val old = entries.firstOrNull { it.itemId == e.itemId }
        val what = e.title.take(40) + " #" + e.itemId.takeLast(4) + " " + (e.pos / 1000) + "s/" + (e.dur / 1000) + "s"
        if (!ResumeLogic.shouldSave(old != null, old?.season ?: 0, old?.ep ?: 0, e.season, e.ep, e.pos, fin)) {
            if (e.pos > 5000) ResumeLog.add(c, "skipped: $what")
            return
        }
        if (e.pos > 5000 && (fin || old == null || old.season != e.season || old.ep != e.ep || e.pos - old.pos > 60_000))
            ResumeLog.add(c, (if (fin) "finished: " else "saved: ") + what + (if (fin && next != null) "  → next S" + next.season + "E" + next.ep else ""))
        entries.removeAll { it.itemId == e.itemId }
        if (!fin) entries.add(0, e)
        else if (next != null) entries.add(0, next.copy(pos = 0L, dur = 0L, next = true))
        while (entries.size > 30) entries.removeAt(entries.lastIndex)
        persist(c)
    }

    /**
     * T-183: after episodes were marked as watched by hand, the entry moves on to [next] (or is removed when there is none).
     * Same result as a finished episode in the player.
     */
    fun advance(c: Context, itemId: String, next: Entry?) {
        entries.removeAll { it.itemId == itemId }
        if (next != null) entries.add(0, next.copy(pos = 0L, dur = 0L, next = true))
        persist(c)
    }

    /** Remove from "Continue watching" (menu key on the card). */
    fun remove(c: Context, itemId: String) {
        if (entries.removeAll { it.itemId == itemId }) persist(c)
    }

    /** T-633: "Undo" of [remove]: the entry with its position, [behind] entries before the end. */
    fun restore(c: Context, e: Entry, behind: Int) {
        if (PrivateCats.isPrivateId(e.itemId)) return
        val l = ResumeUndoLogic.restore(entries, e, behind) ?: return
        entries.clear(); entries.addAll(l)
        persist(c)
    }

    /** Removes several titles at once (a category was made private). */
    fun removeAll(c: Context, ids: Set<String>) {
        init(c)
        if (entries.removeAll { it.itemId in ids }) persist(c)
    }

    private fun persist(c: Context) {
        val a = JSONArray()
        for (x in entries) a.put(JSONObject().put("i", x.itemId).put("t", x.title).put("u", x.url)
            .put("p", x.pos).put("d", x.dur).put("ts", x.ts).put("s", x.season).put("e", x.ep).put("n", x.next))
        prefs(c).edit().putString("e", a.toString()).apply()
    }

    /**
     * What "Resume" plays: title and a CURRENT address from the loaded playlist
     * (providers change addresses on refresh; the stored one would then be dead).
     * T-622: an entry from a backup or another device has no stored address. A series must have its episodes loaded before;
     * an empty address means there is nothing to play, and the start of playback says why.
     */
    fun target(c: Context, item0: Item, e: Entry): Pair<String, String> {
        // Series with a placeholder: if the episodes are already loaded (series opened), Resume uses them
        val item = LazySeries.full(item0)
        if (item.kind == Kind.MOVIE && item.url.isNotBlank() && e.url.isNotBlank() && e.url != item.url)
            // T-530: watched in another language: resume in that language
            return e.title to PlayLangLogic.resumeUrl(item.url, item.lang, e.url, Sources.asVariants(Sources.withLanguages(item, PlaylistStore.channels)))
        if (item.kind != Kind.SERIES) return e.title to item.url.ifBlank { e.url }
        var s = e.season; var n = e.ep
        if (s == 0 && n == 0) ResumeLogic.seasonEp(e.title)?.let { s = it.first; n = it.second }
        val ep = item.episodes.firstOrNull { it.season == s && it.num == n }
        ResumeLog.add(c, "Resume #" + item.id.takeLast(4) + ": entry S" + e.season + "E" + e.ep + (if (e.next) " (next)" else "") + " at " + (e.pos / 1000) + "s → " + (if (ep != null) "plays S" + s + "E" + n else if (e.url.isNotBlank()) "episode not found, stored address" else "episode not found"))
        if (ep == null) return e.title to e.url
        val pref = VariantPref.get(c, item.id)
        return (item.title + " S" + s + "E" + n) to pickVariant(ep, pref.first, pref.second, pref.third, PlaybackPrefs.cap(c)).url
    }
}

/**
 * Progress per episode (for bars and "watched" in the episode list). One compact line per series;
 * the 150 most recently watched series are remembered.
 */
object EpProgress {
    private const val MAX_SERIES = 400
    private val cache = HashMap<String, LinkedHashMap<Long, ResumeLogic.EpPos>>()
    private fun prefs(c: Context) = Profiles.sp(c, "ipvio_eprog")

    @Synchronized
    fun of(c: Context, seriesId: String): Map<Long, ResumeLogic.EpPos> = load(c, seriesId)

    private fun load(c: Context, id: String): LinkedHashMap<Long, ResumeLogic.EpPos> =
        cache.getOrPut(id) { ResumeLogic.decode(prefs(c).getString(id, null)?.substringAfter('|')) }

    @Synchronized
    fun put(c: Context, seriesId: String, season: Int, ep: Int, posMs: Long, durMs: Long) {
        if (durMs <= 0 || PrivateCats.isPrivateId(seriesId)) return
        val m = load(c, seriesId)
        val v = ResumeLogic.EpPos((posMs / 1000).toInt(), (durMs / 1000).toInt())
        val k = ResumeLogic.key(season, ep)
        val old = m[k]
        // Once seen stays seen (peeking again does not reset the check mark)
        if (old != null && old.done && !v.done) return
        if (old == v) return
        m[k] = v
        store(c, seriesId, m)
    }

    /** Number of titles in the progress store (T-031 Trakt sync: new marks only fill free places). */
    @Synchronized
    fun count(c: Context): Int = prefs(c).all.size

    /** Size of the progress store: beyond it the oldest titles are forgotten. */
    fun capacity(): Int = MAX_SERIES

    /**
     * T-031 Trakt sync: marks [keys] as watched where the title has no progress for them yet. Existing entries (also an
     * episode the user is in the middle of) are never changed, and a title is only added when the store has room, so no
     * other title is forgotten for it.
     */
    @Synchronized
    fun addWatched(c: Context, seriesId: String, keys: Collection<Long>) {
        if (PrivateCats.isPrivateId(seriesId)) return
        val known = prefs(c).contains(seriesId)
        if (!known && prefs(c).all.size >= MAX_SERIES) return
        val m = load(c, seriesId)
        var changed = false
        for (k in keys) if (!m.containsKey(k)) { m[k] = ResumeLogic.EpPos(MARK_SECONDS, MARK_SECONDS); changed = true }
        if (changed) store(c, seriesId, m)
    }

    /** Length (seconds) of the placeholder progress that marks an episode as watched by hand. */
    private const val MARK_SECONDS = 60

    /**
     * Marks episodes ([keys] = [ResumeLogic.key]) as watched by hand, or resets them to "not watched".
     * A movie uses the key (0, 0).
     */
    @Synchronized
    fun mark(c: Context, seriesId: String, keys: Collection<Long>, seen: Boolean) {
        if (PrivateCats.isPrivateId(seriesId)) return   // No trace of private titles, as in put and addWatched
        val m = load(c, seriesId)
        for (k in keys) {
            if (seen) m[k] = ResumeLogic.EpPos(MARK_SECONDS, MARK_SECONDS) else m.remove(k)
        }
        if (m.isEmpty()) {
            cache.remove(seriesId)
            prefs(c).edit().remove(seriesId).apply()
        } else store(c, seriesId, m)
    }

    private fun store(c: Context, seriesId: String, m: Map<Long, ResumeLogic.EpPos>) {
        val p = prefs(c)
        val e = p.edit().putString(seriesId, System.currentTimeMillis().toString() + "|" + ResumeLogic.encode(m))
        if (p.all.size > MAX_SERIES) {
            // forget the oldest series
            p.all.entries.filter { it.key != seriesId }
                .sortedBy { (it.value as? String)?.substringBefore('|')?.toLongOrNull() ?: 0L }
                .take(p.all.size - MAX_SERIES).forEach { e.remove(it.key); cache.remove(it.key) }
        }
        e.apply()
    }

    @Synchronized
    fun clear(c: Context) {
        cache.clear()
        prefs(c).edit().clear().apply()
    }

    /** Forgets the cached series after the live sync (W-010b) has written merged progress into the file. */
    @Synchronized
    fun reload() {
        cache.clear()
    }
}

object Genres {
    private val NAMES = mapOf(
        28 to "Action", 12 to "Abenteuer", 35 to "Komödie", 80 to "Krimi", 99 to "Dokumentation",
        18 to "Drama", 10751 to "Familie", 14 to "Fantasy", 36 to "Historie", 27 to "Horror",
        10402 to "Musik", 9648 to "Mystery", 10749 to "Romantik", 878 to "Sci-Fi", 53 to "Thriller",
        10752 to "Krieg", 37 to "Western", 10759 to "Action", 10762 to "Kinder", 10763 to "Nachrichten",
        10764 to "Reality", 10765 to "Sci-Fi", 10766 to "Soap", 10767 to "Talk", 10768 to "Krieg"
    )

    fun categoriesOf(m: Meta): List<String> {
        val out = ArrayList<String>()
        val animation = 16 in m.genreIds
        if (animation && m.lang == "ja") out.add("Anime")
        else if (animation) out.add("Animation")
        for (g in m.genreIds) {
            if (g == 16) continue
            val n = NAMES[g] ?: continue
            if (n !in out) out.add(n)
        }
        return out
    }
}

object Classifier {
    /**
     * Limit for automatic genres: with very large libraries (over 60,000 movies and series – counted after the language filter)
     * querying all titles at TMDB would take hours and fill the working memory.
     * Then the app uses the provider's categories – without matching, fast and stable.
     */
    const val MAX_TITLES = 60_000
    fun supported(n: Int) = n <= MAX_TITLES

    /** True if the heap is more than 70 % full: then the matching is paused instead of crashing. */
    private fun lowMemory(): Boolean = Mem.heapTight(0.70)
    var progress by mutableIntStateOf(0)
    var total by mutableIntStateOf(0)
    var version by mutableIntStateOf(0)
    var running by mutableStateOf(false)
    var phase by mutableStateOf("Metadaten")

    // T-093: background priority (the detection runs for minutes on large lists; the screens come first)
    private val scope = CoroutineScope(SupervisorJob() + BgWork.io + BgWork.guard)
    private var job: Job? = null
    private val detection = PassSignal()

    /** T-666: returns when the detection of the current list has ended or given up (the daily refresh after it is not waited for). */
    suspend fun awaitDetection() = detection.await()

    /**
     * Starts the detection for a (new) list. A running pass is first ended cleanly,
     * so that after a filter change the old list never keeps running or the new one is skipped.
     * Runs on a background thread, not on the main thread.
     */
    fun restart(ctx: Context, all: List<Item>) {
        val app = ctx.applicationContext
        val old = job
        val pass = detection.begin()
        job = scope.launch {
            old?.cancelAndJoin()
            if (!MetaRepo.enabled() || all.isEmpty()) return@launch
            // T-108 (E19): database mode: the whole playlist decides, not the window in memory
            // T-291b: above MAX_TITLES not every title but a bounded target (newest titles and the user's titles)
            val vod = all.filter { it.kind == Kind.SERIES } + all.filter { it.kind == Kind.MOVIE }
            val dbTotal = PlaylistStore.dbVodTotal
            val items = ClassifierLogic.target(
                vod, dbTotal, MAX_TITLES, ClassifierLogic.GENRE_TARGET, PlaylistStore.userRefIds(app),
                { it.id }, { it.added }, { if (it.kind == Kind.SERIES) 0 else 1 })
            if (ClassifierLogic.bounded(dbTotal, MAX_TITLES) && dbTotal != null)
                note(ClassifierLogic.targetLine(dbTotal, items.size, MetaRepo.tmdbRequests.get()))
            run(app, items, vod, dbTotal) { pass.complete(Unit) }
        }.also { it.invokeOnCompletion { pass.complete(Unit) } }   // also when it ended early, failed or was cancelled
    }

    private fun stateOf(i: Item): ClassifierLogic.State {
        val m = MetaRepo.cached(i)
        return ClassifierLogic.state(m != null, MetaRepo.missed(i), m?.countries?.isEmpty() == true)
    }

    /** T-233: the counts in Settings > Diagnostics and in the log (tag IPVIO-META), so the effect can be measured. */
    private fun note(line: String) {
        runCatching { Diag.note(line) }
        runCatching { android.util.Log.i("IPVIO-META", line) }
    }

    /** [items] = what the detection works on; [library] = every movie and series of the list in hand. */
    private suspend fun run(ctx: Context, items: List<Item>, library: List<Item>, dbTotal: Int?, detected: () -> Unit) {
        if (!MetaRepo.enabled() || !supported(items.size)) return
        running = true
        try {
            // Load stored results in one go (instead of one file per title): only really new titles are queried
            MetaRepo.loadIndex(ctx)
            phase = "Metadaten"
            // T-233: one step per title (genres and countries together). New titles and titles still without a country
            // are worked on; before, the countries came in a second pass that rarely got to run on a large list.
            val states = items.map { stateOf(it) }
            val todo = items.filterIndexed { x, _ -> ClassifierLogic.needsWork(states[x]) }
            total = items.size
            progress = items.size - todo.size
            val t0 = System.currentTimeMillis()
            val req0 = MetaRepo.tmdbRequests.get()
            note(ClassifierLogic.line("start", ClassifierLogic.counts(states)))
            if (todo.isNotEmpty()) version++   // nothing new: no home rebuild
            // T-096: fewer requests at once and a longer pause on weak devices; the version still steps about every 96 titles
            val light = DevicePerf.profile.reduceVisuals || DevicePerf.profile.genreDelayMs >= DevicePerfLogic.GENRE_DELAY_LIGHT_MS
            val batch = CalmLogic.genreBatch(light)
            val step = CalmLogic.batchesPerStep(batch)
            var n = 0
            var sinceSave = 0
            var lastSave = System.currentTimeMillis()
            var waitNoted = false
            MetaRepo.keyRejected = false
            // false = stop the pass (memory or key)
            suspend fun batches(titles: List<Item>, work: suspend (Item) -> Unit, stillOpen: (Item) -> Boolean, finished: (Int) -> Unit): Boolean {
                for (chunk in titles.chunked(batch)) {
                    if (lowMemory()) { MetaRepo.trim(); if (lowMemory()) { version++; return false } }
                    // T-381: a title counts when TMDB answered; without an answer the pass waits and tries it again
                    var open = chunk
                    var attempt = 1
                    while (true) {
                        val failures = MetaRepo.transientFailures.get()
                        coroutineScope { open.map { async { work(it) } }.awaitAll() }
                        if (MetaRepo.keyRejected) { note("Genre detection stopped: TMDB refused the key"); return false }
                        val step = ClassifierLogic.settle(open, MetaRepo.transientFailures.get() != failures, stillOpen)
                        finished(step.finished)
                        sinceSave += step.finished
                        if (step.retry.isEmpty() || attempt >= ClassifierLogic.MAX_ATTEMPTS) break
                        if (!waitNoted) { waitNoted = true; note("Genre detection waits: no answer from TMDB") }
                        open = step.retry
                        kotlinx.coroutines.delay(ClassifierLogic.retryDelayMs(attempt))
                        attempt++
                        while (AppNav.playing) kotlinx.coroutines.delay(2000)
                    }
                    n++
                    if (n % step == 0) version++
                    // Gentle on weak boxes: short pause between batches, and none at all while something plays
                    kotlinx.coroutines.delay(CalmLogic.genrePauseMs(light))
                    while (AppNav.playing) kotlinx.coroutines.delay(2000)
                    // T-096: no requests while the viewer presses keys (at most 30 s per batch)
                    Calm.await(CalmLogic.QUIET_MS, CalmLogic.PAUSE_MAX_MS)
                    if (ClassifierLogic.saveDue(sinceSave, System.currentTimeMillis() - lastSave)) {
                        MetaRepo.saveIndex(ctx)
                        sinceSave = 0
                        lastSave = System.currentTimeMillis()
                    }
                }
                return true
            }
            if (!batches(todo, { MetaRepo.basic(ctx, it); MetaRepo.fillCountry(ctx, it) },
                    { ClassifierLogic.needsWork(stateOf(it)) }, { progress += it })) return
            if (todo.isNotEmpty()) { version++; MetaRepo.saveIndex(ctx) }
            note(ClassifierLogic.line("end", ClassifierLogic.counts(items.map { stateOf(it) }),
                MetaRepo.tmdbRequests.get() - req0, System.currentTimeMillis() - t0))
            // T-511: then today's slice of the old entries, without the badge
            running = false
            detected()
            // first forget what left the playlist, so it is not fetched again
            if (MetaRefreshLogic.wholeList(library.size, dbTotal)) {
                val dropped = MetaRepo.dropGone(library.mapTo(HashSet(library.size)) { it.mk }, System.currentTimeMillis())
                if (dropped > 0) { MetaRepo.saveIndex(ctx); note("Metadata cleanup: $dropped titles left the playlist") }
            }
            val titles = items.distinctBy { it.mk }
            val due = MetaRefreshLogic.plan(titles, System.currentTimeMillis(), MetaRepo::stamp, MetaRepo::missed)
            if (due.isEmpty()) return
            val roundStart = System.currentTimeMillis()
            var changed = false
            var fetched = 0
            batches(due, { if (MetaRepo.refresh(ctx, it)) changed = true }, { MetaRepo.stamp(it)?.let { s -> s < roundStart } == true }, { fetched += it })
            if (changed) version++
            MetaRepo.saveIndex(ctx)
            note("Metadata refresh: ${due.size} due today, $fetched done, ${titles.size} titles")
        } finally {
            running = false
            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { MetaRepo.saveIndex(ctx) }
        }
    }
}
