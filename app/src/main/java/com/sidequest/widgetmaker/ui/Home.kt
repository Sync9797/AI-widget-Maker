package com.sidequest.widgetmaker.ui

import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.runtime.produceState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.nativeCanvas
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sidequest.widgetmaker.spec.SavedDesign
import com.sidequest.widgetmaker.spec.Starters
import com.sidequest.widgetmaker.spec.WidgetTheme

/**
 * The app's sections, in the bottom bar (phones) or the side rail (tablets, open foldables). Settings isn't in the bar:
 * it opens from the gear at the top right of Widgets.
 */
enum class Page(val label: String, val title: String, val icon: ImageVector, val inBar: Boolean = true) {
    Widgets("Widgets", "Widgets", Icons.Filled.Home),
    Create("Create", "AI Creator", Icons.Filled.Create),
    Active("Active", "Active widgets", Icons.Filled.CheckCircle),
    Mine("Mine", "Your designs", Icons.Filled.Favorite),
    Lock("Lock", "Lock screen", Icons.Filled.Lock),
    Settings("Settings", "Settings", Icons.Filled.Settings, inBar = false),
}

/** Screens at least this wide get the side rail and two columns. */
private val WIDE = 600.dp

@Composable
fun MakerScreen(viewModel: MakerViewModel, start: Page = Page.Widgets) {
    val state by viewModel.state.collectAsState()
    var section by rememberSaveable { mutableStateOf(start) }
    fun go(to: Page) {
        if (section == Page.Settings && to != Page.Settings) viewModel.clearSourcesStatus()
        if (to != Page.Mine) pickedDesigns.value = emptySet()
        section = to
    }
    // The app opens on the widget gallery; back from any other section returns there first.
    BackHandler(enabled = section != Page.Widgets) { go(Page.Widgets) }
    // Back from an open category returns to the category menu first.
    BackHandler(enabled = section == Page.Widgets && openCategory.value != null) { openCategory.value = null }
    // Back while picking designs to delete stops picking.
    BackHandler(enabled = section == Page.Mine && pickedDesigns.value.isNotEmpty()) { pickedDesigns.value = emptySet() }
    // Starting from a ready-made design, editing one or using one again opens it in the creator.
    val making = state.draft != null || state.chat != null
    // Where it was opened from (a category of the gallery, your designs), so back returns there.
    var cameFrom by rememberSaveable { mutableStateOf<Page?>(null) }
    LaunchedEffect(making) {
        if (making) {
            if (section != Page.Create) cameFrom = section
            section = Page.Create
        } else cameFrom = null
    }
    // Back from a design opened elsewhere puts it down and goes back to that menu, not to the creator.
    BackHandler(enabled = section == Page.Create && state.draft != null && state.chat == null && cameFrom != null) {
        val to = cameFrom ?: Page.Create
        viewModel.discardDraft()
        go(to)
    }
    // Picking a design for a widget opens the gallery; once picked, back to the home screen.
    LaunchedEffect(state.assignTo) { if (state.assignTo != null) section = Page.Widgets }
    val activity = androidx.compose.ui.platform.LocalContext.current as? android.app.Activity
    LaunchedEffect(state.assigned) { if (state.assigned) activity?.finish() }

    // A Surface, so text everywhere takes the theme's color (the wide layout has no Scaffold to set it).
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
    // A soft glow of the accent color from the top corner, so the background has depth rather than a flat fill.
    val glow = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
    BoxWithConstraints(
        Modifier.fillMaxSize().background(
            Brush.radialGradient(listOf(glow, Color.Transparent), center = androidx.compose.ui.geometry.Offset(0f, 0f), radius = 1400f),
        ),
    ) {
        val wide = maxWidth >= WIDE
        val columns = if (wide) 2 else 1
        if (wide) {
            // Like not-NOOP on a big screen: the content, with a floating rail at the right edge.
            Row(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding()) {
                Box(Modifier.weight(1f).fillMaxHeight()) { SectionContent(section, state, viewModel, columns, ::go) }
                Rail(section, ::go, Modifier.align(Alignment.CenterVertically).padding(end = 16.dp, start = 8.dp))
            }
        } else {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = { BottomBar(section, ::go) },
            ) { padding ->
                Box(Modifier.fillMaxSize().padding(padding).imePadding()) { SectionContent(section, state, viewModel, columns, ::go) }
            }
        }
    }
    }
}

