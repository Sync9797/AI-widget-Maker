package com.sidequest.widgetmaker.data

import android.content.Context
import com.sidequest.widgetmaker.spec.DesignParser
import com.sidequest.widgetmaker.spec.LockDesign
import kotlinx.serialization.builtins.ListSerializer

/** The lock screen designs Claude made, and which design each lock screen widget shows. */
class LockStore(context: Context) {
    private val prefs = context.getSharedPreferences("lock", Context.MODE_PRIVATE)

    /** Claude's designs, newest first. */
    fun custom(): List<LockDesign> = prefs.getString("custom", null)
        ?.let { runCatching { DesignParser.json.decodeFromString(ListSerializer(LockDesign.serializer()), it) }.getOrNull() }
        .orEmpty()

    /** Every design to pick from: the ready-made ones, then Claude's. */
    fun all(): List<LockDesign> = LockDesign.PRESETS + custom()

    fun save(design: LockDesign) = setCustom(listOf(design) + custom().filter { it.id != design.id })

    fun delete(id: String) = setCustom(custom().filter { it.id != id })

    private fun setCustom(list: List<LockDesign>) =
        prefs.edit().putString("custom", DesignParser.json.encodeToString(ListSerializer(LockDesign.serializer()), list)).apply()

    /** The design new lock widgets (and those with no pick of their own) show. */
    var defaultId: String
        get() = prefs.getString("default", null) ?: LockDesign.GLANCE
        set(value) = prefs.edit().putString("default", value).apply()

    fun designFor(appWidgetId: Int): LockDesign {
        val all = all()
        val id = prefs.getString("widget_$appWidgetId", null) ?: defaultId
        return all.firstOrNull { it.id == id } ?: all.first { it.id == defaultId.takeIf { d -> all.any { it.id == d } } ?: LockDesign.GLANCE }
    }

    fun assign(appWidgetId: Int, id: String) = prefs.edit().putString("widget_$appWidgetId", id).apply()

    fun forget(appWidgetId: Int) = prefs.edit().remove("widget_$appWidgetId").apply()
}
