package com.sidequest.widgetmaker.data

import android.content.Context
import com.sidequest.widgetmaker.spec.DesignParser
import com.sidequest.widgetmaker.spec.LockDesign
import kotlinx.serialization.builtins.ListSerializer

/**
 * The lock screen designs Claude made, and which design each of the three lock screen widgets (slots 1 to 3, one
 * widget provider each) shows.
 */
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

    /** The id of the design [slot] shows (slot 1 keeps the pick made before there were three). */
    fun slotId(slot: Int): String = prefs.getString("slot_$slot", null)
        ?: (if (slot == 1) prefs.getString("default", null) else null)
        ?: DEFAULTS.getOrElse(slot - 1) { LockDesign.GLANCE }

    /** The design [slot] shows, or Glance if its design was deleted. */
    fun designForSlot(slot: Int): LockDesign {
        val all = all()
        return all.firstOrNull { it.id == slotId(slot) } ?: all.first { it.id == LockDesign.GLANCE }
    }

    fun assignSlot(slot: Int, id: String) = prefs.edit().putString("slot_$slot", id).apply()

    /** Puts back the slots that showed [id] (a design being deleted) to Glance. */
    fun unassign(id: String) = (1..SLOTS).filter { slotId(it) == id }.forEach { assignSlot(it, LockDesign.GLANCE) }

    companion object {
        const val SLOTS = 3

        /** What each slot shows until picked: three different things at once. */
        val DEFAULTS = listOf(LockDesign.GLANCE, "weather", "missed")
    }
}