@Composable
private fun BottomBar(current: Page, onGo: (Page) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Page.entries.filter { it.inBar }.forEach { s ->
            NavigationBarItem(
                selected = s == current,
                onClick = { onGo(s) },
                icon = { Icon(s.icon, contentDescription = null) },
                label = { Text(s.label, maxLines = 1) },
            )
        }
    }
}

/** A floating pill of sections, at the right edge of a big screen. */
@Composable
private fun Rail(current: Page, onGo: (Page) -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.width(88.dp),
        shape = RoundedCornerShape(44.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 3.dp,
        shadowElevation = 6.dp,
    ) {
        Column(
            Modifier.padding(vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Page.entries.filter { it.inBar }.forEach { s ->
                NavigationRailItem(
                    selected = s == current,
                    onClick = { onGo(s) },
                    icon = { Icon(s.icon, contentDescription = null) },
                    label = { Text(s.label, maxLines = 1) },
                )
            }
        }
    }
}

@Composable
private fun SectionContent(section: Page, state: MakerState, viewModel: MakerViewModel, columns: Int, onGo: (Page) -> Unit) {
    when (section) {
        Page.Create -> Sheet(section, columns) { CreateItems(state, viewModel) }
        Page.Widgets -> Sheet(section, columns, onSettings = { onGo(Page.Settings) }) { WidgetsItems(state, viewModel) }
        Page.Active -> Sheet(section, columns) { ActiveItems(state, viewModel, onGo) }
        Page.Mine -> Sheet(section, columns) { MineItems(state, viewModel, onGo) }
        Page.Lock -> Sheet(section, columns) { LockItems() }
        // Settings has no tab, so a back arrow beside its title returns to Widgets.
        Page.Settings -> SettingsContent(viewModel, state, columns, header = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.IconButton(onClick = { onGo(Page.Widgets) }, modifier = Modifier.padding(top = 16.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                SectionHeader(Page.Settings)
            }
        })
    }
}

/**
 * A section's page: its header across the top, then its cards in [columns] columns, each column
 * filling up independently (so a tall card doesn't leave a gap beside it).
 */
@Composable
private fun Sheet(section: Page, columns: Int, onSettings: (() -> Unit)? = null, items: LazyStaggeredGridScope.() -> Unit) {
    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(columns),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalItemSpacing = 14.dp,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "header", span = StaggeredGridItemSpan.FullLine) { SectionHeader(section, onSettings) }
        items()
    }
}

/** A section's title, big and bold. */
@Composable
fun SectionHeader(section: Page, onSettings: (() -> Unit)? = null) {
    if (onSettings == null) return SectionTitle(section)
    // The title, with the gear for Settings at the far right.
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { SectionTitle(section) }
        androidx.compose.material3.FilledTonalIconButton(onClick = onSettings, modifier = Modifier.padding(top = 16.dp)) {
            Icon(Icons.Filled.Settings, contentDescription = "Settings")
        }
    }
}

@Composable
private fun SectionTitle(section: Page) {
    Text(
        section.title,
        modifier = Modifier.padding(top = 24.dp, bottom = 8.dp, start = 4.dp),
        // The title in a gradient of the accent colors.
        style = MaterialTheme.typography.headlineLarge.copy(
            brush = Brush.linearGradient(listOf(MaterialTheme.colorScheme.onSurface, MaterialTheme.colorScheme.primary)),
        ),
    )
}

private fun LazyStaggeredGridScope.full(key: String, content: @Composable () -> Unit) =
    item(key = key, span = StaggeredGridItemSpan.FullLine) { content() }

