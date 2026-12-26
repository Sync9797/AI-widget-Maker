package com.sidequest.widgetmaker.ui

import android.app.Application
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sidequest.widgetmaker.ai.ClaudeApp
import com.sidequest.widgetmaker.ai.Prompts
import com.sidequest.widgetmaker.ai.WidgetDesigner
import com.sidequest.widgetmaker.spec.DesignParser
import com.sidequest.widgetmaker.data.DesignStore
import com.sidequest.widgetmaker.feeds.FeedSettings
import com.sidequest.widgetmaker.feeds.FeedSnapshot
import com.sidequest.widgetmaker.feeds.FeedWorker
import com.sidequest.widgetmaker.feeds.Feeds
import com.sidequest.widgetmaker.feeds.Place
import com.sidequest.widgetmaker.spec.SavedDesign
import com.sidequest.widgetmaker.spec.Starters
import com.sidequest.widgetmaker.spec.WidgetDesign
import com.sidequest.widgetmaker.spec.WidgetTheme
import com.sidequest.widgetmaker.spec.Look
import com.sidequest.widgetmaker.widget.AiWidget
import com.sidequest.widgetmaker.widget.AiWidgetReceiver
import com.sidequest.widgetmaker.widget.PinnedReceiver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class Draft(
    /** Set when editing a saved design, so saving replaces it. */
    val id: String?,
    val prompt: String,
    val design: WidgetDesign,
    /** Made (or changed) with Claude, for My designs. */
    val custom: Boolean = false,
)

/** A design being made in the Claude app: waiting for its reply to be pasted back. */
data class ChatRequest(
    val description: String,
    val previous: Draft?,
    val prompt: String,
    val openedIn: ClaudeApp.Opened,
    /** Why the last paste didn't work. */
    val problem: String? = null,
    /** The pasted reply was a design Claude got wrong, so asking Claude to fix it can help. */
    val fixable: Boolean = false,
)

data class MakerState(
    val draft: Draft? = null,
    val chat: ChatRequest? = null,
    val busy: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val saved: List<SavedDesign> = emptyList(),
    val hasApiKey: Boolean = false,
    val theme: WidgetTheme = WidgetTheme.expressive,
    val sources: FeedSettings = FeedSettings(),
    val snapshot: FeedSnapshot = FeedSnapshot(),
    val sourcesBusy: Boolean = false,
    val sourcesStatus: String? = null,
    /** Designs on the home screen now, and on how many widgets each. */
    val placed: Map<String, Int> = emptyMap(),
    val update: UpdateUi = UpdateUi(),
    /** Picking a design for this home-screen widget (from its settings): a tap on a design gives it to the widget. */
    val assignTo: Int? = null,
    /** The pick is done: the app closes back to the home screen. */
    val assigned: Boolean = false,
    /** Designs you starred: first in Your designs, and never picked to delete in bulk. */
    val favorites: Set<String> = emptySet(),
)

/** Checking for, downloading and installing a newer build. */
data class UpdateUi(
    val checking: Boolean = false,
    /** A newer build, when there is one (and it hasn't been put off). */
    val available: com.sidequest.widgetmaker.update.Release? = null,
    /** What the last check found, for Settings. */
    val note: String? = null,
    /** Download progress 0-100 while downloading. */
    val downloading: Int? = null,
)

