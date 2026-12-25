package com.sidequest.widgetmaker.ui

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sidequest.widgetmaker.ai.ClaudeApp
import com.sidequest.widgetmaker.ai.LockPrompts
import com.sidequest.widgetmaker.ai.WidgetDesigner
import com.sidequest.widgetmaker.data.DesignStore
import com.sidequest.widgetmaker.data.LockStore
import com.sidequest.widgetmaker.feeds.Feeds
import com.sidequest.widgetmaker.spec.LockDesign
import com.sidequest.widgetmaker.spec.LockGlance
import com.sidequest.widgetmaker.widget.LockWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Bumped when the lock designs or picks change, so the section redraws. */
private val lockRev = mutableIntStateOf(0)

/** The Lock section: how to add a lock screen widget, the designs to pick from, and making one with Claude. */
internal fun LazyStaggeredGridScope.LockItems() {
    item(key = "lock-how", span = StaggeredGridItemSpan.FullLine) { LockHowCard() }
    item(key = "lock-make", span = StaggeredGridItemSpan.FullLine) { LockMakeCard() }
    item(key = "lock-designs", span = StaggeredGridItemSpan.FullLine) { LockDesigns() }
}

@Composable
private fun LockHowCard() {
    InfoCard(
        "One UI lock screen widgets",
        "You can have up to three: Lock screen widget 1, 2 and 3, each showing the design you give it with Use. On your " +
            "lock screen: touch and hold, tap Edit, tap the widgets under the clock and add them from AI Widget Maker (1x1 " +
            "or 2x1). They show in one color, matching your clock.",
    )
}

@Composable
private fun LockDesigns() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val rev = lockRev.intValue
    val store = remember { LockStore(context) }
    val designs = remember(rev) { store.all() }
    var placed by remember { mutableStateOf<Set<Int>>(emptySet()) }
    LaunchedEffect(rev) { placed = LockWidget.placedSlots(context) }
    val values = PreviewTokens.state(context).collectAsState().value.values()
    val slots = (1..LockStore.SLOTS).toList()
    val shownIn = remember(rev) { slots.associateWith { store.designForSlot(it).id } }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        designs.forEach { design ->
            val inSlots = slots.filter { shownIn[it] == design.id }
            LockDesignCard(
                design = design,
                glance = design.show(values),
                status = inSlots.takeIf { it.isNotEmpty() }?.let { list ->
                    "Lock widget " + list.joinToString(", ") + if (list.any { it in placed }) " · on your lock screen" else ""
                },
                slots = slots.map { slot ->
                    slot to "Lock widget $slot · now ${designs.firstOrNull { it.id == shownIn[slot] }?.name ?: "Glance"}" + if (slot in placed) " (placed)" else ""
                },
                onUse = { slot ->
                    scope.launch {
                        withContext(Dispatchers.IO) { store.assignSlot(slot, design.id) }
                        lockRev.intValue++
                        useDesign(context, design)
                    }
                },
                onDelete = if (design.custom) ({
                    store.delete(design.id)
                    store.unassign(design.id)
                    lockRev.intValue++
                    scope.launch { LockWidget.refreshAll(context) }
                }) else null,
            )
        }
    }
}

/** Fetches what [design] needs (its coins) and redraws the lock widgets. */
private suspend fun useDesign(context: Context, design: LockDesign) {
    val app = context.applicationContext
    withContext(Dispatchers.IO) {
        val need = LockDesign.coins(design)
        if (need.isNotEmpty()) {
            val feeds = Feeds(app)
            val s = feeds.settings
            val missing = need - s.coins.map { it.uppercase() }.toSet()
            if (missing.isNotEmpty()) feeds.settings = s.copy(coins = s.coins + missing)
            runCatching { feeds.refresh(setOf("crypto")) }
        }
    }
    LockWidget.refreshAll(app)
    LockWidget.publishPreviews(app)
}

@Composable
private fun LockDesignCard(
    design: LockDesign,
    glance: LockGlance,
    status: String?,
    slots: List<Pair<Int, String>>,
    onUse: (Int) -> Unit,
    onDelete: (() -> Unit)?,
) {
    Card(Modifier.fillMaxWidth(), border = cardEdge()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(design.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val note = status ?: if (design.id == LockDesign.GLANCE) "Changes to what matters now" else if (design.custom) "Made with Claude" else null
                    note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = if (status != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                var menu by remember { mutableStateOf(false) }
                Box {
                    FilledTonalButton(onClick = { menu = true }) { Text("Use") }
                    // Which of the three lock widgets shows it.
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        slots.forEach { (slot, label) -> DropdownMenuItem(text = { Text(label) }, onClick = { menu = false; onUse(slot) }) }
                    }
                }
            }
            // Both sizes, on a stand-in for the wallpaper.
            Row(
                Modifier.fillMaxWidth().background(
                    Brush.linearGradient(listOf(Color(0xFF3A4A6B), Color(0xFF1A2033))), RoundedCornerShape(18.dp),
                ).padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LockPreview(glance, small = true)
                LockPreview(glance, small = false)
            }
            onDelete?.let { delete ->
                Row {
                    if (design.prompt.isNotBlank()) Text("“${design.prompt}”", Modifier.weight(1f).align(Alignment.CenterVertically), style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    else Spacer(Modifier.weight(1f))
                    TextButton(onClick = delete) { Text("Delete") }
                }
            }
        }
    }
}