/** Describing a widget, or the draft being made; then ideas to start from. */
private fun LazyStaggeredGridScope.CreateItems(state: MakerState, viewModel: MakerViewModel) {
    full("crash") { CrashCard() }
    state.update.available?.let { release ->
        full("update") { UpdateCard(release, state.update, viewModel::installUpdate, viewModel::laterUpdate) }
    }
    full("health") { HealthAccessCard() }
    val draft = state.draft
    val chat = state.chat
    when {
        chat != null -> full("chat") {
            ChatCard(chat, viewModel::pasteChatReply, viewModel::askClaudeToFix, viewModel::reopenChat, viewModel::cancelChat)
        }
        draft != null -> full("draft") {
            DraftCard(
                draft = draft,
                busy = state.busy,
                onRefine = viewModel::refine,
                onSave = { viewModel.saveDraft(thenPin = false) },
                onSaveAndAdd = { viewModel.saveDraft(thenPin = true) },
                onDiscard = viewModel::discardDraft,
                theme = state.theme,
                free = !state.hasApiKey,
                onShape = viewModel::setDraftShape,
            )
        }
        else -> {
            item(key = "describe") { DescribeCard(busy = state.busy, free = !state.hasApiKey, onGenerate = viewModel::generate) }
            item(key = "how") {
                InfoCard(
                    "How it works",
                    "Describe a widget in your own words and Claude designs it, live data and all: weather, your calendar, " +
                        "music, health, Side Quest and more. Preview it at every size, change anything by asking, then " +
                        "add it to your home screen. Ready-made designs are under Widgets.",
                )
            }
        }
    }
    state.error?.let { full("error") { Text(it, color = MaterialTheme.colorScheme.error) } }
    state.message?.let { full("message") { Text(it, color = MaterialTheme.colorScheme.primary) } }
}

/**
 * The ready-made designs: a search, then a menu of categories, each with an example widget beside its name. Tapping
 * one opens its designs. Only the previews on screen are drawn, so the menu opens at once.
 */
private fun LazyStaggeredGridScope.WidgetsItems(state: MakerState, viewModel: MakerViewModel) {
    if (state.assignTo != null) full("assign") { AssignBanner(viewModel::cancelAssign) }
    full("search") { SearchBox() }
    val query = searchQuery.value.trim()
    val pick: (Starters.Starter) -> Unit = { starter ->
        if (state.assignTo != null) viewModel.assign(starter = starter) else viewModel.useStarter(starter)
    }
    val open = openCategory.value
    when {
        // A search looks through every category at once.
        query.isNotEmpty() -> {
            val found = Starters.all.filter { it.title.contains(query, true) || it.about.contains(query, true) || it.category.label.contains(query, true) }
            if (found.isEmpty()) full("none") { Text("No designs match “$query”.", style = MaterialTheme.typography.bodyMedium) }
            starterRows("q", found, state.theme, pick)
        }
        open != null -> {
            val starters = Starters.all.filter { it.category == open }
            full("open_${open.name}") { CategoryHeader(open.label, starters.size) { openCategory.value = null } }
            starterRows(open.name, starters, state.theme, pick)
        }
        else -> Starters.all.groupBy { it.category }.toSortedMap(compareBy { it.ordinal }).forEach { (category, starters) ->
            item(key = "cat_${category.name}") {
                CategoryMenuItem(category.label, starters.size, starters.first(), state.theme) { openCategory.value = category }
            }
        }
    }
}

/** [starters] as previews, two to a row, each row its own item so only the rows on screen are drawn. */
private fun LazyStaggeredGridScope.starterRows(key: String, starters: List<Starters.Starter>, theme: WidgetTheme, onPick: (Starters.Starter) -> Unit) {
    starters.chunked(2).forEachIndexed { i, row ->
        item(key = "${key}_$i") {
            PreviewRow(row, theme, title = { it.title }, about = { it.about }, design = { it.design }, onPick = onPick)
        }
    }
}