/** What the Data sources screen edits: plain text, looked up when saved. */
data class SourcesForm(
    val town: String,
    val fahrenheit: Boolean,
    val coins: String,
    val currency: String,
    val tomtomKey: String,
    val home: String,
    val work: String,
    /** Traffic from where the phone is. */
    val followLocation: Boolean = false,
    /** Weather from where the phone is. */
    val weatherHere: Boolean = false,
    val newsTopic: String,
    val hideObituaries: Boolean,
    val mutedWords: String,
    val ticketmasterKey: String,
    val radiusMiles: String,
    val calendar: Boolean,
    /** Phone calendars left out of widgets. */
    val hiddenCalendars: List<Long> = emptyList(),
    val health: Boolean,
    val stepGoal: String,
    val monsterQuest: Boolean,
    /** Missed notifications: only messaging apps. */
    val messagesOnly: Boolean = true,
) {
    companion object {
        fun from(s: FeedSettings) = SourcesForm(
            town = s.place?.name.orEmpty(),
            fahrenheit = s.fahrenheit,
            coins = s.coins.joinToString(", "),
            currency = s.currency.uppercase(),
            tomtomKey = s.tomtomKey,
            home = s.home?.name.orEmpty(),
            work = s.work?.name.orEmpty(),
            followLocation = s.followLocation,
            weatherHere = s.weatherHere,
            newsTopic = s.newsTopic,
            hideObituaries = s.hideObituaries,
            mutedWords = s.mutedWords.joinToString(", "),
            ticketmasterKey = s.ticketmasterKey,
            radiusMiles = s.eventsRadiusMiles.toString(),
            calendar = s.calendar,
            hiddenCalendars = s.hiddenCalendars,
            health = s.health,
            stepGoal = s.stepGoal.toString(),
            monsterQuest = s.monsterQuest,
            messagesOnly = s.messagesOnly,
        )
    }
}

class MakerViewModel(app: Application) : AndroidViewModel(app) {
    private val store = DesignStore(app)
    private val feeds = Feeds(app)
    // The data source settings are there from the start: the Settings form copies them when it first shows, and a
    // form copied from empty defaults would save over the real ones (the TomTom key, addresses, town).
    private val _state = MutableStateFlow(MakerState(sources = feeds.settings))
    val state: StateFlow<MakerState> = _state

    init {
        reload()
    }

