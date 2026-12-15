package com.sidequest.widgetmaker.data

import android.content.Context
import com.sidequest.widgetmaker.spec.DesignParser
import com.sidequest.widgetmaker.spec.SavedDesign
import com.sidequest.widgetmaker.spec.Backdrop
import com.sidequest.widgetmaker.spec.Look
import com.sidequest.widgetmaker.spec.TapKind
import com.sidequest.widgetmaker.spec.WidgetShape
import com.sidequest.widgetmaker.spec.WidgetTheme
import kotlinx.serialization.builtins.ListSerializer
import java.io.File

/**
 * Saved designs (a JSON file), which design each placed widget shows, and the
 * API key. Everything stays on the phone.
 */
class DesignStore(context: Context) {
    private val file = File(context.filesDir, "designs.json")
    private val prefs = context.getSharedPreferences("widget_maker", Context.MODE_PRIVATE)
    private val serializer = ListSerializer(SavedDesign.serializer())

    /** Newest first. */
    fun all(): List<SavedDesign> = synchronized(LOCK) {
        if (!file.exists()) return emptyList()
        runCatching { DesignParser.json.decodeFromString(serializer, file.readText()) }
            .getOrDefault(emptyList())
            // Ready-made designs saved as is follow the app's latest version of them.
            .map { it.latest() }
            .sortedByDescending { it.createdAt }
    }

    fun get(id: String): SavedDesign? = all().firstOrNull { it.id == id }

    fun save(design: SavedDesign) = synchronized(LOCK) {
        val list = all().filterNot { it.id == design.id } + design
        writeAtomically(DesignParser.json.encodeToString(serializer, list))
    }

    fun delete(id: String) = synchronized(LOCK) {
        writeAtomically(DesignParser.json.encodeToString(serializer, all().filterNot { it.id == id }))
        setFavorite(id, false)
    }

    /** Designs you starred in Your designs: listed first, and left out when picking several to delete. */
    val favorites: Set<String> get() = prefs.getStringSet("favorites", null)?.toSet() ?: emptySet()

    fun setFavorite(id: String, on: Boolean) {
        val now = if (on) favorites + id else favorites - id
        prefs.edit().putStringSet("favorites", now).apply()
    }

    /** The design a placed widget shows: the one picked for it, else the newest. */
    fun designFor(appWidgetId: Int): SavedDesign? = pickedFor(appWidgetId) ?: all().firstOrNull()

    /** The design picked for a widget, if one was (and still exists). */
    fun pickedFor(appWidgetId: Int): SavedDesign? = prefs.getString(widgetKey(appWidgetId), null)?.let { get(it) }

    fun assign(appWidgetId: Int, designId: String) {
        prefs.edit().putString(widgetKey(appWidgetId), designId).apply()
    }

    /**
     * Which designs are on the home screen, and on how many widgets, given the
     * widgets that are there now ([liveIds]). Settings kept for widgets that
     * have since been removed are cleared on the way (in case the launcher
     * didn't say it removed them).
     */
    fun placed(liveIds: IntArray): Map<String, Int> {
        val live = liveIds.toSet()
        prefs.all.keys.mapNotNull { key -> WIDGET_KEY.matchEntire(key)?.groupValues?.get(1)?.toIntOrNull() }
            .filter { it !in live }.distinct().forEach(::forget)
        return live.mapNotNull { designFor(it)?.id }.groupingBy { it }.eachCount()
    }

    fun forget(appWidgetId: Int) {
        val edit = prefs.edit().remove(widgetKey(appWidgetId)).remove("widget_theme_$appWidgetId")
            .remove("widget_shape_$appWidgetId").remove("widget_bounds_$appWidgetId").remove("widget_hidden_devices_$appWidgetId")
        prefs.all.keys.filter { it.startsWith("widget_bounds_${appWidgetId}_") }.forEach { edit.remove(it) }
        edit.apply()
    }

    /** How every widget is colored (Settings). */
    var theme: WidgetTheme
        get() = prefs.getString("widget_theme", null)
            ?.let { runCatching { WidgetTheme.valueOf(it) }.getOrNull() }?.let(WidgetTheme::current) ?: WidgetTheme.expressive
        set(value) = prefs.edit().putString("widget_theme", value.name).apply()

    /** A placed widget's own theme, if one was picked in its settings; otherwise the app's. */
    fun themeFor(appWidgetId: Int): WidgetTheme =
        prefs.getString("widget_theme_$appWidgetId", null)
            ?.let { runCatching { WidgetTheme.valueOf(it) }.getOrNull() }?.let(WidgetTheme::current) ?: theme

    /** Whether a widget has its own theme (rather than following the app's). */
    fun hasOwnTheme(appWidgetId: Int) = prefs.contains("widget_theme_$appWidgetId")

    /** Sets a widget's own theme; null makes it follow the app's again. */
    fun setThemeFor(appWidgetId: Int, theme: WidgetTheme?) {
        prefs.edit().apply {
            if (theme == null) remove("widget_theme_$appWidgetId") else putString("widget_theme_$appWidgetId", theme.name)
        }.apply()
    }

    /**
     * The style an Ambient widget takes while nothing is playing (held down in its settings). One UI's frost
     * unless another was picked; never Ambient itself.
     */
    fun ambientRestFor(appWidgetId: Int): WidgetTheme =
        prefs.getString("ambient_rest_$appWidgetId", null)
            ?.let { runCatching { WidgetTheme.valueOf(it) }.getOrNull() }?.let(WidgetTheme::current)
            ?.takeIf { it != WidgetTheme.ambient } ?: WidgetTheme.oneui