/** The widgets on your home screen, each with its actions. */
private fun LazyStaggeredGridScope.ActiveItems(state: MakerState, viewModel: MakerViewModel, onGo: (Page) -> Unit) {
    // One card per design, even if a save went in twice (the same key twice would crash the list).
    val active = state.saved.distinctBy { it.id }.filter { it.id in state.placed }
    if (active.isEmpty()) {
        full("empty") {
            InfoCard(
                "Nothing on your home screen yet",
                "Make a widget or pick a ready-made one, then tap Add to home screen. Widgets you remove from the " +
                    "home screen leave this list by themselves.",
                "Browse widgets" to { onGo(Page.Widgets) },
            )
        }
    }
    active.forEach { saved ->
        item(key = "a_${saved.id}") { SavedItem(saved, state.placed[saved.id] ?: 0, state.theme, viewModel) }
    }
    full("lock") {
        InfoCard(
            "On your lock screen",
            "Widgets also offer themselves to lock screens. On a Samsung phone: long-press the lock screen, tap Widgets " +
                "and look for AI Widget Maker. If it isn't listed, your One UI version only allows Samsung's own " +
                "lock screen widgets for now.",
        )
    }
}

/** Designs you made, and saved ones that aren't on your home screen. */
private fun LazyStaggeredGridScope.MineItems(state: MakerState, viewModel: MakerViewModel, onGo: (Page) -> Unit) {
    // Starred designs first, then newest first.
    val saved = state.saved.distinctBy { it.id }.sortedByDescending { it.id in state.favorites }
    val made = saved.filter { it.madeByYou }
    val others = saved.filter { !it.madeByYou && it.id !in state.placed }
    if (made.isEmpty() && others.isEmpty()) {
        full("empty") {
            InfoCard(
                "Your designs live here",
                "Widgets you make with Claude are kept here to use again, even after you take them off your home screen.",
                "Make one" to { onGo(Page.Create) },
            )
        }
    }
    if (state.assignTo != null) full("assign") { AssignBanner(viewModel::cancelAssign) }
    if (made.isNotEmpty()) {
        // Picking several to delete: started by holding one.
        val picked = pickedDesigns.value.filter { id -> made.any { it.id == id } }.toSet()
        if (picked.isNotEmpty()) full("picking") { PickBar(picked, viewModel) }
        item(key = "made") {
            CategoryCard("Made by you", made.size, hint = if (picked.isEmpty()) "Tap one to make another from it. Star your favorites to keep them on top; hold one to pick several to delete." else "Tap designs to pick or unpick them (starred ones stay)") {
                PreviewGrid(
                    made, state.theme, title = { it.design.name }, about = { it.prompt }, design = { it.design },
                    picked = { it.id in picked },
                    // Starred designs are never picked to delete in bulk.
                    onHold = { saved -> if (saved.id !in state.favorites) pickedDesigns.value = pickedDesigns.value + saved.id },
                    starred = { it.id in state.favorites },
                    onStar = { viewModel.toggleFavorite(it.id) },
                ) { saved ->
                    when {
                        picked.isNotEmpty() -> if (saved.id !in state.favorites) {
                            pickedDesigns.value = if (saved.id in picked) pickedDesigns.value - saved.id else pickedDesigns.value + saved.id
                        }
                        state.assignTo != null -> viewModel.assign(saved = saved)
                        else -> viewModel.useAgain(saved)
                    }
                }
            }
        }
    }
    others.forEach { saved ->
        item(key = "m_${saved.id}") { SavedItem(saved, 0, state.theme, viewModel, starred = saved.id in state.favorites) }
    }
}

/** Shown while picking a design for a home-screen widget: tap one to give it to the widget. */
@Composable
private fun AssignBanner(onCancel: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Row(Modifier.padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Pick a design for your widget", style = MaterialTheme.typography.titleMedium)
                Text("Tap one here or under Mine, and your widget shows it.", style = MaterialTheme.typography.bodySmall)
            }
            androidx.compose.material3.TextButton(onClick = onCancel) { Text("Cancel") }
        }
    }
}

/** After a crash: what went wrong, to copy and send (it stays on the phone otherwise). */
@Composable
private fun CrashCard() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var details by androidx.compose.runtime.remember { mutableStateOf(CrashLog.last(context)) }
    val text = details ?: return
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("The app closed unexpectedly last time", style = MaterialTheme.typography.titleMedium)
            Text(
                "Copy the details and send them along, and it can be fixed. Nothing was sent anywhere.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(text.lineSequence().take(3).joinToString("\n"), style = MaterialTheme.typography.bodySmall, maxLines = 3)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                androidx.compose.material3.Button(onClick = {
                    val clip = context.getSystemService(android.content.ClipboardManager::class.java)
                    clip?.setPrimaryClip(android.content.ClipData.newPlainText("AI Widget Maker crash", text))
                    android.widget.Toast.makeText(context, "Crash details copied", android.widget.Toast.LENGTH_SHORT).show()
                }) { Text("Copy crash details") }
                androidx.compose.material3.TextButton(onClick = { CrashLog.clear(context); details = null }) { Text("Dismiss") }
            }
        }
    }
}

