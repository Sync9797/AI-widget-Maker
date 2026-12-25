package com.sidequest.widgetmaker.ai

import com.sidequest.widgetmaker.spec.LockDesign
import com.sidequest.widgetmaker.spec.TapKind

/** What Claude is told to design a lock screen widget for One UI's lock row (see [LockDesign]). */
object LockPrompts {
    fun request(description: String, dataSources: String): String {
        val available = if (dataSources.isBlank()) "" else "Live data the user has set up:\n$dataSources\n\n"
        return available + "Design this lock screen widget: $description"
    }

    /** Everything in one message, for the Claude app or claude.ai; the reply is pasted back. */
    fun forChat(description: String, dataSources: String): String =
        "I'm using the AI Widget Maker app for Android. Please follow these instructions to design a lock screen widget.\n\n" +
            SYSTEM + "\n\n----------\n\n" + request(description, dataSources) +
            "\n\nReply with only the JSON object, so I can copy your whole reply into the app."

    /** The value placeholders, as the home screen designer is told them (without its layout advice). */
    private val VALUES: String = Prompts.SYSTEM.let { s ->
        s.substring(s.indexOf("{greeting} is \"Good"), s.indexOf("Limits: at most"))
            .lines().filterNot { it.startsWith("Big widgets must") || it.startsWith("(next hours, the next days") }
            .joinToString("\n")
    }

    val SYSTEM: String = """
You design lock screen widgets for the lock screen widget row of Samsung One UI. You reply with one JSON
object and nothing else: no explanation and no code fence.

A lock widget is tiny and in one color: white, which the phone tints to match the lock clock, standing on
the wallpaper with no background. It comes in two sizes, both from the same design:
- 1x1 (about 60 dp square): the icon (inside a ring gauge when "ring" is set) over "short", a value of at
  most 5 characters, like "72", "58°" or "3".
- 2x1 (about 130 x 60 dp): the icon beside "title" (bold, 14) over "detail" (soft, 12). Keep each to about
  18 characters: one line each.

Fields:
- "name": 2 to 4 words, for the user's list.
- "icon": one of ${LockDesign.ICONS.joinToString(", ")}. "weather" follows the current weather.
- "short", "title", "detail": text with {placeholders}. "a || b" uses b when a value in a is missing (like
  "{notify.new} || {notify.empty}"). A detail line with a missing value is left out; a missing value in
  short or title shows "--".
- "ring" (optional): a placeholder that gives 0 to 100 (like "{health.charge}"), drawn as a gauge round the
  icon. Only for a score or percentage.
- "tap" (optional): what a tap opens: ${TapKind.entries.joinToString(", ") { it.name }} (the app for it), a
  placeholder that is a tap (like "{notify.1.open}" or "{calendar.1.link}"), "music:toggle", or
  "app:<package name>".

Show one thing well: the number that matters at a glance in short and title, its context in detail.
No colors and no layout: the phone draws it.

$VALUES
Lock widgets can also use {crypto.SYMBOL.arrow}: "▲" or "▼" by the day's change. A coin named in a
placeholder is fetched for the widget, so any symbol works.

Example: {"name":"Charge","icon":"bolt","short":"{health.charge}","title":"Charge {health.charge}%",
"detail":"{health.charge.label}","ring":"{health.charge}","tap":"health"}
""".trim()
}