    fun setAmbientRestFor(appWidgetId: Int, theme: WidgetTheme) =
        prefs.edit().putString("ambient_rest_$appWidgetId", theme.name).apply()

    /** The app picked for a tap kind (a package name, or "web"); null means ask (or use the system default). */
    fun tapApp(kind: TapKind): String? = prefs.getString("tap_app_${kind.name}", null)

    fun setTapApp(kind: TapKind, choice: String?) {
        prefs.edit().apply {
            if (choice == null) remove("tap_app_${kind.name}") else putString("tap_app_${kind.name}", choice)
        }.apply()
    }

    /** How all widgets look (Settings → Widget look). */
    var look: Look
        get() {
            val raw = prefs.getString("look", null)
            // Decoded once per saved value: every preview reads it as it draws.
            lastLook?.let { (text, look) -> if (text == raw) return look }
            val look = raw?.let { runCatching { DesignParser.json.decodeFromString(Look.serializer(), it) }.getOrNull() } ?: Look()
            lastLook = raw to look
            return look
        }
        set(value) = prefs.edit().putString("look", DesignParser.json.encodeToString(Look.serializer(), value)).apply()

    /** A widget's own shape (its settings), or null for its design's. */
    /** Devices (by name) this widget leaves out of its device batteries. */
    fun hiddenDevices(appWidgetId: Int): Set<String> = prefs.getStringSet("widget_hidden_devices_$appWidgetId", null)?.toSet().orEmpty()

    fun setDeviceHidden(appWidgetId: Int, name: String, hidden: Boolean) {
        val now = hiddenDevices(appWidgetId).let { if (hidden) it + name else it - name }
        prefs.edit().putStringSet("widget_hidden_devices_$appWidgetId", now).apply()
    }

    fun shapeFor(appWidgetId: Int): WidgetShape? =
        prefs.getString("widget_shape_$appWidgetId", null)?.let { runCatching { WidgetShape.valueOf(it) }.getOrNull() }

    fun setShapeFor(appWidgetId: Int, shape: WidgetShape?) {
        prefs.edit().apply {
            if (shape == null) remove("widget_shape_$appWidgetId") else putString("widget_shape_$appWidgetId", shape.name)
        }.apply()
    }

    /** Where a widget's panel is on the home screen, in pixels (learned when it's tapped), for the One UI blur. */
    /**
     * Where a widget is on [screen] (like "1080x2400"), learned from a tap.
     * Each screen keeps its own (a foldable's cover and inner screens differ);
     * a place saved before screens were told apart is used until a tap
     * teaches this screen's.
     */
    fun boundsFor(appWidgetId: Int, screen: String? = null): Backdrop.Box? {
        val raw = screen?.let { prefs.getString("widget_bounds_${appWidgetId}_$it", null) }
            ?: prefs.getString("widget_bounds_$appWidgetId", null)
        return raw?.split(',')?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size == 4 }?.let { Backdrop.Box(it[0], it[1], it[2], it[3]) }
    }

    /** Whether this widget's place on [screen] was learned (else the blur guesses the middle of the screen). */
    fun knowsPlace(appWidgetId: Int, screen: String) = prefs.contains("widget_bounds_${appWidgetId}_$screen")

    /** Notes what a tap on the widget's panel said about where it is ([box] null: the launcher didn't say). */
    fun noteTap(appWidgetId: Int, box: Backdrop.Box?, screen: String) {
        val time = java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("h:mm a", java.util.Locale.US))
        val said = box?.let { "at ${it.left},${it.top}, ${it.right - it.left}×${it.bottom - it.top} px on a $screen screen" }
            ?: "but the home screen didn't say where the widget is"
        prefs.edit().putString("widget_tap_$appWidgetId", "Last tap $time, $said.").apply()
    }

    /** What the last tap on the widget's panel said, or null before the first one. */
    fun lastTap(appWidgetId: Int): String? = prefs.getString("widget_tap_$appWidgetId", null)

    /** Forgets where a widget is on every screen, so its next tap (anywhere on it) learns it again. */
    fun forgetPlace(appWidgetId: Int) {
        val keys = prefs.all.keys.filter { it == "widget_bounds_$appWidgetId" || it.startsWith("widget_bounds_${appWidgetId}_") }
        prefs.edit().apply { keys.forEach(::remove) }.apply()
    }

    /** Saves a widget's place on [screen]; true if it changed. */
    fun setBoundsFor(appWidgetId: Int, box: Backdrop.Box, screen: String): Boolean {
        if (knowsPlace(appWidgetId, screen) && boundsFor(appWidgetId, screen) == box) return false
        prefs.edit().putString("widget_bounds_${appWidgetId}_$screen", "${box.left},${box.top},${box.right},${box.bottom}").apply()
        return true
    }

    var apiKey: String
        get() = prefs.getString("api_key", "").orEmpty()
        set(value) = prefs.edit().putString("api_key", value.trim()).apply()

    private fun writeAtomically(text: String) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(text)
        tmp.renameTo(file)
    }

    private fun widgetKey(appWidgetId: Int) = "widget_$appWidgetId"

    private companion object {
        /** The last widget look decoded, with the text it came from: every preview reads it as it draws. */
        @Volatile var lastLook: Pair<String?, Look>? = null
        val LOCK = Any()
        val WIDGET_KEY = Regex("widget_(?:theme_|shape_|bounds_)?(-?\\d+)(?:_\\d+x\\d+)?")
    }
}