@Composable
private fun SavedItem(saved: SavedDesign, count: Int, theme: WidgetTheme, viewModel: MakerViewModel, starred: Boolean? = null) {
    SavedCard(
        saved = saved,
        count = count,
        onAdd = { size -> viewModel.pin(saved, size) },
        onEdit = { viewModel.edit(saved) },
        onDelete = { viewModel.delete(saved) },
        theme = theme,
        starred = starred,
        onStar = if (starred != null) ({ viewModel.toggleFavorite(saved.id) }) else null,
    )
}

/** Your designs picked to delete together (holding one starts picking). */
private val pickedDesigns = mutableStateOf(setOf<String>())

/** While picking: how many are picked, Delete (after asking) and Cancel. */
@Composable
private fun PickBar(picked: Set<String>, viewModel: MakerViewModel) {
    var confirm by remember { mutableStateOf(false) }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), shape = RoundedCornerShape(28.dp)) {
        Row(Modifier.padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (picked.size == 1) "1 picked" else "${picked.size} picked", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            androidx.compose.material3.TextButton(onClick = { pickedDesigns.value = emptySet() }) { Text("Cancel") }
            androidx.compose.material3.Button(onClick = { confirm = true }) { Text("Delete") }
        }
    }
    if (confirm) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(if (picked.size == 1) "Delete 1 design?" else "Delete ${picked.size} designs?") },
            text = { Text("Widgets showing them switch to your newest design. This can't be undone.") },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    confirm = false
                    viewModel.deleteMany(picked)
                    pickedDesigns.value = emptySet()
                }) { Text("Delete") }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { confirm = false }) { Text("Cancel") } },
        )
    }
}

/** What the widget gallery is filtered by; kept across the section's recompositions. */
private val searchQuery = mutableStateOf("")

/** The category open in the widget gallery, or null for the menu of categories. */
internal val openCategory = mutableStateOf<Starters.Category?>(null)

@Composable
private fun SearchBox() {
    var text by searchQuery
    TextField(
        value = text,
        onValueChange = { text = it },
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text("Search widgets") },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        singleLine = true,
        shape = RoundedCornerShape(32.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    )
}

/**
 * A category of designs: a deep card with the category's name in big letters, echoing down in fading
 * copies, over its designs.
 */
@Composable
private fun CategoryCard(name: String, count: Int, hint: String? = null, content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(32.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = cardEdge(),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                EchoTitle(name, Modifier.weight(1f))
                Text(
                    "$count",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            hint?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            content()
        }
    }
}

/** A title in bold capitals, with fading copies stepping down behind it. */
@Composable
private fun EchoTitle(
    text: String, modifier: Modifier = Modifier, copies: Int = 3, step: Dp = 13.dp,
    size: androidx.compose.ui.unit.TextUnit = MaterialTheme.typography.headlineMedium.fontSize, maxLines: Int = 1,
) {
    val label = text.uppercase()
    val style = MaterialTheme.typography.headlineMedium.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, fontSize = size, lineHeight = size * 1.15f)
    // The copies hang below the title, so leave room for them.
    Box(modifier.padding(bottom = step * copies)) {
        for (i in copies downTo 1) {
            Text(
                label,
                style = style,
                maxLines = maxLines,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f / i),
                modifier = Modifier.offset(y = step * i),
            )
        }
        Text(label, style = style, maxLines = maxLines, color = MaterialTheme.colorScheme.onSurface)
    }
}

/**
 * A category in the gallery's menu: an example widget on the left, the category's name in big echoing letters on the
 * right, and how many designs it holds. Tapping it opens the category.
 */