/** A lock widget as the phone draws it: white, at 1x1 (icon over value) or 2x1 (icon beside two lines). */
@Composable
fun LockPreview(glance: LockGlance, small: Boolean) {
    val white = Color.White
    if (small) {
        Column(Modifier.size(60.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            LockBadge(glance, if (glance.ring != null) 30 else 20)
            if (glance.short.isNotEmpty()) Text(glance.short, color = white, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    } else {
        Row(Modifier.width(150.dp).padding(horizontal = 8.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            LockBadge(glance, if (glance.ring != null) 32 else 22)
            Spacer(Modifier.width(8.dp))
            Column {
                Text(glance.title, color = white, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                glance.detail?.let { Text(it, color = white.copy(alpha = 0.85f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
    }
}

@Composable
private fun LockBadge(glance: LockGlance, sizeDp: Int) {
    Box(Modifier.size(sizeDp.dp), contentAlignment = Alignment.Center) {
        glance.ring?.let { ring ->
            Canvas(Modifier.size(sizeDp.dp)) {
                val w = 3.dp.toPx()
                val box = Size(size.width - w, size.height - w)
                drawArc(Color.White.copy(alpha = 0.35f), 0f, 360f, false, Offset(w / 2, w / 2), box, style = Stroke(w))
                if (ring > 0f) drawArc(Color.White, -90f, 360f * ring.coerceIn(0.02f, 1f), false, Offset(w / 2, w / 2), box, style = Stroke(w, cap = StrokeCap.Round))
            }
        }
        Icon(
            painterResource(LockWidget.iconFor(glance.icon)), null,
            Modifier.size(if (glance.ring != null) (sizeDp / 2).dp else sizeDp.dp), tint = Color.White,
        )
    }
}

/** Describing a lock screen widget for Claude to design: with an API key at once, else through the Claude app. */
@Composable
private fun LockMakeCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var waiting by rememberSaveable { mutableStateOf<String?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    var made by remember { mutableStateOf<String?>(null) }
    val free = remember { DesignStore(context).apiKey.isBlank() }
    fun keep(reply: String, description: String) {
        try {
            val design = LockDesign.parse(reply, "lock_" + System.currentTimeMillis(), description)
            LockStore(context).save(design)
            lockRev.intValue++
            made = "Made “${design.name}”. Tap Use on it below."
            problem = null
            waiting = null
            text = ""
        } catch (e: LockDesign.Companion.Invalid) {
            problem = e.message
        }
    }
    Card(Modifier.fillMaxWidth(), border = cardEdge()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Make one with Claude", style = MaterialTheme.typography.titleLarge)
            val description = waiting
            if (description == null) {
                OutlinedTextField(
                    value = text, onValueChange = { text = it }, modifier = Modifier.fillMaxWidth(), minLines = 2,
                    placeholder = { Text("My resting heart rate, or Bitcoin with the day's change…") },
                )
                BusyButton(if (free) "Design in Claude (free)" else "Design it", busy = busy, enabled = text.isNotBlank()) {
                    val sources = Feeds(context).settings.summary()
                    if (free) {
                        ClaudeApp.send(context, LockPrompts.forChat(text, sources))
                        waiting = text
                        problem = null
                    } else {
                        busy = true
                        problem = null
                        val key = DesignStore(context).apiKey
                        val asked = text
                        scope.launch {
                            try {
                                keep(WidgetDesigner(key).lockDesign(asked, sources), asked)
                            } catch (e: WidgetDesigner.DesignFailed) {
                                problem = e.message
                            } catch (e: Exception) {
                                problem = "Something went wrong: ${e.message}"
                            }
                            busy = false
                        }
                    }
                }
            } else {
                Text("Sent to Claude: “$description”. Copy Claude's whole reply, then come back and paste it.", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = {
                        val pasted = ClaudeApp.pasted(context)
                        when {
                            pasted.isNullOrBlank() -> problem = "Nothing is copied yet. Copy Claude's whole reply, then tap Paste design."
                            pasted.trim() == LockPrompts.forChat(description, Feeds(context).settings.summary()).trim() ->
                                problem = "That's still the request. Send it to Claude, then copy Claude's reply."
                            else -> keep(pasted, description)
                        }
                    }) { Text("Paste design") }
                    OutlinedButton(onClick = { ClaudeApp.send(context, LockPrompts.forChat(description, Feeds(context).settings.summary())) }) { Text("Send again") }
                    TextButton(onClick = { waiting = null; problem = null }) { Text("Cancel") }
                }
            }
            problem?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            made?.let { Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall) }
            if (free && description == null) {
                Text("Opens the Claude app (or claude.ai) with your request; a free account works.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
