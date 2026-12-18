package com.sidequest.widgetmaker.notify

/** A notification still waiting in the shade, as the missed-notifications widget shows it. */
data class Alert(
    /** A short stable id for opening it from a tap. */
    val id: String,
    val packageName: String,
    val app: String,
    /** Who it's from (or its title). */
    val who: String,
    val text: String,
    val postedAt: Long,
    /** A text or chat message (its category, style or app says so). */
    val message: Boolean,
)

/** Which notifications count as missed, and the widget values for them. Free of Android, so it can be tested. */
object AlertsMath {
    /** How many the widget can list. */
    const val MAX = 6

    /** Texting and chat apps, for "Only messaging apps" (besides any notification that says it's a message). */
    val MESSAGING_APPS = setOf(
        "com.google.android.apps.messaging", "com.samsung.android.messaging", "com.android.mms", "com.android.messaging",
        "com.whatsapp", "com.whatsapp.w4b", "org.thoughtcrime.securesms", "org.telegram.messenger", "org.telegram.plus",
        "com.discord", "com.facebook.orca", "com.facebook.mlite", "com.instagram.android", "com.snapchat.android",
        "com.Slack", "com.microsoft.teams", "com.google.android.apps.dynamite", "com.viber.voip", "jp.naver.line.android",
        "com.kakao.talk", "com.tencent.mm", "com.skype.raider", "im.vector.app", "com.beeper.android",
        "com.google.android.apps.googlevoice", "com.textra", "com.p1.chompsms", "xyz.klinker.messenger",
        "com.apple.android.messages", "ch.threema.app", "com.wire", "chat.simplex.app", "com.groupme.android",
    )

    /** Things that sound like a reply to cheer you up when nothing's waiting. Short enough for a pill. */
    val PHRASES = listOf(
        "All good", "Nothing new", "All quiet", "All caught up", "Quiet for now", "Peace and quiet",
        "Nothing to see", "You're all set", "Zen mode", "Smooth sailing",
    )

    /** Whether a notification is a text or chat message: by its category, its messaging style or its app. */
    fun isMessage(category: String?, template: String?, packageName: String, smsApp: String?): Boolean =
        category == "msg" || template?.endsWith("MessagingStyle") == true ||
            packageName in MESSAGING_APPS || (smsApp != null && packageName == smsApp)

    /** The ones the widget shows, newest first. */
    fun shown(alerts: List<Alert>, messagesOnly: Boolean): List<Alert> =
        alerts.filter { !messagesOnly || it.message }.sortedByDescending { it.postedAt }

    /** How long ago, short: "now", "5m", "2h", "3d". */
    fun ago(ms: Long): String {
        val m = (ms / 60_000).coerceAtLeast(0)
        return when {
            m < 1 -> "now"
            m < 60 -> "${m}m"
            m < 24 * 60 -> "${m / 60}h"
            else -> "${m / (24 * 60)}d"
        }
    }

    /** A catchphrase for the empty state: a new one every hour, steady in between so redraws don't flicker. */
    fun phrase(nowMs: Long): String {
        val hour = nowMs / 3_600_000
        // A little mixing so neighbouring hours don't step through the list in order.
        val n = ((hour * 2_654_435_761L) ushr 7).mod(PHRASES.size.toLong()).toInt()
        return PHRASES[n]
    }

    private fun initial(text: String) = text.trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "•"

    /**
     * notify.count ("3", set only when something's waiting), notify.new ("3 new"), notify.empty ("Nothing new", or
     * how to allow access), notify.phrase (a catchphrase), notify.access ("yes" once allowed), and for N = 1 to 6:
     * notify.N.who, .text, .app, .package, .initial, .ago, .line ("Mom · Call me") and .open (opens it).
     */
    fun values(alerts: List<Alert>, hasAccess: Boolean, messagesOnly: Boolean, nowMs: Long): Map<String, String> {
        val out = mutableMapOf<String, String>()
        out["notify.empty"] = if (hasAccess) "Nothing new" else "Allow notification access"
        out["notify.phrase"] = if (hasAccess) phrase(nowMs) else "Allow access"
        if (!hasAccess) return out
        out["notify.access"] = "yes"
        val list = shown(alerts, messagesOnly)
        if (list.isEmpty()) return out
        out["notify.count"] = if (list.size > 99) "99+" else list.size.toString()
        out["notify.new"] = "${out["notify.count"]} new"
        list.take(MAX).forEachIndexed { i, a ->
            val n = i + 1
            val who = a.who.ifBlank { a.app }
            out["notify.$n.who"] = who
            out["notify.$n.text"] = a.text
            out["notify.$n.app"] = a.app
            out["notify.$n.package"] = a.packageName
            out["notify.$n.initial"] = initial(who)
            out["notify.$n.ago"] = ago(nowMs - a.postedAt)
            out["notify.$n.line"] = listOf(who, a.text).filter { it.isNotBlank() }.joinToString(" · ")
            out["notify.$n.open"] = "notify:${a.id}"
        }
        return out
    }
}