@Composable
private fun CategoryMenuItem(name: String, count: Int, example: Starters.Starter, theme: WidgetTheme, onOpen: () -> Unit) {
    Card(
        onClick = onOpen,
        shape = RoundedCornerShape(32.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = cardEdge(),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            GalleryPreview(example.title, example.design, theme, menu = true)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                EchoTitle(name, copies = 3, step = 9.dp, size = 19.sp, maxLines = 3)
                Text(
                    if (count == 1) "1 design" else "$count designs",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

/** The top of an open category: back to the menu, and the category's name. */
@Composable
private fun CategoryHeader(name: String, count: Int, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        androidx.compose.material3.IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "All categories")
        }
        EchoTitle(name, Modifier.weight(1f).padding(top = 4.dp), maxLines = 2)
        Text(
            "$count",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(top = 8.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

/** Designs as previews in two columns, each with its name and what it shows. */
@Composable
private fun <T> PreviewGrid(
    items: List<T>,
    theme: WidgetTheme,
    title: (T) -> String,
    about: (T) -> String,
    design: (T) -> com.sidequest.widgetmaker.spec.WidgetDesign,
    picked: (T) -> Boolean = { false },
    onHold: ((T) -> Unit)? = null,
    starred: ((T) -> Boolean)? = null,
    onStar: ((T) -> Unit)? = null,
    onPick: (T) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items.chunked(2).forEach { row -> PreviewRow(row, theme, title, about, design, onPick, picked, onHold, starred, onStar) }
    }
}

/** One row of up to two previews, each with its name and what it shows. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun <T> PreviewRow(
    row: List<T>,
    theme: WidgetTheme,
    title: (T) -> String,
    about: (T) -> String,
    design: (T) -> com.sidequest.widgetmaker.spec.WidgetDesign,
    onPick: (T) -> Unit,
    picked: (T) -> Boolean = { false },
    onHold: ((T) -> Unit)? = null,
    starred: ((T) -> Boolean)? = null,
    onStar: ((T) -> Unit)? = null,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        row.forEach { item ->
            val isPicked = picked(item)
            Column(
                Modifier
                    .weight(1f)
                    .then(
                        if (isPicked) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(24.dp)) else Modifier,
                    )
                    .combinedClickable(onLongClick = onHold?.let { hold -> { hold(item) } }, onClick = { onPick(item) })
                    .background(
                        Brush.verticalGradient(
                            listOf(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.surfaceContainer),
                        ),
                        RoundedCornerShape(24.dp),
                    )
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    GalleryPreview(title(item), design(item), theme)
                }
                Spacer(Modifier.size(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isPicked) Icon(Icons.Filled.CheckCircle, contentDescription = "Picked", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp).padding(end = 4.dp))
                    OneLine(title(item), MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), Modifier.weight(1f))
                    if (starred != null && onStar != null) {
                        val on = starred(item)
                        androidx.compose.material3.IconButton(onClick = { onStar(item) }, modifier = Modifier.size(32.dp)) {
                            Icon(
                                Icons.Filled.Star,
                                contentDescription = if (on) "Remove from favorites" else "Add to favorites",
                                // Unstarred: the same star, faint.
                                tint = if (on) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                            )
                        }
                    }
                }
                Text(about(item), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (row.size == 1) Spacer(Modifier.weight(1f))
    }
}

/**
 * Lays its children out in [columns] columns of [spacing], each child going into the shortest
 * column so far (a masonry). One column is a plain stack.
 */
@Composable
fun Masonry(columns: Int, spacing: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    androidx.compose.ui.layout.Layout(content, modifier) { measurables, constraints ->
        val gap = spacing.roundToPx()
        val colWidth = ((constraints.maxWidth - gap * (columns - 1)) / columns).coerceAtLeast(0)
        val heights = IntArray(columns)
        val placed = measurables.map { m ->
            val p = m.measure(constraints.copy(minWidth = colWidth, maxWidth = colWidth, minHeight = 0))
            val col = heights.indices.minBy { heights[it] }
            val y = heights[col]
            heights[col] += p.height + gap
            Triple(p, col * (colWidth + gap), y)
        }
        val height = ((heights.maxOrNull() ?: 0) - gap).coerceAtLeast(0)
        layout(constraints.maxWidth, height) {
            placed.forEach { (p, x, y) -> p.placeRelative(x, y) }
        }
    }
}

/** Previews in lists come in one at a time, a frame apart, so opening a list never waits on drawing them all. */
private val galleryQueue = kotlinx.coroutines.sync.Mutex()

/**
 * A design's preview in a list: a picture of it when one was taken already (coming back to the list shows it at
 * once), else drawn live in its turn, with still weather icons, and a picture taken once it's fully drawn.
 *
 * A [menu] example (beside a category's name) is only a picture: kept on the phone and keyed by the design, the
 * theme, the look and dark mode, not by the time or the data, so after the first time the menu never draws a widget.
 */
@Composable
private fun GalleryPreview(title: String, design: com.sidequest.widgetmaker.spec.WidgetDesign, theme: WidgetTheme, menu: Boolean = false) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val tokens by PreviewTokens.state(context).collectAsState()
    val store = remember { com.sidequest.widgetmaker.data.DesignStore(context) }
    val look = store.look
    val dark = androidx.compose.foundation.isSystemInDarkTheme()
    // The design as text, worked out once: a menu picture is kept on the phone by it.
    val designText = if (menu) remember(design) { com.sidequest.widgetmaker.spec.DesignParser.encode(design) } else ""
    // What the picture shows: a change to any of these (or, outside the menu, the data or a new minute) draws it afresh.
    val key = if (menu) "menu|$theme|$look|$dark|$designText"
    else "$title|$theme|$look|$dark|${System.identityHashCode(tokens)}|${System.currentTimeMillis() / 60_000}"
    // The menu's picture from the phone, read off the main thread; until it's looked for, a placeholder.
    var looked by remember(key) { mutableStateOf(!menu || PreviewSnapshots.get(key) != null) }
    val stored by produceState(PreviewSnapshots.get(key), key) {
        if (value == null && menu) value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { PreviewSnapshots.load(context, key) }
        looked = true
    }
    stored?.let { picture ->
        val density = androidx.compose.ui.platform.LocalDensity.current
        androidx.compose.foundation.Image(
            picture, contentDescription = null,
            modifier = Modifier.size(with(density) { picture.width.toDp() }, with(density) { picture.height.toDp() }),
        )
        return
    }
    var turn by remember(key) { mutableStateOf(false) }
    LaunchedEffect(key) {
        galleryQueue.lock()
        try {
            turn = true
            kotlinx.coroutines.delay(24)
        } finally {
            galleryQueue.unlock()
        }
    }
    if (!turn || !looked) {
        Box(
            Modifier.size(PreviewSize.Square.width * 0.9f, PreviewSize.Square.height * 0.9f)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f), RoundedCornerShape(26.dp)),
        )
        return
    }
    val layer = androidx.compose.ui.graphics.rememberGraphicsLayer()
    var ready by remember(key) { mutableStateOf(false) }
    // A picture can only be taken on a hardware canvas (as on any phone); elsewhere it's drawn as is.
    var recorded by remember(key) { mutableStateOf(false) }
    Box(
        Modifier.drawWithContent {
            if (drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
                layer.record { this@drawWithContent.drawContent() }
                drawLayer(layer)
                recorded = true
            } else {
                drawContent()
            }
        },
    ) {
        DesignPreview(design, PreviewSize.Square, theme, still = true, onReady = { ready = true })
    }
    LaunchedEffect(ready) {
        if (ready && recorded) {
            // A couple of frames for the drawn background to show, then keep a picture of it.
            kotlinx.coroutines.delay(150)
            runCatching { layer.toImageBitmap() }.getOrNull()?.let { picture ->
                if (menu) kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { PreviewSnapshots.save(context, key, picture) }
                else PreviewSnapshots.put(key, picture)
            }
        }
    }
}


/** One line of text that shrinks until it fits, so a long name is never cut off. */
@Composable
private fun OneLine(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    var scale by remember(text) { mutableFloatStateOf(1f) }
    Text(
        text, style = style.copy(fontSize = style.fontSize * scale), maxLines = 1, softWrap = false, modifier = modifier,
        onTextLayout = { if (it.hasVisualOverflow && scale > 0.6f) scale -= 0.05f },
    )
}