    private fun reload() {
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) { store.all() }
            val app = getApplication<Application>()
            val live = com.sidequest.widgetmaker.widget.WidgetSize.allIds(app)
            val placed = withContext(Dispatchers.IO) { store.placed(live) }
            val sources = feeds.settings
            val snapshot = withContext(Dispatchers.IO) { feeds.snapshot() }
            _state.update {
                it.copy(
                    saved = saved, placed = placed, hasApiKey = store.apiKey.isNotBlank(), theme = store.theme, favorites = store.favorites,
                    sources = sources, snapshot = snapshot,
                )
            }
        }
    }

    val apiKey: String get() = store.apiKey

    /** Saves the widget look and redraws widgets (quietly, as the sliders move). */
    fun setLook(look: Look) {
        store.look = look
        viewModelScope.launch { AiWidget.refreshAll(getApplication()) }
    }

    /** Switches every widget's theme right away. */
    fun setTheme(theme: WidgetTheme) {
        store.theme = theme
        _state.update { it.copy(theme = theme) }
        viewModelScope.launch { AiWidget.refreshAll(getApplication()) }
    }

    fun setApiKey(key: String) {
        store.apiKey = key
        _state.update { it.copy(hasApiKey = key.isNotBlank(), error = null) }
    }

    /** A new design from a description. */
    fun generate(description: String) = run(description, previous = null)

    /** Changes the current draft as described. */
    fun refine(change: String) {
        val draft = _state.value.draft ?: return
        run(change, previous = draft)
    }

    private fun run(text: String, previous: Draft?) {
        if (text.isBlank() || _state.value.busy) return
        val key = store.apiKey
        // No API key: the free way, through the Claude app.
        if (key.isBlank()) return startChat(text, previous)
        _state.update { it.copy(busy = true, error = null, message = null) }
        viewModelScope.launch {
            try {
                val design = WidgetDesigner(key).design(text, previous?.design, feeds.settings.summary())
                val prompt = if (previous == null) text else previous.prompt + "\n→ " + text
                _state.update { it.copy(busy = false, draft = Draft(previous?.id, prompt, design, custom = true)) }
            } catch (e: WidgetDesigner.DesignFailed) {
                _state.update { it.copy(busy = false, error = e.message) }
            } catch (e: Exception) {
                _state.update { it.copy(busy = false, error = "Something went wrong: ${e.message}") }
            }
        }
    }

    private fun startChat(text: String, previous: Draft?) {
        val prompt = Prompts.forChat(text, previous?.design, feeds.settings.summary())
        val opened = ClaudeApp.send(getApplication(), prompt)
        _state.update { it.copy(chat = ChatRequest(text, previous, prompt, opened), error = null, message = null) }
    }

    /** Reads Claude's reply from the clipboard and turns it into the draft. */
    fun pasteChatReply() {
        val chat = _state.value.chat ?: return
        val text = ClaudeApp.pasted(getApplication())
        if (text.isNullOrBlank()) {
            _state.update { it.copy(chat = chat.copy(problem = "Nothing is copied yet. Copy Claude's whole reply, then tap Paste design.", fixable = false)) }
            return
        }
        if (text.trim() == chat.prompt.trim()) {
            _state.update { it.copy(chat = chat.copy(problem = "That's still the request. Send it to Claude, then copy Claude's reply.", fixable = false)) }
            return
        }
        try {
            val design = DesignParser.parse(text)
            val prompt = if (chat.previous == null) chat.description else chat.previous.prompt + "\n→ " + chat.description
            _state.update { it.copy(chat = null, draft = Draft(chat.previous?.id, prompt, design, custom = true)) }
        } catch (e: DesignParser.InvalidDesign) {
            _state.update {
                it.copy(chat = chat.copy(problem = e.message ?: "That doesn't look like a widget design.", fixable = true))
            }
        }
    }

    /** Copies a "please fix it" message for the same Claude chat and opens Claude. */
    fun askClaudeToFix() {
        val chat = _state.value.chat ?: return
        ClaudeApp.copy(getApplication(), Prompts.chatFix(chat.problem.orEmpty()))
        ClaudeApp.open(getApplication())
        _state.update { it.copy(chat = chat.copy(problem = null, fixable = false)) }
    }

    fun reopenChat() {
        val chat = _state.value.chat ?: return
        ClaudeApp.send(getApplication(), chat.prompt)
    }

    fun cancelChat() = _state.update { it.copy(chat = null) }

    /** A ready-made design becomes the draft, to save as is or change. */
    /** Starts picking a design for the home-screen widget [appWidgetId]. */
    fun startAssign(appWidgetId: Int) = _state.update { it.copy(assignTo = appWidgetId, assigned = false, draft = null, chat = null) }

    fun cancelAssign() = _state.update { it.copy(assignTo = null) }

    /**
     * Gives the widget being picked for a design: [saved] as it is, or a ready-made one saved first.
     * The widget redraws, and the app closes back to the home screen.
     */
    fun assign(saved: SavedDesign? = null, starter: Starters.Starter? = null) {
        val widget = _state.value.assignTo ?: return
        val design = saved ?: starter?.let { SavedDesign(UUID.randomUUID().toString(), it.title, it.design, System.currentTimeMillis(), custom = false) } ?: return
        val app = getApplication<Application>()
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                if (saved == null) store.save(design)
                store.assign(widget, design.id)
            }
            runCatching { com.sidequest.widgetmaker.widget.updateWidget(app, widget) }
            _state.update { it.copy(assignTo = null, assigned = true) }
            reload()
        }
    }

    fun useStarter(starter: Starters.Starter) {
        _state.update { it.copy(draft = Draft(null, starter.title, starter.design), error = null, message = null) }
    }

    /** Opens a design to change it (from a widget's settings on the home screen). */
    fun editById(id: String) {
        store.get(id)?.let(::edit)
    }

    /** Saves countdowns (Settings) and redraws widgets. */
    fun setCountdowns(list: List<com.sidequest.widgetmaker.feeds.Countdown>) {
        feeds.settings = feeds.settings.copy(countdowns = list.sortedBy { it.date })
        _state.update { it.copy(sources = feeds.settings) }
        viewModelScope.launch { AiWidget.refreshAll(getApplication()) }
    }

    fun edit(saved: SavedDesign) {
        _state.update { it.copy(draft = Draft(saved.id, saved.prompt, saved.design, custom = saved.madeByYou), error = null, message = null) }
    }

    /** One of your designs as the start of a new one: saving it makes another, leaving the original as it is. */
    fun useAgain(saved: SavedDesign) {
        _state.update { it.copy(draft = Draft(null, saved.prompt, saved.design, custom = true), error = null, message = null) }
    }

    /** Changes the draft's shape (the preview follows; saved with the design). */
    fun setDraftShape(shape: com.sidequest.widgetmaker.spec.WidgetShape) {
        _state.update { s -> s.draft?.let { d -> s.copy(draft = d.copy(design = d.design.copy(shape = shape))) } ?: s }
    }

    fun discardDraft() = _state.update { it.copy(draft = null, error = null) }

    fun dismissMessage() = _state.update { it.copy(message = null, error = null) }

    /** Saves the draft (replacing the design it was opened from) and redraws placed widgets. */
    fun saveDraft(thenPin: Boolean) {
        val draft = _state.value.draft ?: return
        val saved = SavedDesign(
            id = draft.id ?: UUID.randomUUID().toString(),
            prompt = draft.prompt,
            design = draft.design,
            createdAt = System.currentTimeMillis(),
            custom = draft.custom,
        )
        viewModelScope.launch {
            withContext(Dispatchers.IO) { store.save(saved) }
            AiWidget.refreshAll(getApplication())
            _state.update { it.copy(draft = null, message = "Saved “${saved.design.name}”.") }
            reload()
            if (thenPin) pin(saved)
        }
    }

    /** Stars a design (or takes its star away): starred ones come first and are kept out of bulk deletes. */
    fun toggleFavorite(id: String) {
        val on = id !in state.value.favorites
        store.setFavorite(id, on)
        _state.update { it.copy(favorites = if (on) it.favorites + id else it.favorites - id) }
    }

    /** Deletes several of your designs at once (picked by holding one in Your designs). Starred ones are kept. */
    fun deleteMany(picked: Set<String>) {
        val ids = picked - state.value.favorites
        if (ids.isEmpty()) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { ids.forEach(store::delete) }
            AiWidget.refreshAll(getApplication())
            reload()
            _state.update { it.copy(message = if (ids.size == 1) "Deleted 1 design." else "Deleted ${ids.size} designs.") }
        }
    }

    fun delete(saved: SavedDesign) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { store.delete(saved.id) }
            AiWidget.refreshAll(getApplication())
            reload()
        }
    }

    /** Asks the launcher to add a widget showing [saved] (Android 8+, most launchers including Samsung's). */
    fun pin(saved: SavedDesign, size: com.sidequest.widgetmaker.widget.WidgetSize = com.sidequest.widgetmaker.widget.WidgetSize.suggested(saved.design)) {
        val app = getApplication<Application>()
        val manager = AppWidgetManager.getInstance(app)
        if (!manager.isRequestPinAppWidgetSupported) {
            _state.update {
                it.copy(message = "Your launcher can't add widgets from apps. Long-press the home screen, tap Widgets, and find AI Widget Maker.")
            }
            return
        }
        val callback = PendingIntent.getBroadcast(
            app,
            saved.id.hashCode(),
            Intent(app, PinnedReceiver::class.java).putExtra(PinnedReceiver.EXTRA_DESIGN_ID, saved.id),
            // Mutable: the launcher adds the new widget's id to this intent.
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
        )
        manager.requestPinAppWidget(ComponentName(app, size.receiver), null, callback)
    }

    /** Called when the app comes to the front: fresh data, then redraw widgets. */
    /** When the app last redrew the placed widgets itself. */
    private var lastRedraw = 0L

    fun refreshWidgets() {
        reload()
        viewModelScope.launch {
            val snapshot = feeds.snapshot()
            // Fetch now if the data is older than 15 minutes; the background job covers the rest.
            var fetched = false
            if (System.currentTimeMillis() - snapshot.updatedAt > 15 * 60_000) {
                runCatching { feeds.refresh() }.onSuccess { fresh -> fetched = true; _state.update { it.copy(snapshot = fresh) } }
            }
            // Redrawing every placed widget takes a while with many of them, so not each time the app comes back:
            // only with new data, or a minute after the last time.
            val now = System.currentTimeMillis()
            if (fetched || now - lastRedraw > 60_000) {
                lastRedraw = now
                kotlinx.coroutines.withContext(Dispatchers.Default) { AiWidget.refreshAll(getApplication()) }
            }
        }
    }

    /** Looks up the places, saves the data sources, then fetches everything once to check it works. */
    /** Checks GitHub for a newer build. [quiet]: on app start, saying nothing unless there is one. */
    fun checkForUpdates(quiet: Boolean = false) {
        if (_state.value.update.checking) return
        _state.update { it.copy(update = it.update.copy(checking = true, note = if (quiet) it.update.note else "Checking…")) }
        viewModelScope.launch {
            val app = getApplication<Application>()
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.sidequest.widgetmaker.update.Updater.cleanUp(app) }
            val result = com.sidequest.widgetmaker.update.Updater.check()
            _state.update { s ->
                s.copy(update = when (result) {
                    is com.sidequest.widgetmaker.update.Updater.Result.Available ->
                        s.update.copy(checking = false, available = result.release, note = "Version ${result.release.version ?: "(newer build)"} is available.")
                    com.sidequest.widgetmaker.update.Updater.Result.UpToDate ->
                        s.update.copy(checking = false, available = null, note = "You have the latest version (${com.sidequest.widgetmaker.update.Updater.currentVersion}).")
                    is com.sidequest.widgetmaker.update.Updater.Result.Failed ->
                        s.update.copy(checking = false, note = if (quiet) s.update.note else result.why)
                })
            }
        }
    }

    /** Hides the update card until the app next opens. */
    fun laterUpdate() = _state.update { it.copy(update = it.update.copy(available = null)) }

    /**
     * Downloads the newer build straight into Android's installer (no APK is saved). The
     * first time, Android asks to allow installs from this app; that screen
     * opens instead, and tapping Update again carries on.
     */
    fun installUpdate() {
        val release = _state.value.update.available ?: return
        val app = getApplication<Application>()
        if (!com.sidequest.widgetmaker.update.Updater.canInstall(app)) {
            app.startActivity(com.sidequest.widgetmaker.update.Updater.allowInstallIntent(app).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
            _state.update { it.copy(update = it.update.copy(note = "Allow installs from AI Widget Maker, come back, and tap Update again.")) }
            return
        }
        _state.update { it.copy(update = it.update.copy(downloading = 0)) }
        viewModelScope.launch {
            val failed = com.sidequest.widgetmaker.update.Updater.install(app, release) { pct ->
                _state.update { it.copy(update = it.update.copy(downloading = pct)) }
            }
            _state.update { it.copy(update = it.update.copy(downloading = null, note = failed ?: "Installing… Android may ask you to confirm.")) }
        }
    }

    /** How often widgets refresh their data in the background. */
    fun setRefreshMinutes(minutes: Int) {
        feeds.settings = feeds.settings.copy(refreshMinutes = minutes)
        FeedWorker.schedule(getApplication())
        _state.update { it.copy(sources = feeds.settings) }
    }

    /** Addresses picked from the suggestions, by their text: saving uses them as they are, with no second lookup. */
    private val pickedAddresses = mutableMapOf<String, Place>()

    /** Address suggestions for some typed text, or why there are none (shown under the field). */
    data class AddressSuggestions(val places: List<Place>, val note: String? = null)

    /**
     * Address suggestions for [text], from 3 letters: TomTom's (with [tomtomKey]) when it has some, else the free
     * OpenStreetMap search's. When both come back empty or fail, [AddressSuggestions.note] says why.
     */
    suspend fun suggestAddresses(text: String, tomtomKey: String): AddressSuggestions {
        if (text.trim().length < 3) return AddressSuggestions(emptyList())
        val s = feeds.settings
        val near = s.place ?: s.home
        val tomtom = if (tomtomKey.isBlank()) Result.success(emptyList()) else runCatching { feeds.suggestAddresses(text, tomtomKey, near) }
        tomtom.getOrNull()?.takeIf { it.isNotEmpty() }?.let { return AddressSuggestions(it) }
        val free = runCatching { feeds.suggestAddressesFree(text, near) }
        free.getOrNull()?.takeIf { it.isNotEmpty() }?.let { return AddressSuggestions(it) }
        val why = listOfNotNull(
            tomtom.exceptionOrNull()?.let { "TomTom: ${it.message ?: it.javaClass.simpleName}" },
            free.exceptionOrNull()?.let { "OpenStreetMap: ${it.message ?: it.javaClass.simpleName}" },
        )
        return AddressSuggestions(emptyList(), if (why.isEmpty()) "No matching addresses yet. Keep typing." else "Couldn't look up addresses. " + why.joinToString("; "))
    }

    fun pickAddress(place: Place) {
        pickedAddresses[place.name] = place
    }

    fun saveSources(form: SourcesForm) {
        if (_state.value.sourcesBusy) return
        _state.update { it.copy(sourcesBusy = true, sourcesStatus = "Saving…") }
        viewModelScope.launch {
            val old = feeds.settings
            val problems = mutableListOf<String>()
            suspend fun lookup(text: String, current: Place?, label: String, find: suspend (String) -> Place?): Place? {
                if (text.isBlank()) return null
                if (current != null && current.name == text.trim()) return current
                pickedAddresses[text.trim()]?.let { return it }
                val found = runCatching { find(text) }
                return found.getOrNull() ?: run {
                    // Say why when the lookup failed (a key not accepted, no connection), not just that it did.
                    val why = found.exceptionOrNull()?.message?.let { " ($it)" }.orEmpty()
                    problems += "Couldn't find $label “${text.trim()}”.$why"
                    current
                }
            }
            val place = lookup(form.town, old.place, "the town") { feeds.findTown(it) }
            val key = form.tomtomKey.trim()
            // An address from TomTom, else from OpenStreetMap (free), so it's saved even when TomTom won't answer.
            suspend fun address(text: String): Place? {
                val tomtom = runCatching { feeds.findAddress(text, key) }
                tomtom.getOrNull()?.let { return it }
                val near = place ?: old.place
                runCatching { feeds.suggestAddressesFree(text, near, limit = 1).firstOrNull() }.getOrNull()?.let { return it.copy(name = text.trim()) }
                tomtom.exceptionOrNull()?.let { throw it }
                return null
            }
            val home = if (key.isBlank()) null else lookup(form.home, old.home, "the home address") { address(it) }
            val work = if (key.isBlank()) null else lookup(form.work, old.work, "the work address") { address(it) }
            // A copy, so settings saved elsewhere (refresh rate, countdowns) are kept.
            val settings = old.copy(
                place = place,
                fahrenheit = form.fahrenheit,
                coins = form.coins.split(',', ' ', ';').map { it.trim().uppercase() }.filter { it.isNotEmpty() }.distinct().take(10),
                currency = form.currency.trim().lowercase().ifBlank { "usd" },
                tomtomKey = key,
                home = home ?: old.home.takeIf { form.home.isNotBlank() },
                work = work ?: old.work.takeIf { form.work.isNotBlank() },
                newsTopic = form.newsTopic.trim(),
                hideObituaries = form.hideObituaries,
                mutedWords = form.mutedWords.split(',').map { it.trim() }.filter { it.isNotEmpty() }.take(30),
                ticketmasterKey = form.ticketmasterKey.trim(),
                eventsRadiusMiles = form.radiusMiles.trim().toIntOrNull()?.coerceIn(1, 200) ?: 25,
                calendar = form.calendar,
                hiddenCalendars = form.hiddenCalendars,
                followLocation = form.followLocation,
                weatherHere = form.weatherHere,
                health = form.health,
                stepGoal = form.stepGoal.trim().replace(",", "").toIntOrNull()?.coerceIn(500, 100_000) ?: 8000,
                monsterQuest = form.monsterQuest,
                messagesOnly = form.messagesOnly,
            )
            feeds.settings = settings
            FeedWorker.schedule(getApplication())
            val snapshot = runCatching { feeds.refresh() }.getOrElse { FeedSnapshot(errors = mapOf("all" to (it.message ?: "failed"))) }
            AiWidget.refreshAll(getApplication())
            problems += snapshot.errors.map { (feed, why) -> "${feed.replaceFirstChar { it.uppercase() }}: $why" }
            _state.update {
                it.copy(
                    sources = settings,
                    snapshot = snapshot,
                    sourcesBusy = false,
                    sourcesStatus = if (problems.isEmpty()) "Saved. Everything is working." else problems.joinToString("\n"),
                )
            }
        }
    }

    fun clearSourcesStatus() = _state.update { it.copy(sourcesStatus = null) }
}
