package com.sidequest.widgetmaker.spec

/**
 * The ready-made designs, in a calm, flat language like the Claude app's widgets: one ground, a quiet label at the
 * top (a small icon and the subject in the soft ink), one large value, then plain rows standing on the ground (a
 * title over a soft detail). At most one box (the tile tone, corner 16) holds content of another kind, and one
 * accent color marks what matters now or the main button. Type comes in a few sizes (13, 15, 17, 20 and a 34 or
 * 48 bold hero), and each larger size adds a layer rather than making the small one bigger. Colors here are the
 * Expressive blue; each theme swaps them for its own (the phone's palette, frosted glass...).
 *
 * Every design is responsive: slim (one row), 2×2, wide and tall each show what fits. Listed by category, the
 * first of each being the one its menu shows.
 */
internal object StarterDesigns {
    private const val SOFT = "#FFEEF3FB"
    private const val INK = "#FF0D2142"
    private const val SUB = "#B30D2142"
    private const val TILE = "#FFD6E3F7"
    private const val STRONG = "#FF2F5C9E"
    private const val POP = "#FFFF9E7A"
    private const val LIGHT = "#FFEEF3FB"
    private const val LSUB = "#B3EEF3FB"
    private const val ON_POP = "#FF3A1608"

    private const val CHARGE_LEVELS = """"levels":[{"from":0,"color":"#FFFF5C5C"},{"from":34,"color":"#FFFFC857"},{"from":67,"color":"#FF4CD964"}]"""

    /** A soft card. */
    private fun card(name: String, padding: Int, root: String, extra: String = "") =
        """{"name":"$name","background":"$SOFT","cornerRadius":28,"padding":$padding$extra,"root":$root}"""

    /** A hero shape, in the strong tone. */
    private fun hero(name: String, shape: String, padding: Int, root: String) =
        """{"name":"$name","background":"$STRONG","cornerRadius":28,"padding":$padding,"shape":"$shape","root":$root}"""

    /** Children with a small gap between them. */
    private fun gapped(parts: List<String>, gap: Int = 6) = parts.joinToString(""",{"type":"spacer","size":$gap},""")

    private fun spacer(size: Int, show: String = "") =
        """{"type":"spacer","size":$size${if (show.isEmpty()) "" else ""","show":$show"""}}"""

    /**
     * The quiet label a widget opens with: a small icon and its subject in the soft ink, top left; [end] (JSON,
     * optional) at the far end of the row.
     */
    private fun label(icon: String, text: String, end: String? = null) = """
        {"type":"row","verticalAlign":"center","children":[
         {"type":"icon","name":"$icon","size":16,"color":"$SUB"},
         {"type":"spacer","size":6},
         {"type":"text","text":"$text","size":15,"color":"$SUB","weight":"medium","grow":true,"maxLines":1}${end?.let { ",$it" }.orEmpty()}]}"""

    /** The quiet label with today's date (clock [format]) as its subject. */
    private fun dateLabel(icon: String, format: String, end: String? = null) = """
        {"type":"row","verticalAlign":"center","children":[
         {"type":"icon","name":"$icon","size":16,"color":"$SUB"},
         {"type":"spacer","size":6},
         {"type":"clock","format":"$format","size":15,"color":"$SUB","weight":"medium","grow":true}${end?.let { ",$it" }.orEmpty()}]}"""

    /** The one box a widget may have: the tile tone, corner 16. */
    private fun box(children: String, extra: String = "") =
        """{"type":"column","background":"$TILE","cornerRadius":16,"padding":12$extra,"children":[$children]}"""

    /** A value on the ground: the number, bold (a size smaller when narrow), over what it is, soft. */
    private fun stat(value: String, label: String, extra: String = "") = """
        {"type":"column","grow":true$extra,"children":[
         {"type":"text","text":"$value","size":20,"color":"$INK","weight":"bold","maxLines":1,"show":{"minWidth":250}},
         {"type":"text","text":"$value","size":17,"color":"$INK","weight":"bold","maxLines":1,"show":{"maxWidth":249}},
         {"type":"text","text":"$label","size":13,"color":"$SUB","maxLines":1}]}"""

    /** Values side by side on the ground, 16 apart. */
    private fun stats(vararg parts: String) = """{"type":"row","children":[${parts.joinToString(""",{"type":"spacer","size":16},""")}]}"""

    /** A named level on the ground: its name and value (side by side when wide), and a thin bar under them. */
    private fun meter(name: String, value: String, pct: String) = """
        {"type":"column","children":[
         {"type":"row","show":{"minWidth":250},"children":[
          {"type":"text","text":"$name","size":15,"color":"$INK","weight":"medium","grow":true,"maxLines":1},
          {"type":"text","text":"$value","size":15,"color":"$SUB","maxLines":1}]},
         {"type":"column","show":{"maxWidth":249},"children":[
          {"type":"text","text":"$name","size":15,"color":"$INK","weight":"medium","maxLines":1},
          {"type":"text","text":"$value","size":15,"color":"$SUB","maxLines":1}]},
         {"type":"spacer","size":6},
         {"type":"progress","value":"$pct","color":"$STRONG","trackColor":"$TILE","height":6,"tone":"strong"}]}"""

    /** A line on the ground: a small icon, [text] and, soft at the end, [side]. [show] is its size rule (JSON). */
    private fun line(icon: String, text: String, side: String, show: String = "{}", accent: Boolean = false) = """
        {"type":"column","show":$show,"children":[
         {"type":"spacer","size":12},
         {"type":"row","verticalAlign":"center","children":[
          {"type":"icon","name":"$icon","size":16,"color":"${if (accent) STRONG else SUB}"${if (accent) ""","tone":"strong"""" else ""}},
          {"type":"spacer","size":8},
          {"type":"text","text":"$text","size":15,"color":"$INK","weight":"medium","grow":true,"maxLines":1},
          {"type":"text","text":"$side","size":13,"color":"$SUB","maxLines":1,"show":{"minWidth":200}}]}]}"""

    /** Forecast hour [n] on the ground: its time, sky and temperature, the first one's time in the accent. */
    private fun hourCol(n: Int) = """
        {"type":"column","align":"center","grow":true,${if (n > 3) "\"show\":{\"minWidth\":250}," else ""}"children":[
         {"type":"text","text":"{weather.h$n.time}","size":13,"color":"${if (n == 1) STRONG else SUB}","weight":"medium","align":"center","maxLines":1${if (n == 1) ""","tone":"strong"""" else ""}},
         {"type":"spacer","size":4},
         {"type":"icon","name":"sun","live":"{weather.h$n.icon}","size":20,"color":"$POP"},
         {"type":"spacer","size":4},
         {"type":"text","text":"{weather.h$n.temp}","size":15,"color":"$INK","weight":"medium","align":"center","maxLines":1}]}"""

    private fun hours(count: Int = 4, show: String = "") =
        """{"type":"row"${if (show.isEmpty()) "" else ""","show":$show"""},"children":[${(1..count).joinToString(",", transform = ::hourCol)}]}"""

    /** Forecast day [n] as a row on the ground: the day, its sky, the high and, soft, the low. */
    private fun dayRow(n: Int) = """
        {"type":"column","children":[
         {"type":"spacer","size":10},
         {"type":"row","verticalAlign":"center","children":[
          {"type":"text","text":"{weather.d$n.day}","size":15,"color":"$INK","weight":"medium","grow":true,"maxLines":1},
          {"type":"icon","name":"sun","live":"{weather.d$n.icon}","size":18,"color":"$POP"},
          {"type":"text","text":"  {weather.d$n.high}","size":15,"color":"$INK","weight":"medium","maxLines":1},
          {"type":"text","text":"  {weather.d$n.low}","size":15,"color":"$SUB","maxLines":1}]}]}"""

    /** Forecast day [n]'s name, icon and high, over its point on the chart (days past 4 only on wide widgets). */
    private fun forecastDayTop(n: Int) = """
        {"type":"column","align":"center","grow":true,${if (n > 4) "\"show\":{\"minWidth\":420}," else ""}"children":[
         {"type":"text","text":"{weather.d$n.day}","size":13,"color":"$SUB","align":"center","maxLines":1},
         {"type":"icon","name":"sun","live":"{weather.d$n.icon}","size":20,"color":"$POP"},
         {"type":"text","text":"{weather.d$n.high}","size":13,"color":"$INK","weight":"bold","align":"center","maxLines":1}]}"""

    /** Forecast day [n]'s low and rain chance, under its point on the chart. */
    private fun forecastDayBottom(n: Int) = """
        {"type":"column","align":"center","grow":true,${if (n > 4) "\"show\":{\"minWidth\":420}," else ""}"children":[
         {"type":"text","text":"{weather.d$n.low}","size":13,"color":"$SUB","align":"center","maxLines":1},
         {"type":"text","text":"{weather.d$n.rain}","size":13,"color":"$STRONG","align":"center","maxLines":1,"tone":"strong"}]}"""

    /** Charge, Effort or Rest ([n] 0, 1, 2) as a ring in the NOOP colors, with its name under it when [label]. */
    private fun noopRing(n: Int, size: Int, thickness: Int, textSize: Int, label: Boolean): String {
        val (value, text, name) = listOf(
            Triple("{health.charge}", "{health.charge}", "Charge"),
            Triple("{health.effort.pct}", "{health.effort}", "Effort"),
            Triple("{health.rest}", "{health.rest}", "Rest"),
        )[n]
        val extra = when (n) {
            0 -> """,$CHARGE_LEVELS,"levelOf":"{health.charge}""""
            1 -> ""","tone":"strong""""
            else -> ""
        }
        val under = if (label) """,{"type":"text","text":"$name","size":13,"color":"$SUB","align":"center","maxLines":1}""" else ""
        return """{"type":"column","align":"center","grow":true,"children":[
            {"type":"ring","value":"$value","text":"$text","size":$size,"thickness":$thickness,"textSize":$textSize,"color":"$POP","trackColor":"$TILE","textColor":"$INK"$extra}$under]}"""
    }

    /** The three NOOP rings side by side. */
    private fun noopRings(size: Int, thickness: Int, textSize: Int, label: Boolean) =
        (0..2).joinToString(",") { noopRing(it, size, thickness, textSize, label) }

    /** One NOOP number, big, with its icon over it and what it is under it (a page of a small widget). */
    private fun noopStat(icon: String, value: String, label: String, size: Int = 20) = """
        {"type":"column","align":"center","children":[
         {"type":"icon","name":"$icon","size":${size - 4},"color":"$SUB"},
         {"type":"text","text":"$value","size":$size,"color":"$INK","weight":"bold","align":"center","maxLines":1},
         {"type":"text","text":"$label","size":13,"color":"$SUB","align":"center","maxLines":1}]}"""

    /** One NOOP number with its icon and what it is beside it (a page of a narrow one-row widget). */
    private fun noopSingle(icon: String, value: String, label: String) = """
        {"type":"row","align":"center","verticalAlign":"center","show":{"ifSet":"$value"},"children":[
         {"type":"icon","name":"$icon","size":16,"color":"$SUB"},
         {"type":"text","text":"  $value","size":20,"color":"$INK","weight":"bold","maxLines":1},
         {"type":"text","text":"  $label","size":13,"color":"$SUB","maxLines":1}]}"""

    /** Two NOOP numbers side by side, each with its icon (a page of a pill). */
    private fun noopPair(i1: String, v1: String, l1: String, i2: String, v2: String, l2: String) = """
        {"type":"row","align":"center","verticalAlign":"center","children":[
         {"type":"icon","name":"$i1","size":16,"color":"$SUB"},
         {"type":"text","text":" $v1","size":17,"color":"$INK","weight":"bold","maxLines":1},
         {"type":"text","text":" $l1","size":13,"color":"$SUB","maxLines":1},
         {"type":"spacer","size":16},
         {"type":"icon","name":"$i2","size":16,"color":"$SUB"},
         {"type":"text","text":" $v2","size":17,"color":"$INK","weight":"bold","maxLines":1},
         {"type":"text","text":" $l2","size":13,"color":"$SUB","maxLines":1}]}"""

    /** Today's heart rate as a chart in the box: now and the day's range over it, and the times under it when [times]. */
    private fun noopHeart(times: Boolean) = """
        {"type":"column","grow":true,"background":"$TILE","cornerRadius":16,"padding":10,"children":[
         {"type":"row","verticalAlign":"center","children":[
          {"type":"icon","name":"heart","size":14,"color":"$POP"},
          {"type":"text","text":" {health.heart.last} bpm","size":13,"color":"$INK","weight":"bold","grow":true,"maxLines":1},
          {"type":"text","text":"{health.heartMin}–{health.heartMax}","size":13,"color":"$SUB","maxLines":1}]},
         {"type":"chart","series":"{health.heart.series}","height":40,"color":"$STRONG","grow":true}${if (times) """,
         {"type":"row","children":[
          {"type":"text","text":"{health.heart.start}","size":13,"color":"$SUB","grow":true,"maxLines":1},
          {"type":"text","text":"{health.heart.mid}","size":13,"color":"$SUB","grow":true,"align":"center","maxLines":1},
          {"type":"text","text":"{health.heart.end}","size":13,"color":"$SUB","maxLines":1}]}""" else ""}]}"""

    /**
     * Restart (back), play/pause and skip, side by side. [small]: plain back and skip icons around a smaller play
     * button, narrow enough for a 2×2, a circle or a side circle; [tiny] smaller still, and with [noRestart] just
     * play/pause and skip, for a round shape under 120 dp (a 1×1 circle), where three don't fit; otherwise plain
     * back and skip around a filled play disc.
     */
    internal fun musicButtons(small: Boolean, tiny: Boolean = false, noRestart: Boolean = false) = if (tiny) """${if (noRestart) "" else """
        {"type":"row","padding":2,"tap":"music:prev","children":[{"type":"icon","name":"previous","size":14,"color":"$INK"}]},"""}
        {"type":"row","tone":"pop","cornerRadius":12,"padding":4,"tap":"music:toggle","children":[{"type":"icon","name":"play","live":"{music.playIcon}","size":16,"color":"$ON_POP"}]},
        {"type":"row","padding":2,"tap":"music:next","children":[{"type":"icon","name":"next","size":14,"color":"$INK"}]}""" else if (small) """
        {"type":"row","padding":4,"tap":"music:prev","children":[{"type":"icon","name":"previous","size":18,"color":"$INK"}]},
        {"type":"spacer","size":4},
        {"type":"row","tone":"pop","cornerRadius":16,"padding":6,"tap":"music:toggle","children":[{"type":"icon","name":"play","live":"{music.playIcon}","size":20,"color":"$ON_POP"}]},
        {"type":"spacer","size":4},
        {"type":"row","padding":4,"tap":"music:next","children":[{"type":"icon","name":"next","size":18,"color":"$INK"}]}""" else """
        {"type":"row","padding":7,"tap":"music:prev","children":[{"type":"icon","name":"previous","size":20,"color":"$INK"}]},
        {"type":"spacer","size":4},
        {"type":"row","tone":"pop","cornerRadius":20,"padding":9,"tap":"music:toggle","children":[{"type":"icon","name":"play","live":"{music.playIcon}","size":22,"color":"$ON_POP"}]},
        {"type":"spacer","size":4},
        {"type":"row","padding":7,"tap":"music:next","children":[{"type":"icon","name":"next","size":20,"color":"$INK"}]}"""

    /**
     * What's playing with restart, play/pause and skip, laid out to fit: in a row beside the title when the widget
     * is wide (from [wideFrom] dp) or one row tall, else the title over the buttons, centered (a 2×2, and round
     * shapes like the circle and side circle at any size). Smaller buttons as it narrows. The art shows from 220 wide.
     */
    private fun nowPlaying(titleSize: Int, artistSize: Int, art: Int, wideFrom: Int): String {
        val title = """{"type":"text","text":"{music.title}","size":$titleSize,"color":"$INK","weight":"bold","maxLines":1}"""
        val artist = """{"type":"text","text":"{music.artist}","size":$artistSize,"color":"$SUB","maxLines":1,"show":{"minHeight":100}}"""
        fun row(show: String, buttons: String) = """
             {"type":"row","verticalAlign":"center","show":{$show},"children":[
              {"type":"art","size":$art,"cornerRadius":16,"show":{"minWidth":220}},
              {"type":"spacer","size":12,"show":{"minWidth":220}},
              {"type":"column","grow":true,"children":[$title,$artist]},
              {"type":"spacer","size":6},
              $buttons]}"""
        return listOf(
            row(""""minWidth":$wideFrom""", musicButtons(small = false)),
            // One row tall and narrower: small buttons, so the title keeps some room.
            row(""""maxWidth":${wideFrom - 1},"maxHeight":99,"round":false""", musicButtons(small = true, tiny = true)),
            """
             {"type":"column","align":"center","show":{"maxWidth":${wideFrom - 1},"anyOf":[{"minHeight":100},{"round":true}]},"children":[
              ${title.replace(""""maxLines"""", """"align":"center","maxLines"""")},
              ${artist.replace(""""maxLines"""", """"align":"center","maxLines"""")},
              {"type":"spacer","size":8},
              {"type":"row","align":"center","verticalAlign":"center","show":{"minWidth":120},"children":[${musicButtons(small = true)}]},
              {"type":"row","align":"center","verticalAlign":"center","show":{"maxWidth":119,"round":false},"children":[${musicButtons(small = true, tiny = true)}]},
              {"type":"row","align":"center","verticalAlign":"center","show":{"maxWidth":119,"round":true},"children":[${musicButtons(small = true, tiny = true, noRestart = true)}]}]}""",
        ).joinToString(",")
    }

    /** The drive time as a chip over the traffic map: the car, the minutes and the delay when there is one. */
    private fun trafficChip(size: Int, delayShow: String = "") = """
        {"type":"row","verticalAlign":"center","background":"$SOFT","cornerRadius":16,"padding":8,"show":{"ifSet":"{traffic.commute}"},"children":[
         {"type":"icon","name":"car","size":${size + 2},"color":"$STRONG"},
         {"type":"text","text":" {traffic.commute}","size":$size,"color":"$INK","weight":"bold","maxLines":1},
         {"type":"text","text":"  {traffic.delay}","size":$size,"color":"$SUB","maxLines":1,"show":{"ifSet":"{traffic.delay}"$delayShow}}]}"""

    /** Event [n] as a row on the ground: its title, and when, soft, at the end (under it when narrow). It opens the event. */
    private fun eventRow(n: Int) = """
        {"type":"column","show":{"ifSet":"{calendar.$n}"},"tap":"{calendar.$n.link}","children":[
         {"type":"spacer","size":12},
         {"type":"row","verticalAlign":"center","show":{"minWidth":250},"children":[
          {"type":"text","text":"{calendar.$n}","size":15,"color":"$INK","weight":"medium","grow":true,"maxLines":1},
          {"type":"spacer","size":8},
          {"type":"text","text":"{calendar.$n.when}","size":13,"color":"$SUB","maxLines":1}]},
         {"type":"text","text":"{calendar.$n}","size":15,"color":"$INK","weight":"medium","maxLines":1,"show":{"maxWidth":249}},
         {"type":"text","text":"{calendar.$n.when}","size":13,"color":"$SUB","maxLines":1,"show":{"maxWidth":249}}]}"""

    /** Events [from]..[to] as rows, each from [first] dp tall plus [step] for every one before it. */
    private fun eventRows(from: Int, to: Int, first: Int, step: Int = 40) = (from..to).joinToString(",") {
        """{"type":"column","show":{"minHeight":${first + step * (it - from)}},"children":[${eventRow(it)}]}"""
    }

    /** A new event: a filled disc with a plus, the main button. */
    private const val ADD_EVENT = """{"type":"row","tone":"pop","cornerRadius":16,"padding":4,"tap":"calendar-new","children":[{"type":"text","text":" + ","size":17,"color":"$ON_POP","weight":"bold","maxLines":1}]}"""

    private const val DEVICE_LEVELS = """"levels":[{"from":0,"color":"#FFFF5C5C"},{"from":20,"color":"#FFFFB74D"},{"from":40,"color":"#FF4CD964"}]"""

    /**
     * Device [n]'s battery as a fixed-height pill: its icon and percent inside a bar filled to its level. With no
     * device there (or one that doesn't say its level), an empty pill, so the bars stay even, like One UI's.
     */
    private fun deviceBar(n: Int, show: String) = """
        {"type":"column","show":{${show.trimEnd(',')}},"children":[
         {"type":"progress","value":"{devices.$n.level}","height":34,"color":"#FF4CD964","trackColor":"$TILE","levelOf":"{devices.$n.level}",$DEVICE_LEVELS,
          "iconLive":"{devices.$n.icon}","text":"{devices.$n.pct}","textSize":15,"textColor":"$INK","show":{"ifSet":"{devices.$n.level}"}},
         {"type":"progress","value":"0","height":34,"color":"$TILE","trackColor":"$TILE","text":" ","textSize":15,"show":{"ifEmpty":"{devices.$n.level}"}},
         {"type":"spacer","size":8}]}"""

    /** Device [n]'s battery as a ring on the ground, its name under it. */
    private fun deviceRing(n: Int, show: String = "") = """
        {"type":"column","align":"center","grow":true,"show":{$show"ifSet":"{devices.$n.name}"},"children":[
         {"type":"ring","value":"{devices.$n.level}","text":"{devices.$n.num}","size":52,"thickness":6,"textSize":15,"color":"#FF4CD964","trackColor":"$TILE","textColor":"$INK","levelOf":"{devices.$n.level}",$DEVICE_LEVELS},
         {"type":"spacer","size":4,"show":{"minHeight":130}},
         {"type":"text","text":"{devices.$n.name}","size":13,"color":"$SUB","align":"center","maxLines":1,"show":{"minHeight":130}}]}"""

    /**
     * Missed notification [n] as a row on the ground: its app's icon, who it's from over the message, and (when
     * [ago]) how long ago, soft at the end. Tapping it opens it. [show] is its size rule (JSON, no braces).
     */
    private fun notifyRow(n: Int, ago: Boolean, show: String = "") = """
        {"type":"column","show":{$show"ifSet":"{notify.$n.who}"},"children":[
         {"type":"spacer","size":12},
         {"type":"row","verticalAlign":"center","tap":"{notify.$n.open}","children":[
          {"type":"appicon","packageName":"{notify.$n.package}","size":28},
          {"type":"spacer","size":10},
          {"type":"column","grow":true,"children":[
           {"type":"text","text":"{notify.$n.who}","size":15,"color":"$INK","weight":"medium","maxLines":1},
           {"type":"text","text":"{notify.$n.text}","size":13,"color":"$SUB","maxLines":1}]}${if (ago) """,
          {"type":"spacer","size":8},
          {"type":"text","text":"{notify.$n.ago}","size":13,"color":"$SUB","maxLines":1}""" else ""}]}]}"""

    /** A count in a small pill of the accent. */
    private fun countChip(value: String) =
        """{"type":"text","text":"$value","size":13,"color":"$ON_POP","weight":"bold","chip":true,"tone":"pop"}"""

    /**
     * A phone level as a One UI pill: [icon] inside a bar filled to [value] (0-100), and [text] at its end. [levels]
     * colors it by how full it is.
     */
    private fun phoneBar(icon: String, value: String, text: String, levels: String, show: String = "") = """
        {"type":"column","show":{$show},"children":[
         {"type":"progress","value":"$value","height":34,"color":"#FF4CD964","trackColor":"$TILE","levelOf":"$value",$levels,
          "icon":"$icon","text":"$text","textSize":15,"textColor":"$INK"},
         {"type":"spacer","size":8}]}"""

    /** Fuller is worse (memory, storage, heat): green, then amber, then red. */
    private const val FULLER_WORSE = """"levels":[{"from":0,"color":"#FF4CD964"},{"from":70,"color":"#FFFFB74D"},{"from":88,"color":"#FFFF5C5C"}]"""

    /** A value of the phone's on the ground when there's only one line of room: an icon and the value. */
    private fun phoneStat(icon: String, value: String, show: String = "") = """
        {"type":"row","verticalAlign":"center","grow":true,"show":{$show},"children":[
         {"type":"icon","name":"$icon","size":18,"color":"$SUB"},
         {"type":"text","text":" $value","size":17,"color":"$INK","weight":"bold","maxLines":1}]}"""

    /** A filled pill button in the accent, for one action on a row. */
    private fun pillButton(text: String, tap: String) =
        """{"type":"text","text":"$text","size":13,"color":"$ON_POP","weight":"bold","chip":true,"tone":"pop","tap":"$tap","show":{"ifSet":"$tap"}}"""

    private fun egg(n: Int, minHeight: Int) = """
        {"type":"column","show":{"minHeight":$minHeight,"ifSet":"{mq.egg.$n}"},"children":[
         {"type":"spacer","size":12},
         {"type":"row","verticalAlign":"center","children":[
          {"type":"text","text":"{mq.egg.$n}","size":15,"color":"$INK","weight":"medium","grow":true,"maxLines":1},
          ${pillButton("Hatch", "{mq.egg.$n.hatch}")}]},
         {"type":"text","text":"{mq.egg.$n.left}","size":13,"color":"$SUB","maxLines":1},
         {"type":"spacer","size":6},
         {"type":"progress","value":"{mq.egg.$n.progress}","color":"$STRONG","trackColor":"$TILE","height":6,"tone":"strong"}]}"""

    private fun adventure(n: Int, minHeight: Int) = """
        {"type":"column","show":{"minHeight":$minHeight,"ifSet":"{mq.adv.$n}"},"children":[
         {"type":"spacer","size":12},
         {"type":"row","verticalAlign":"center","children":[
          {"type":"text","text":"{mq.adv.$n}","size":15,"color":"$INK","weight":"medium","maxLines":1,"grow":true},
          ${pillButton("Claim", "{mq.adv.$n.claim}")}]},
         {"type":"text","text":"{mq.adv.$n.team} · {mq.adv.$n.left}","size":13,"color":"$SUB","maxLines":1},
         {"type":"spacer","size":6},
         {"type":"progress","value":"{mq.adv.$n.progress}","color":"$STRONG","trackColor":"$TILE","height":6,"tone":"strong"}]}"""

    /** Quest [n] as a row: an empty ring to tick it off, its name and when it's due. */
    private fun quest(n: Int, minHeight: Int) = """
        {"type":"column","show":{"minHeight":$minHeight,"ifSet":"{mq.quest.$n}"},"children":[
         {"type":"spacer","size":10},
         {"type":"row","verticalAlign":"center","children":[
          {"type":"row","cornerRadius":14,"padding":3,"tap":"{mq.quest.$n.done}","children":[{"type":"icon","name":"check","size":18,"color":"$STRONG","tone":"strong"}]},
          {"type":"spacer","size":8},
          {"type":"column","grow":true,"children":[
           {"type":"text","text":"{mq.quest.$n}","size":15,"color":"$INK","weight":"medium","maxLines":1},
           {"type":"text","text":"{mq.quest.$n.when}","size":13,"color":"$SUB","maxLines":1,"show":{"ifSet":"{mq.quest.$n.when}"}}]}]}]}"""

    private fun member(n: Int, minHeight: Int) = """
        {"type":"column","grow":true,"show":{"minHeight":$minHeight,"ifSet":"{mq.party.$n}"},"children":[
         {"type":"text","text":"{mq.party.$n}","size":15,"color":"$INK","weight":"medium","maxLines":1},
         {"type":"text","text":"{mq.party.$n.level}","size":13,"color":"$STRONG","tone":"strong","maxLines":1},
         {"type":"text","text":"{mq.party.$n.hp}","size":13,"color":"$SUB","maxLines":1,"show":{"minWidth":250}},
         {"type":"spacer","size":6},
         {"type":"progress","value":"{mq.party.$n.hpPct}","color":"$STRONG","trackColor":"$TILE","height":6,"tone":"strong"}]}"""

    private fun bounty(n: Int, minHeight: Int) = """
        {"type":"column","show":{"minHeight":$minHeight,"ifSet":"{mq.bounty.$n}"},"children":[
         {"type":"spacer","size":10},
         {"type":"row","children":[
          {"type":"text","text":"{mq.bounty.$n}","size":15,"color":"$INK","weight":"medium","grow":true,"maxLines":1},
          {"type":"text","text":"{mq.bounty.$n.progress}","size":13,"color":"$SUB","show":{"minWidth":250}}]},
         {"type":"spacer","size":6},
         {"type":"progress","value":"{mq.bounty.$n.pct}","color":"$STRONG","trackColor":"$TILE","height":6,"tone":"strong"}]}"""

    private fun coin(symbol: String, minHeight: Int) = """
        {"type":"column","show":{"minHeight":$minHeight},"children":[
         {"type":"spacer","size":12},
         {"type":"row","verticalAlign":"center","children":[
          {"type":"text","text":"$symbol","size":15,"color":"$INK","weight":"medium","grow":true,"maxLines":1},
          {"type":"text","text":"{crypto.$symbol.price}","size":15,"color":"$INK","maxLines":1},
          {"type":"spacer","size":8,"show":{"minWidth":250}},
          {"type":"text","text":"{crypto.$symbol.change}","size":13,"color":"$SUB","trendOf":"{crypto.$symbol.change}","maxLines":1,"show":{"minWidth":250}}]}]}"""

    /** Headline [n] as a row on the ground: the title, then its source, soft. */
    private fun newsRow(n: Int, first: Boolean = false) = """
        {"type":"column","show":{"ifSet":"{news.$n}"},"children":[
         ${if (first) "" else """{"type":"spacer","size":12},"""}
         {"type":"text","text":"{news.$n}","size":15,"color":"$INK","weight":"medium","maxLines":2},
         {"type":"text","text":"{news.$n.source}","size":13,"color":"$SUB","maxLines":1}]}"""

    /** Nearby event [n] as a row on the ground: its name over the venue, and when, soft, at the end. */
    private fun event(n: Int, minHeight: Int) = """
        {"type":"column","show":{"minHeight":$minHeight,"ifSet":"{events.$n}"},"children":[
         {"type":"spacer","size":12},
         {"type":"row","verticalAlign":"center","children":[
          {"type":"column","grow":true,"children":[
           {"type":"text","text":"{events.$n}","size":15,"color":"$INK","weight":"medium","maxLines":1},
           {"type":"text","text":"{events.$n.venue}","size":13,"color":"$SUB","maxLines":1}]},
          {"type":"text","text":"{events.$n.when}","size":13,"color":"$SUB","maxLines":1,"show":{"minWidth":250}}]}]}"""

    /**
     * Today's date the way Samsung's calendar widget shows it: the month and year, the weekday under them, then the
     * day of the month, huge. The names shorten when the widget is narrow, so no letters get cut.
     */
    private const val BIG_DATE = """
        {"type":"clock","format":"MMM yyyy","size":17,"color":"$INK","weight":"bold","show":{"minWidth":140}},
        {"type":"clock","format":"MMM","size":17,"color":"$INK","weight":"bold","show":{"maxWidth":139}},
        {"type":"clock","format":"EEEE","size":15,"color":"$SUB","show":{"minWidth":160}},
        {"type":"clock","format":"EEE","size":15,"color":"$SUB","show":{"maxWidth":159}},
        {"type":"spacer","grow":true},
        {"type":"clock","format":"d","size":88,"color":"$INK","weight":"bold","show":{"minWidth":140,"minHeight":180}},
        {"type":"clock","format":"d","size":64,"color":"$INK","weight":"bold","show":{"minWidth":140,"maxHeight":179}},
        {"type":"clock","format":"d","size":56,"color":"$INK","weight":"bold","show":{"maxWidth":139}}"""

    /** A big temperature: 34 bold, 48 when the widget is tall. */
    private fun bigTemp(extra: String = "") = """
        {"type":"text","text":"{weather.temp}","size":34,"color":"$INK","weight":"bold","maxLines":1,"show":{"maxHeight":279}$extra},
        {"type":"text","text":"{weather.temp}","size":48,"color":"$INK","weight":"bold","maxLines":1,"show":{"minHeight":280}$extra}"""

    val SOURCES = listOf(
        // Everyday
        Triple(
            "Countdown", "Counts the days to what's coming up.",
            hero("Countdown", "flower", 20, """
            {"type":"column","align":"center","verticalAlign":"center","children":[
             {"type":"text","text":"{countdown.1}","size":15,"color":"$LSUB","weight":"medium","align":"center","maxLines":1,"show":{"minHeight":130}},
             {"type":"row","verticalAlign":"bottom","children":[
              {"type":"text","text":"{countdown.1.days}","size":48,"color":"$LIGHT","weight":"bold","maxLines":1,"show":{"minHeight":130}},
              {"type":"text","text":"{countdown.1.days}","size":34,"color":"$LIGHT","weight":"bold","maxLines":1,"show":{"minHeight":100,"maxHeight":129}},
              {"type":"text","text":"{countdown.1.days}","size":28,"color":"$LIGHT","weight":"bold","maxLines":1,"show":{"maxHeight":99}},
              {"type":"text","text":" {countdown.1.unit}","size":15,"color":"$LSUB","maxLines":1}]},
             {"type":"text","text":"{countdown.1.date}","size":13,"color":"$LSUB","align":"center","maxLines":1,"show":{"minHeight":130}},
             {"type":"column","align":"center","show":{"minHeight":250},"children":[
              {"type":"spacer","size":16},
              {"type":"text","text":"{countdown.2.text}","size":13,"color":"$LSUB","align":"center","maxLines":1,"show":{"ifSet":"{countdown.2}"}},
              {"type":"spacer","size":4},
              {"type":"text","text":"{countdown.3.text}","size":13,"color":"$LSUB","align":"center","maxLines":1,"show":{"ifSet":"{countdown.3}"}}]}]}"""),
        ),
        Triple(
            "Daily briefing", "Weather, what's next and steps.",
            card("Daily briefing", 20, """
            {"type":"column","tap":"weather","children":[
             {"type":"row","verticalAlign":"center","grow":true,"show":{"maxHeight":129},"children":[
              {"type":"icon","name":"weather","size":28,"color":"$POP"},
              {"type":"text","text":" {weather.temp}","size":28,"color":"$INK","weight":"bold","maxLines":1},
              {"type":"spacer","size":12},
              {"type":"text","text":"{calendar.1}","size":15,"color":"$SUB","maxLines":1,"grow":true,"show":{"ifSet":"{calendar.1}"}}]},
             {"type":"column","grow":true,"show":{"minHeight":130},"children":[
              ${dateLabel("sun", "EEEE d MMMM")},
              {"type":"spacer","size":12},
              {"type":"row","verticalAlign":"center","children":[
               {"type":"text","text":"{weather.temp}","size":34,"color":"$INK","weight":"bold","maxLines":1},
               {"type":"spacer","size":8},
               {"type":"icon","name":"weather","size":28,"color":"$POP"},
               {"type":"spacer","grow":true}]},
              {"type":"text","text":"{weather.outlook}","size":15,"color":"$SUB","maxLines":1,"show":{"minHeight":160}},
              {"type":"spacer","grow":true},
              {"type":"column","show":{"ifSet":"{calendar.later}"},"tap":"{calendar.1.link}","children":[
               {"type":"text","text":"{calendar.1}","size":15,"color":"$INK","weight":"medium","maxLines":1,"show":{"ifSet":"{calendar.1}"}},
               {"type":"text","text":"{calendar.1.in}","size":13,"color":"$STRONG","tone":"strong","maxLines":1,"show":{"ifSet":"{calendar.1}"}},
               {"type":"text","text":"Nothing else today","size":15,"color":"$SUB","maxLines":1,"show":{"ifEmpty":"{calendar.1}"}}]},
              {"type":"column","show":{"ifEmpty":"{calendar.later}"},"children":[
               {"type":"text","text":"{calendar.tomorrow}","size":15,"color":"$INK","weight":"medium","maxLines":1,"show":{"ifSet":"{calendar.tomorrow}"}},
               {"type":"text","text":"Tomorrow {calendar.tomorrow.when}","size":13,"color":"$STRONG","tone":"strong","maxLines":1,"show":{"ifSet":"{calendar.tomorrow}"}},
               {"type":"text","text":"Nothing planned","size":15,"color":"$SUB","maxLines":1,"show":{"ifEmpty":"{calendar.tomorrow}"}}]},
              ${line("car", "{traffic.commute}", "{traffic.delay}", "{\"minHeight\":250,\"ifSet\":\"{traffic.commute}\"}")},
              ${line("steps", "{health.stepsLeft.text}", "", "{\"minHeight\":290,\"ifSet\":\"{health.stepsLeft.text}\"}")},
              ${line("bolt", "Charge {health.charge}", "{health.charge.label}", "{\"minHeight\":330,\"ifSet\":\"{health.charge}\"}")}]}]}"""),
        ),
        Triple(
            "Briefing list", "Your day as a list: weather and plans.",
            card("Briefing list", 20, """
            {"type":"column","tap":"weather","children":[
             {"type":"row","verticalAlign":"center","grow":true,"show":{"maxHeight":129},"children":[
              {"type":"icon","name":"weather","size":28,"color":"$POP"},
              {"type":"text","text":" {weather.temp}","size":28,"color":"$INK","weight":"bold","maxLines":1},
              {"type":"spacer","size":12},
              {"type":"text","text":"{calendar.1}","size":15,"color":"$SUB","maxLines":1,"grow":true,"show":{"ifSet":"{calendar.1}"}},
              {"type":"text","text":"{weather.outlook}","size":15,"color":"$SUB","maxLines":1,"grow":true,"show":{"ifEmpty":"{calendar.1}"}}]},
             {"type":"column","show":{"minHeight":130},"children":[
              ${dateLabel("sun", "EEEE d MMMM")},
              {"type":"spacer","size":4},
              {"type":"text","text":"{greeting}","size":20,"color":"$INK","weight":"bold","maxLines":1},
              ${line("weather", "{weather.temp}", "{weather.outlook}")},
              ${line("calendar", "{calendar.1}", "{calendar.1.in}", "{\"ifSet\":\"{calendar.later}\"}", accent = true)},
              ${line("calendar", "{calendar.tomorrow}", "Tomorrow", "{\"ifSet\":\"{calendar.tomorrow}\",\"ifEmpty\":\"{calendar.later}\"}", accent = true)},
              ${line("car", "{traffic.commute}", "{traffic.delay}", "{\"minHeight\":200,\"ifSet\":\"{traffic.commute}\"}")},
              ${line("bolt", "Charge {health.charge}", "{health.charge.label}", "{\"minHeight\":240,\"ifSet\":\"{health.charge}\"}")},
              ${line("steps", "{health.stepsLeft.text}", "", "{\"minHeight\":280,\"ifSet\":\"{health.stepsLeft.text}\"}")},
              ${line("calendar", "{calendar.2}", "{calendar.2.when}", "{\"minHeight\":320,\"ifSet\":\"{calendar.2}\"}")}]}]}"""),
        ),
        Triple(
            "Smart stack", "Your next meeting, music or the weather.",
            card("Smart stack", 20, """
            {"type":"column","verticalAlign":"center","tap":"weather","children":[
             {"type":"column","show":{"ifSet":"{calendar.soon}"},"tap":"{calendar.1.link}","children":[
              ${label("calendar", "{calendar.soon.in}")},
              {"type":"spacer","size":8},
              {"type":"text","text":"{calendar.1}","size":20,"color":"$INK","weight":"bold","maxLines":2},
              {"type":"text","text":"{calendar.1.where}","size":15,"color":"$SUB","maxLines":1,"show":{"minHeight":110,"ifSet":"{calendar.1.where}"}}]},
             {"type":"column","show":{"ifSet":"{music.playing}","ifEmpty":"{calendar.soon}"},"children":[${nowPlaying(titleSize = 15, artistSize = 13, art = 56, wideFrom = 260)}]},
             {"type":"column","show":{"ifEmpty":"{calendar.soon}{music.playing}"},"children":[
              {"type":"row","verticalAlign":"center","children":[
               {"type":"text","text":"{weather.temp}","size":34,"color":"$INK","weight":"bold","maxLines":1},
               {"type":"spacer","size":8},
               {"type":"icon","name":"weather","size":30,"color":"$POP"}]},
              {"type":"text","text":"{weather.outlook}","size":15,"color":"$SUB","maxLines":1,"show":{"minHeight":100}},
              {"type":"text","text":"High {weather.high} · Low {weather.low}","size":13,"color":"$SUB","maxLines":1,"show":{"minHeight":140}}]},
             {"type":"column","show":{"minHeight":240},"children":[
              {"type":"spacer","size":16},
              {"type":"column","show":{"ifEmpty":"{calendar.soon}{music.playing}"},"children":[${hours()}]},
              {"type":"column","show":{"ifSet":"{calendar.soon}"},"children":[${eventRow(2)}]},
              {"type":"progress","value":"{music.progress}","color":"$STRONG","trackColor":"$TILE","height":6,"tone":"strong","show":{"ifSet":"{music.playing}","ifEmpty":"{calendar.soon}"}}]}]}"""),
        ),

        // Clock & date
        Triple(
            "Stacked clock", "The hour over the minutes, big.",
            hero("Stacked clock", "cookie", 14, """
            {"type":"column","align":"center","verticalAlign":"center","tap":"clock","children":[
             {"type":"clock","format":"h:mm","size":15,"color":"$LIGHT","weight":"bold","show":{"maxHeight":129}},
             {"type":"column","align":"center","show":{"minHeight":130},"children":[
              {"type":"clock","format":"hh","size":46,"color":"$LIGHT","weight":"bold"},
              {"type":"clock","format":"mm","size":46,"color":"$LSUB","weight":"bold"},
              {"type":"clock","format":"EEE d","size":13,"color":"$LSUB","weight":"medium"}]},
             {"type":"row","verticalAlign":"center","show":{"minHeight":250,"ifSet":"{weather.temp}"},"children":[
              {"type":"icon","name":"weather","size":18,"color":"$POP"},
              {"type":"text","text":" {weather.temp}","size":13,"color":"$LIGHT","weight":"medium","maxLines":1}]}]}"""),
        ),
        Triple(
            "Big clock", "An analog clock with the date beside it.",
            card("Big clock", 20, """
            {"type":"column","tap":"clock","children":[
             {"type":"row","verticalAlign":"center","grow":true,"show":{"maxHeight":129},"children":[
              {"type":"analog","size":56,"handColor":"$INK","accent":"$POP","dialColor":"$STRONG"},
              {"type":"spacer","size":12},
              {"type":"column","grow":true,"children":[
               {"type":"clock","format":"h:mm","size":28,"color":"$INK","weight":"bold"},
               {"type":"clock","format":"EEE d","size":13,"color":"$SUB","weight":"medium"}]}]},
             {"type":"row","verticalAlign":"center","grow":true,"show":{"minHeight":130},"children":[
              {"type":"column","align":"center","verticalAlign":"center","grow":true,"children":[
               {"type":"analog","size":100,"handColor":"$INK","accent":"$POP","dialColor":"$STRONG"},
               {"type":"spacer","size":8,"show":{"maxWidth":249}},
               {"type":"clock","format":"EEE d","size":15,"color":"$SUB","weight":"medium","show":{"maxWidth":249}}]},
              {"type":"column","grow":true,"show":{"minWidth":250},"children":[
               {"type":"clock","format":"h:mm","size":34,"color":"$INK","weight":"bold"},
               {"type":"clock","format":"EEEE","size":15,"color":"$SUB","weight":"medium"},
               {"type":"clock","format":"MMMM d","size":15,"color":"$SUB"}]}]},
             {"type":"column","show":{"minHeight":250},"children":[
              {"type":"spacer","size":12},
              ${line("weather", "{weather.temp} · {weather.condition}", "High {weather.high}")},
              ${line("calendar", "{calendar.1}", "{calendar.1.when}", "{\"ifSet\":\"{calendar.1}\"}", accent = true)}]}]}"""),
        ),

        // Weather
        Triple(
            "Weather pill", "Now and its sky on a slanted pill.",
            hero("Weather pill", "sideCircle", 8, """
            {"type":"column","verticalAlign":"center","tap":"weather","children":[
             {"type":"row","align":"center","verticalAlign":"center","show":{"maxHeight":129},"children":[
              {"type":"icon","name":"weather","size":22,"color":"$POP"},
              {"type":"spacer","size":4},
              {"type":"text","text":"{weather.temp}","size":20,"color":"$LIGHT","weight":"bold","maxLines":1}]},
             {"type":"column","show":{"minHeight":130},"children":[
              {"type":"row","children":[
               {"type":"spacer","grow":true},
               {"type":"text","text":"{weather.temp}","size":34,"color":"$LIGHT","weight":"bold","maxLines":1},
               {"type":"spacer","size":12}]},
              {"type":"row","verticalAlign":"center","children":[
               {"type":"spacer","size":12},
               {"type":"icon","name":"weather","size":48,"color":"$POP"},
               {"type":"spacer","grow":true}]},
              {"type":"text","text":"{weather.condition}","size":13,"color":"$LSUB","align":"center","maxLines":1,"show":{"minHeight":250}}]}]}"""),
        ),
        Triple(
            "Weather gauge", "Now on a gauge from today's low to high.",
            card("Weather gauge", 20, """
            {"type":"column","tap":"weather","children":[
             {"type":"row","verticalAlign":"center","grow":true,"show":{"maxHeight":129},"children":[
              {"type":"ring","value":"{weather.temp}","min":"{weather.low}","max":"{weather.high}","sweep":240,"text":"","size":44,"thickness":6,"color":"$POP","trackColor":"$TILE"},
              {"type":"spacer","size":12},
              {"type":"column","grow":true,"children":[
               {"type":"text","text":"{weather.temp}","size":28,"color":"$INK","weight":"bold","maxLines":1},
               {"type":"text","text":"{weather.condition}","size":13,"color":"$SUB","maxLines":1}]}]},
             {"type":"column","grow":true,"show":{"minHeight":130},"children":[
              ${label("weather", "{weather.condition}", """{"type":"text","text":"Rain {weather.rain}","size":15,"color":"$SUB","maxLines":1,"show":{"minWidth":250,"ifSet":"{weather.rain}"}}""")},
              {"type":"row","grow":true,"align":"center","verticalAlign":"center","children":[
               {"type":"ring","value":"{weather.temp}","min":"{weather.low}","max":"{weather.high}","sweep":240,"text":"{weather.temp}","size":96,"thickness":10,"textSize":28,"color":"$POP","trackColor":"$TILE","textColor":"$INK"}]},
              {"type":"row","children":[
               {"type":"text","text":"{weather.low}","size":13,"color":"$SUB","maxLines":1,"grow":true},
               {"type":"text","text":"{weather.high}","size":13,"color":"$SUB","maxLines":1}]},
              {"type":"column","show":{"minHeight":250},"children":[{"type":"spacer","size":16},${hours()}]}]}]}"""),
        ),
        Triple(
            "Clock and weather", "The weather, the time and next hours.",
            card("Clock and weather", 20, """
            {"type":"column","tap":"weather","children":[
             {"type":"row","verticalAlign":"center","grow":true,"show":{"maxHeight":129},"children":[
              {"type":"icon","name":"weather","size":28,"color":"$POP"},
              {"type":"text","text":" {weather.temp}","size":28,"color":"$INK","weight":"bold","maxLines":1,"grow":true},
              {"type":"spacer","size":8},
              {"type":"clock","format":"h:mm","size":20,"color":"$SUB","weight":"medium"}]},
             {"type":"column","grow":true,"show":{"minHeight":130},"children":[
              ${dateLabel("weather", "h:mm")},
              {"type":"spacer","size":8},
              {"type":"row","verticalAlign":"center","children":[
               {"type":"column","grow":true,"children":[
                ${bigTemp()},
                {"type":"text","text":"{weather.condition}","size":15,"color":"$SUB","maxLines":1}]},
               {"type":"icon","name":"weather","size":44,"color":"$POP"}]},
              {"type":"spacer","grow":true},
              {"type":"column","show":{"minHeight":170},"children":[${hours()}]}]},
             {"type":"column","show":{"minHeight":290},"children":[
              {"type":"spacer","size":8},
              ${(1..3).joinToString(",", transform = ::dayRow)}]}]}"""),
        ),
        Triple(
            "Weather forecast", "Now, rain on the way and the days ahead.",
            card("Weather forecast", 20, """
            {"type":"column","tap":"weather","children":[
             {"type":"row","verticalAlign":"center","grow":true,"show":{"maxHeight":129},"children":[
              {"type":"icon","name":"weather","size":28,"color":"$POP"},
              {"type":"text","text":" {weather.temp}","size":28,"color":"$INK","weight":"bold","maxLines":1},
              {"type":"spacer","size":12},
              {"type":"text","text":"{weather.condition}","size":15,"color":"$SUB","maxLines":1,"grow":true},
              {"type":"text","text":"{weather.high} / {weather.low}","size":15,"color":"$SUB","maxLines":1,"show":{"minWidth":300}}]},
             {"type":"column","grow":true,"show":{"minHeight":130,"maxWidth":249},"children":[
              {"type":"row","verticalAlign":"top","children":[
               {"type":"column","grow":true,"children":[
                {"type":"row","verticalAlign":"center","children":[
                 {"type":"icon","name":"pin","size":14,"color":"$SUB"},
                 {"type":"text","text":" {weather.place}","size":15,"color":"$SUB","weight":"medium","maxLines":1}]},
                {"type":"text","text":"{weather.temp}","size":48,"color":"$INK","weight":"bold","maxLines":1}]},
               {"type":"icon","name":"weather","size":52,"color":"$POP"}]},
              {"type":"spacer","grow":true},
              {"type":"text","text":"{weather.condition}","size":15,"color":"$INK","weight":"medium","maxLines":1,"show":{"ifEmpty":"{weather.event}"}},
              {"type":"text","text":"{weather.event}","size":15,"color":"$INK","weight":"medium","maxLines":1,"show":{"ifSet":"{weather.event}"}},
              {"type":"text","text":"H {weather.high}   L {weather.low}","size":15,"color":"$SUB","maxLines":1},
              {"type":"column","show":{"minHeight":260},"children":[{"type":"spacer","size":16},${hours(3)}]},
              {"type":"column","show":{"minHeight":350},"children":[{"type":"spacer","size":8},${(1..3).joinToString(",", transform = ::dayRow)}]}]},
             {"type":"column","grow":true,"show":{"minWidth":250,"minHeight":130},"children":[
              ${label("pin", "{weather.place}")},
              {"type":"spacer","size":8},
              {"type":"row","grow":true,"verticalAlign":"center","children":[
               {"type":"column","children":[
                {"type":"row","verticalAlign":"center","children":[
                 {"type":"text","text":"{weather.temp}","size":34,"color":"$INK","weight":"bold","maxLines":1},
                 {"type":"spacer","size":6},
                 {"type":"icon","name":"weather","size":28,"color":"$POP"}]},
                {"type":"text","text":"{weather.condition}","size":15,"color":"$SUB","maxLines":1},
                {"type":"text","text":"High {weather.high} · Low {weather.low}","size":13,"color":"$SUB","maxLines":1,"show":{"minHeight":170}}]},
               {"type":"spacer","size":20},
               {"type":"column","grow":true,"children":[
                ${hours(3, "{\"maxHeight\":189}")},
                {"type":"row","show":{"minHeight":190},"children":[${(0..6).joinToString(",") { forecastDayTop(it) }}]},
                {"type":"spacer","size":4,"show":{"minHeight":190}},
                {"type":"chart","style":"range","series":"{weather.days.highs}","low":"{weather.days.lows}","count":5,"height":56,"color":"$STRONG","show":{"minHeight":190,"maxWidth":419}},
                {"type":"chart","style":"range","series":"{weather.days.highs}","low":"{weather.days.lows}","count":7,"height":56,"color":"$STRONG","show":{"minHeight":190,"minWidth":420}},
                {"type":"spacer","size":4,"show":{"minHeight":190}},
                {"type":"row","show":{"minHeight":190},"children":[${(0..6).joinToString(",") { forecastDayBottom(it) }}]}]}]},
              {"type":"text","text":"{weather.event}","size":15,"color":"$INK","weight":"medium","maxLines":1,"show":{"minHeight":250,"ifSet":"{weather.event}"}},
              {"type":"column","show":{"minHeight":330},"children":[{"type":"spacer","size":16},${hours(5)}]}]}]}"""),
        ),

        // Calendar
        Triple(
            "Upcoming events", "Today's date beside your next events.",
            card("Upcoming events", 20, """
            {"type":"column","tap":"calendar","children":[
             ${dateLabel("calendar", "EEE d MMM", ADD_EVENT)},
             {"type":"spacer","size":12},
             {"type":"text","text":"Turn on Your calendar in Settings","size":15,"color":"$SUB","maxLines":2,"show":{"ifEmpty":"{calendar.d0.num}"}},
             {"type":"text","text":"Nothing coming up","size":15,"color":"$SUB","maxLines":1,"show":{"ifSet":"{calendar.d0.num}","ifEmpty":"{calendar.1}"}},
             {"type":"column","show":{"ifSet":"{calendar.1}"},"tap":"{calendar.1.link}","children":[
              {"type":"text","text":"{calendar.1}","size":20,"color":"$INK","weight":"bold","maxLines":2},
              {"type":"spacer","size":4},
              {"type":"text","text":"{calendar.1.when}","size":15,"color":"$STRONG","weight":"medium","maxLines":1,"tone":"strong"}]},
             {"type":"column","grow":true,"scroll":true,"show":{"minHeight":200},"children":[${(2..8).joinToString(",", transform = ::eventRow)}]}]}"""),
        ),
        Triple(
            "Today's date", "The date, and what's coming up when tall.",
            card("Today's date", 20, """
            {"type":"column","tap":"calendar","children":[
             {"type":"row","verticalAlign":"center","grow":true,"show":{"maxHeight":129},"children":[
              {"type":"clock","format":"d","size":40,"color":"$INK","weight":"bold"},
              {"type":"spacer","size":12},
              {"type":"column","grow":true,"children":[
               {"type":"clock","format":"EEEE","size":17,"color":"$INK","weight":"bold","show":{"minWidth":200}},
               {"type":"clock","format":"EEE","size":17,"color":"$INK","weight":"bold","show":{"maxWidth":199}},
               {"type":"clock","format":"MMM yyyy","size":13,"color":"$SUB"}]}]},
             {"type":"column","grow":true,"show":{"minHeight":130},"children":[$BIG_DATE]},
             {"type":"column","show":{"minHeight":280},"children":[
              {"type":"spacer","size":8},
              {"type":"text","text":"Nothing coming up","size":15,"color":"$SUB","maxLines":1,"show":{"ifEmpty":"{calendar.1}"}},
              ${eventRows(1, 4, 280)}]}]}"""),
        ),
        Triple(
            "Month and agenda", "This month beside your next events.",
            card("Month and agenda", 16, """
            {"type":"column","tap":"calendar","children":[
             {"type":"row","verticalAlign":"center","grow":true,"show":{"maxHeight":129},"children":[
              {"type":"clock","format":"d","size":40,"color":"$INK","weight":"bold"},
              {"type":"spacer","size":12},
              {"type":"column","grow":true,"children":[
               {"type":"clock","format":"EEEE","size":15,"color":"$INK","weight":"bold","show":{"minWidth":200}},
               {"type":"clock","format":"EEE","size":15,"color":"$INK","weight":"bold","show":{"maxWidth":199}},
               {"type":"text","text":"{calendar.1}","size":13,"color":"$SUB","maxLines":1,"show":{"ifSet":"{calendar.1}"}},
               {"type":"text","text":"Nothing coming up","size":13,"color":"$SUB","show":{"ifEmpty":"{calendar.1}"}}]}]},
             {"type":"column","grow":true,"show":{"minHeight":130,"maxWidth":299,"maxHeight":299},"children":[
              $BIG_DATE,
              {"type":"text","text":"{calendar.1}","size":15,"color":"$SUB","maxLines":1,"show":{"minHeight":240,"ifSet":"{calendar.1}"}}]},
             {"type":"month","grow":true,"size":13,"color":"$INK","accent":"$POP","show":{"minHeight":300,"maxWidth":299}},
             {"type":"row","verticalAlign":"top","grow":true,"show":{"minWidth":300,"minHeight":130},"children":[
              {"type":"month","grow":true,"header":false,"size":13,"color":"$INK","accent":"$POP"},
              {"type":"spacer","size":16},
              {"type":"column","grow":true,"children":[
               ${dateLabel("calendar", "MMMM d", ADD_EVENT)},
               {"type":"text","text":"Nothing coming up","size":15,"color":"$SUB","show":{"ifEmpty":"{calendar.1}"}},
               ${eventRows(1, 5, 130, 36)}]}]}]}"""),
        ),
        Triple(
            "Month", "This month, with event days marked.",
            card("Month", 16, """
            {"type":"column","tap":"calendar","children":[
             {"type":"month","grow":true,"size":13,"color":"$INK","accent":"$POP","show":{"minHeight":130,"maxWidth":299}},
             {"type":"month","grow":true,"months":2,"size":13,"color":"$INK","accent":"$POP","show":{"minWidth":300,"minHeight":130,"maxHeight":299}},
             {"type":"month","grow":true,"weekNumbers":true,"size":17,"color":"$INK","accent":"$POP","show":{"minWidth":300,"minHeight":300}},
             {"type":"row","verticalAlign":"center","grow":true,"show":{"maxHeight":129},"children":[
              {"type":"clock","format":"d","size":34,"color":"$STRONG","weight":"bold","tone":"strong"},
              {"type":"spacer","size":12},
              {"type":"clock","format":"MMMM","size":20,"color":"$INK","weight":"bold","grow":true},
              {"type":"clock","format":"EEEE","size":15,"color":"$SUB","show":{"minWidth":250}}]}]}"""),
        ),

        // Health & fitness
        Triple(
            "Steps", "Today's steps in a ring to your goal.",
            hero("Steps", "cookie", 14, """
            {"type":"column","align":"center","verticalAlign":"center","tap":"health","children":[
             {"type":"row","verticalAlign":"center","show":{"maxHeight":129},"children":[
              {"type":"ring","value":"{health.stepsPct}","text":"","size":34,"thickness":5,"color":"$POP","trackColor":"#FF22477F"},
              {"type":"text","text":" {health.steps}","size":20,"color":"$LIGHT","weight":"bold","maxLines":1}]},
             {"type":"column","align":"center","show":{"minHeight":130},"children":[
              {"type":"ring","value":"{health.stepsPct}","text":"{health.steps}","size":116,"thickness":9,"textSize":20,"color":"$POP","trackColor":"#FF22477F","textColor":"$LIGHT"},
              {"type":"spacer","size":4},
              {"type":"text","text":"of {health.stepGoal}","size":13,"color":"$LSUB","align":"center","maxLines":1}]},
             {"type":"text","text":"{health.stepsLeft.text}","size":13,"color":"$LIGHT","weight":"medium","align":"center","maxLines":1,"show":{"minHeight":250}}]}"""),
        ),
        Triple(
            "Activity", "Steps, kcal, heart rate and effort.",
            card("Activity", 20, """
            {"type":"column","tap":"health","children":[
             {"type":"row","verticalAlign":"center","grow":true,"show":{"maxHeight":129},"children":[
              {"type":"ring","value":"{health.stepsPct}","text":"","size":34,"thickness":5,"color":"$STRONG","trackColor":"$TILE","tone":"strong"},
              {"type":"text","text":" {health.steps}","size":28,"color":"$INK","weight":"bold","maxLines":1,"grow":true},
              {"type":"text","text":"{health.kcal} kcal","size":15,"color":"$SUB","maxLines":1,"show":{"minWidth":250}}]},
             {"type":"column","grow":true,"show":{"minHeight":130},"children":[
              ${label("steps", "Activity", """{"type":"text","text":"{health.workout} · {health.workout.duration}","size":15,"color":"$STRONG","tone":"strong","maxLines":1,"show":{"minWidth":250,"ifSet":"{health.workout}"}}""")},
              {"type":"spacer","size":8},
              {"type":"row","verticalAlign":"bottom","children":[
               {"type":"text","text":"{health.steps}","size":34,"color":"$INK","weight":"bold","maxLines":1},
               {"type":"text","text":" steps","size":15,"color":"$SUB","maxLines":1}]},
              {"type":"spacer","size":8},
              {"type":"progress","value":"{health.stepsPct}","color":"$STRONG","trackColor":"$TILE","height":8,"tone":"strong"},
              {"type":"spacer","grow":true},
              {"type":"column","show":{"minHeight":170},"children":[
               {"type":"spacer","size":12},
               ${stats(stat("{health.kcal}", "kcal"), stat("{health.heart}", "bpm"), stat("{health.effort}", "effort", ""","show":{"minWidth":250}"""))}]}]},
             {"type":"column","show":{"minHeight":280},"children":[
              {"type":"spacer","size":16},
              ${box("""
               {"type":"row","verticalAlign":"center","children":[
                {"type":"icon","name":"moon","size":16,"color":"$SUB"},
                {"type":"text","text":"  Slept {health.sleep}","size":15,"color":"$INK","weight":"medium","grow":true,"maxLines":1},
                {"type":"text","text":"Deep {health.sleep.deep}","size":13,"color":"$SUB","maxLines":1,"show":{"minWidth":250}}]},
               {"type":"spacer","size":8},
               {"type":"sleep","height":12}""")}]}]}""", ""","drawn":"activity""""),
        ),
        Triple(
            "Sleep", "Last night's sleep and its stages.",
            card("Sleep", 20, """
            {"type":"column","tap":"health","children":[
             {"type":"row","verticalAlign":"center","grow":true,"show":{"maxHeight":129},"children":[
              {"type":"icon","name":"moon","size":20,"color":"$STRONG","tone":"strong"},
              {"type":"text","text":"  {health.sleep}","size":28,"color":"$INK","weight":"bold","maxLines":1,"grow":true},
              {"type":"text","text":"{health.sleep.vsAvg}","size":15,"color":"$SUB","maxLines":1,"show":{"minWidth":250}}]},
             {"type":"column","grow":true,"show":{"minHeight":130},"children":[
              ${label("moon", "Last night", """{"type":"text","text":"{health.sleep.vsAvg}","size":15,"color":"$SUB","maxLines":1,"show":{"minWidth":250}}""")},
              {"type":"spacer","size":8},
              {"type":"row","grow":true,"children":[
               {"type":"column","grow":true,"children":[
                {"type":"text","text":"{health.sleep}","size":34,"color":"$INK","weight":"bold","maxLines":1},
                {"type":"text","text":"{health.sleep.bed} – {health.sleep.wake}","size":15,"color":"$SUB","maxLines":1},
                {"type":"spacer","grow":true},
                {"type":"sleep","height":12},
                {"type":"spacer","size":8},
                {"type":"row","children":[
                 {"type":"text","text":"Deep {health.sleep.deep}","size":13,"color":"$INK","weight":"medium","grow":true,"maxLines":1},
                 {"type":"spacer","size":8,"show":{"minWidth":250}},
                 {"type":"text","text":"REM {health.sleep.rem}","size":13,"color":"$INK","weight":"medium","maxLines":1,"show":{"minWidth":250}}]}]},
               {"type":"spacer","size":20,"show":{"minWidth":300}},
               {"type":"row","verticalAlign":"bottom","show":{"minWidth":300},"children":[
                ${gapped((7 downTo 1).map { n -> """{"type":"column","align":"center","children":[{"type":"progress","value":"{health.sleep.n$n.pct}","vertical":true,"height":56,"color":"${if (n == 1) POP else STRONG}","trackColor":"$TILE","tone":"${if (n == 1) "pop" else "strong"}"},{"type":"text","text":"{health.sleep.n$n.day}","size":13,"color":"$SUB","maxLines":1}]}""" }, 6)}]}]}]},
             {"type":"column","show":{"minHeight":260},"children":[
              {"type":"spacer","size":16},
              ${stats(stat("{health.hrv}", "HRV"), stat("{health.restingHeart}", "resting"), stat("{health.sleep.avg}", "average", ""","show":{"minWidth":250}"""))}]}]}""", ""","drawn":"sleep""""),
        ),
        Triple(
            "Heart rate", "Your heart rate now and through the day.",
            card("Heart rate", 20, """
            {"type":"column","tap":"health","children":[
             ${label("heart", "Heart rate", """{"type":"text","text":"{health.heartMin}–{health.heartMax}","size":15,"color":"$SUB","maxLines":1,"show":{"minWidth":200}}""")},
             {"type":"spacer","size":4,"show":{"minHeight":130}},
             {"type":"row","verticalAlign":"bottom","children":[
              {"type":"text","text":"{health.heart.last}","size":34,"color":"$INK","weight":"bold","maxLines":1},
              {"type":"text","text":" bpm","size":15,"color":"$SUB","maxLines":1,"grow":true}]},
             {"type":"column","grow":true,"show":{"minHeight":150},"children":[
              {"type":"spacer","size":8},
              {"type":"chart","series":"{health.heart.series}","height":60,"color":"$STRONG","grow":true},
              {"type":"row","children":[
               {"type":"text","text":"{health.heart.start}","size":13,"color":"$SUB","grow":true,"maxLines":1},
               {"type":"text","text":"{health.heart.mid}","size":13,"color":"$SUB","grow":true,"align":"center","maxLines":1,"show":{"minWidth":250}},
               {"type":"text","text":"{health.heart.end}","size":13,"color":"$SUB","maxLines":1}]}]},
             {"type":"column","show":{"minHeight":260},"children":[
              {"type":"spacer","size":16},
              ${stats(stat("{health.restingHeart}", "resting"), stat("{health.hrv}", "HRV"))}]}]}""", ""","drawn":"heartRate""""),
        ),
        Triple(
            "Heart rate (drawn)", "Heart rate, drawn like Claude's widgets.",
            card("Heart rate (drawn)", 20, """
            {"type":"column","tap":"health","children":[
             ${label("heart", "Heart rate", """{"type":"text","text":"{health.heartMin}–{health.heartMax}","size":15,"color":"$SUB","maxLines":1,"show":{"minWidth":200}}""")},
             {"type":"spacer","size":4,"show":{"minHeight":130}},
             {"type":"row","verticalAlign":"bottom","children":[
              {"type":"text","text":"{health.heart.last}","size":34,"color":"$INK","weight":"bold","maxLines":1},
              {"type":"text","text":" bpm","size":15,"color":"$SUB","maxLines":1,"grow":true}]},
             {"type":"column","grow":true,"show":{"minHeight":150},"children":[
              {"type":"spacer","size":8},
              {"type":"chart","series":"{health.heart.series}","height":60,"color":"$STRONG","grow":true},
              {"type":"row","children":[
               {"type":"text","text":"{health.heart.start}","size":13,"color":"$SUB","grow":true,"maxLines":1},
               {"type":"text","text":"{health.heart.mid}","size":13,"color":"$SUB","grow":true,"align":"center","maxLines":1,"show":{"minWidth":250}},
               {"type":"text","text":"{health.heart.end}","size":13,"color":"$SUB","maxLines":1}]}]},
             {"type":"column","show":{"minHeight":260},"children":[
              {"type":"spacer","size":16},
              ${stats(stat("{health.restingHeart}", "resting"), stat("{health.hrv}", "HRV"))}]}]}""", ""","drawn":"heartRate""""),
        ),
        Triple(
            "NOOP recovery", "Charge on a gauge, with effort and HRV.",
            card("NOOP recovery", 20, """
            {"type":"column","tap":"health","children":[
             {"type":"row","verticalAlign":"center","grow":true,"show":{"maxHeight":129},"children":[
              {"type":"ring","value":"{health.charge}","text":"","size":40,"thickness":6,"color":"#FF4CD964","trackColor":"$TILE","levelOf":"{health.charge}",$CHARGE_LEVELS},
              {"type":"spacer","size":12},
              {"type":"column","grow":true,"children":[
               {"type":"text","text":"{health.charge}","size":28,"color":"$INK","weight":"bold","maxLines":1},
               {"type":"text","text":"Charge · {health.charge.label}","size":13,"color":"$SUB","maxLines":1}]}]},
             {"type":"column","grow":true,"show":{"minHeight":130},"children":[
              ${label("bolt", "Charge")},
              {"type":"row","grow":true,"verticalAlign":"center","children":[
               {"type":"column","align":"center","grow":true,"children":[
                {"type":"ring","value":"{health.charge}","text":"{health.charge}","sweep":240,"size":92,"thickness":10,"textSize":28,"color":"#FF4CD964","trackColor":"$TILE","textColor":"$INK","levelOf":"{health.charge}",$CHARGE_LEVELS},
                {"type":"text","text":"{health.charge.label}","size":15,"color":"$INK","weight":"medium","align":"center","maxLines":1}]},
               {"type":"column","grow":true,"show":{"minWidth":250},"children":[
                ${stat("{health.effort}", "effort")},
                {"type":"spacer","size":12},
                ${stat("{health.sleep}", "sleep")}]}]},
              {"type":"text","text":"Effort {health.effort}","size":15,"color":"$SUB","align":"center","maxLines":1,"show":{"minHeight":180,"maxWidth":249}}]},
             {"type":"column","show":{"minHeight":260},"children":[
              {"type":"spacer","size":16},
              ${stats(stat("{health.hrv}", "HRV"), stat("{health.restingHeart}", "resting"), stat("{health.spo2}", "SpO2", ""","show":{"minWidth":250}"""))}]},
             {"type":"column","show":{"minHeight":330},"children":[
              {"type":"spacer","size":12},
              ${stats(stat("{health.respRate}", "breaths/min"), stat("{health.vo2max}", "VO2 max"), stat("{health.sleep.bed}", "to bed", ""","show":{"minWidth":250}"""))}]}]}"""),
        ),
        Triple(
            "NOOP rings", "Charge, Effort and Rest as rings.",
            card("NOOP rings", 16, """
            {"type":"column","tap":"health","children":[
             {"type":"row","grow":true,"verticalAlign":"center","show":{"maxHeight":129},"children":[${noopRings(58, 7, 15, false)}]},
             {"type":"row","grow":true,"verticalAlign":"center","show":{"minHeight":130},"children":[${noopRings(58, 7, 15, true)}]},
             {"type":"column","show":{"minHeight":200},"children":[
              {"type":"spacer","size":12},
              {"type":"text","text":"Slept {health.sleep} · {health.charge.label}","size":15,"color":"$INK","weight":"medium","align":"center","maxLines":1}]}]}"""),
        ),
        Triple(
            "NOOP dashboard", "Rings, sleep, heart, stress, steps, kcal.",
            card("NOOP dashboard", 16, """
            {"type":"column","tap":"health","children":[
             {"type":"column","cycle":4,"align":"center","verticalAlign":"center","grow":true,"show":{"maxWidth":129},"children":[
              ${noopRing(0, 54, 7, 15, true)},${noopRing(1, 54, 7, 15, true)},${noopRing(2, 54, 7, 15, true)},
              ${noopStat("steps", "{health.steps}", "steps")},${noopStat("flame", "{health.kcal}", "kcal")},
              ${noopStat("moon", "{health.sleep}", "slept")},${noopStat("sparkle", "{noop.stress}", "{noop.stress.label}")}]},
             {"type":"column","cycle":4,"align":"center","verticalAlign":"center","grow":true,"show":{"minWidth":130,"maxWidth":249,"maxHeight":129},"children":[
              {"type":"row","align":"center","verticalAlign":"center","children":[${noopRings(32, 5, 11, false)}]},
              ${noopSingle("steps", "{health.steps}", "steps")},${noopSingle("flame", "{health.kcal}", "kcal")},
              ${noopSingle("moon", "{health.sleep}", "slept")},${noopSingle("sparkle", "{noop.stress}", "stress")},
              ${noopSingle("heart", "{health.heart.last}", "bpm")}]},
             {"type":"column","cycle":4,"align":"center","verticalAlign":"center","grow":true,"show":{"minWidth":250,"maxHeight":129},"children":[
              {"type":"row","align":"center","verticalAlign":"center","children":[${noopRings(32, 5, 11, false)}]},
              ${noopPair("steps", "{health.steps}", "steps", "flame", "{health.kcal}", "kcal")},
              ${noopPair("moon", "{health.sleep}", "slept", "sparkle", "{noop.stress}", "stress")},
              ${noopPair("heart", "{health.heart.last}", "bpm", "heart", "{health.restingHeart}", "resting")}]},
             {"type":"column","grow":true,"show":{"minWidth":130,"maxWidth":249,"minHeight":130,"round":false},"children":[
              {"type":"row","verticalAlign":"center","children":[${noopRings(44, 6, 13, true)}]},
              {"type":"spacer","size":12},
              {"type":"text","text":"Slept {health.sleep}","size":15,"color":"$INK","weight":"medium","align":"center","maxLines":1},
              {"type":"text","text":"{health.steps} steps","size":13,"color":"$SUB","align":"center","maxLines":1},
              {"type":"column","grow":true,"show":{"minHeight":250},"children":[
               {"type":"spacer","size":12},
               ${noopHeart(false)}]}]},
             {"type":"column","grow":true,"show":{"minWidth":250,"minHeight":130,"maxHeight":189,"round":false},"children":[
              {"type":"row","grow":true,"verticalAlign":"center","children":[
               {"type":"row","grow":true,"verticalAlign":"center","children":[${noopRings(50, 7, 15, true)}]},
               {"type":"spacer","size":16},
               {"type":"column","grow":true,"children":[
                ${stats(stat("{health.sleep}", "slept"), stat("{noop.stress}", "stress"))},
                {"type":"spacer","size":8},
                ${stats(stat("{health.steps}", "steps"), stat("{health.kcal}", "kcal"))}]}]}]},
             {"type":"column","grow":true,"show":{"minWidth":250,"minHeight":190,"round":false},"children":[
              {"type":"row","verticalAlign":"center","children":[${noopRings(56, 7, 15, true)}]},
              {"type":"spacer","size":16},
              ${stats(stat("{health.sleep}", "slept"), stat("{noop.stress}", "stress"), stat("{health.steps}", "steps"), stat("{health.kcal}", "kcal"))},
              {"type":"spacer","size":16},
              ${noopHeart(true)},
              {"type":"column","show":{"minHeight":300},"children":[
               {"type":"spacer","size":16},
               ${stats(stat("{health.hrv}", "HRV"), stat("{health.restingHeart}", "resting"), stat("{health.sleep.score}", "sleep score"))}]}]},
             {"type":"column","align":"center","verticalAlign":"center","grow":true,"show":{"minWidth":130,"minHeight":130,"round":true},"children":[
              {"type":"column","cycle":4,"align":"center","verticalAlign":"center","children":[
               ${noopRing(0, 76, 9, 20, true)},${noopRing(1, 76, 9, 20, true)},${noopRing(2, 76, 9, 20, true)},
               ${noopStat("steps", "{health.steps}", "steps", 20)},${noopStat("flame", "{health.kcal}", "kcal", 20)},
               ${noopStat("moon", "{health.sleep}", "slept", 20)},${noopStat("sparkle", "{noop.stress}", "{noop.stress.label}", 20)}]},
              {"type":"text","text":"Slept {health.sleep}","size":13,"color":"$SUB","align":"center","maxLines":1,"show":{"minHeight":200}},
              {"type":"text","text":"{health.steps} steps","size":13,"color":"$SUB","align":"center","maxLines":1,"show":{"minHeight":240}}]}]}"""),
        ),
        Triple(
            "Stress", "Today's stress, with the day's curve.",
            card("Stress", 20, """
            {"type":"column","tap":"health","children":[
             ${label("sparkle", "Stress", """{"type":"text","text":"{noop.stress.label}","size":15,"color":"$STRONG","weight":"medium","tone":"strong","maxLines":1}""")},
             {"type":"spacer","size":4,"show":{"minHeight":130}},
             {"type":"text","text":"{noop.stress}","size":34,"color":"$INK","weight":"bold","maxLines":1},
             {"type":"progress","value":"{noop.stress.pct}","color":"$STRONG","trackColor":"$TILE","height":6,"tone":"strong","show":{"maxHeight":149}},
             {"type":"column","grow":true,"show":{"minHeight":150},"children":[
              {"type":"spacer","size":8},
              {"type":"chart","series":"{noop.stress.series}","height":56,"min":0,"max":300,"color":"$STRONG","grow":true},
              {"type":"row","children":[
               {"type":"text","text":"{noop.stress.start}","size":13,"color":"$SUB","grow":true,"maxLines":1},
               {"type":"text","text":"{noop.stress.end}","size":13,"color":"$SUB","maxLines":1}]}]},
             {"type":"column","show":{"minHeight":250},"children":[
              {"type":"spacer","size":16},
              ${stats(stat("{noop.stress.peak}", "peak"), stat("{noop.stress.avg}", "average"))}]}]}""", ""","drawn":"stress""""),
        ),
        Triple(
            "Coach brief", "not-NOOP's daily Coach brief to read.",
            card("Coach brief", 20, """
            {"type":"column","tap":"health","children":[
             ${label("sparkle", "{noop.coach.title}", """{"type":"text","text":"{noop.coach.time}","size":15,"color":"$SUB","maxLines":1,"show":{"minWidth":250}}""")},
             {"type":"spacer","size":8},
             {"type":"text","text":"{noop.coach.1}","size":15,"color":"$INK","maxLines":1,"show":{"maxHeight":129}},
             {"type":"column","grow":true,"scroll":true,"show":{"minHeight":130},"children":[
              ${(1..12).joinToString(",") { n -> """{"type":"column","show":{"ifSet":"{noop.coach.$n}"},"children":[${if (n > 1) """{"type":"spacer","size":12},""" else ""}{"type":"text","text":"{noop.coach.$n}","size":15,"color":"$INK","maxLines":6}]}""" }}]},
             {"type":"text","text":"Turn on the brief in not-NOOP","size":15,"color":"$SUB","maxLines":2,"show":{"ifEmpty":"{noop.coach}"}}]}"""),
        ),

        // Music
        Triple(
            "Now playing", "What's playing, with art and controls.",
            card("Now playing", 20, """
            {"type":"column","tap":"music","children":[
             {"type":"row","verticalAlign":"center","grow":true,"show":{"maxHeight":129,"minWidth":230},"children":[
              {"type":"art","size":44,"cornerRadius":12},
              {"type":"spacer","size":12},
              {"type":"column","grow":true,"children":[
               {"type":"text","text":"{music.title}","size":15,"color":"$INK","weight":"bold","maxLines":1},
               {"type":"text","text":"{music.artist}","size":13,"color":"$SUB","maxLines":1}]},
              ${musicButtons(small = false)}]},
             {"type":"column","grow":true,"align":"center","verticalAlign":"center","show":{"maxHeight":129,"maxWidth":229},"children":[
              {"type":"text","text":"{music.title}","size":15,"color":"$INK","weight":"bold","align":"center","maxLines":1},
              {"type":"text","text":"{music.artist}","size":13,"color":"$SUB","align":"center","maxLines":1,"show":{"minHeight":80}},
              {"type":"spacer","size":6},
              {"type":"row","align":"center","verticalAlign":"center","show":{"minWidth":120},"children":[${musicButtons(small = true)}]},
              {"type":"row","align":"center","verticalAlign":"center","show":{"maxWidth":119,"round":false},"children":[${musicButtons(small = true, tiny = true)}]},
              {"type":"row","align":"center","verticalAlign":"center","show":{"maxWidth":119,"round":true},"children":[${musicButtons(small = true, tiny = true, noRestart = true)}]}]},
             {"type":"column","grow":true,"show":{"minHeight":130},"children":[
              {"type":"art","size":120,"cornerRadius":16,"show":{"minHeight":300,"maxWidth":299}},
              {"type":"spacer","size":12,"show":{"minHeight":300,"maxWidth":299}},
              {"type":"row","verticalAlign":"center","grow":true,"children":[
               {"type":"art","size":64,"cornerRadius":16,"show":{"maxHeight":299}},
               {"type":"art","size":64,"cornerRadius":16,"show":{"minHeight":300,"minWidth":300}},
               {"type":"spacer","size":12},
               {"type":"column","grow":true,"children":[
                {"type":"text","text":"{music.title}","size":17,"color":"$INK","weight":"bold","maxLines":1},
                {"type":"text","text":"{music.artist}","size":15,"color":"$SUB","maxLines":1},
                {"type":"text","text":"{music.album}","size":13,"color":"$SUB","maxLines":1,"show":{"minHeight":200}}]}]},
              {"type":"spacer","size":8},
              {"type":"progress","value":"{music.progress}","color":"$STRONG","trackColor":"$TILE","height":6,"tone":"strong","show":{"ifSet":"{music.length}"}},
              {"type":"row","show":{"ifSet":"{music.length}","minHeight":170},"children":[
               {"type":"timer","of":"music","size":13,"color":"$SUB"},
               {"type":"spacer","grow":true},
               {"type":"text","text":"{music.length}","size":13,"color":"$SUB","maxLines":1}]},
              {"type":"spacer","size":8},
              {"type":"row","align":"center","verticalAlign":"center","show":{"maxWidth":229},"children":[${musicButtons(small = false)}]},
              {"type":"row","align":"center","verticalAlign":"center","show":{"minWidth":230},"children":[
               {"type":"row","padding":8,"tap":"music:prev","children":[{"type":"icon","name":"previous","size":22,"color":"$INK"}]},
               {"type":"spacer","size":16},
               {"type":"row","tone":"pop","cornerRadius":22,"padding":11,"tap":"music:toggle","children":[{"type":"icon","name":"play","live":"{music.playIcon}","size":24,"color":"$ON_POP"}]},
               {"type":"spacer","size":16},
               {"type":"row","padding":8,"tap":"music:next","children":[{"type":"icon","name":"next","size":22,"color":"$INK"}]}]}]}]}"""),
        ),
        Triple(
            "Music mini", "A small player. Try the Pill shape.",
            card("Music mini", 16, """
            {"type":"column","verticalAlign":"center","tap":"music","children":[
             ${nowPlaying(titleSize = 15, artistSize = 13, art = 44, wideFrom = 240)},
             {"type":"column","show":{"minHeight":150},"children":[
              {"type":"spacer","size":12},
              {"type":"progress","value":"{music.progress}","color":"$STRONG","trackColor":"$TILE","height":6,"tone":"strong","show":{"ifSet":"{music.length}"}},
              {"type":"row","show":{"ifSet":"{music.length}","minHeight":190},"children":[
               {"type":"timer","of":"music","size":13,"color":"$SUB"},
               {"type":"spacer","grow":true},
               {"type":"text","text":"{music.length}","size":13,"color":"$SUB","maxLines":1}]}]}]}"""),
        ),

        // Money, news & travel
        Triple(
            "Crypto ticker", "Bitcoin's price and its change today.",
            card("Crypto ticker", 20, """
            {"type":"column","tap":"crypto","children":[
             ${label("coin", "Bitcoin", """{"type":"text","text":"{crypto.BTC.change}","size":15,"color":"$SUB","weight":"medium","trendOf":"{crypto.BTC.change}","maxLines":1}""")},
             {"type":"spacer","size":4,"show":{"minHeight":130}},
             {"type":"text","text":"{crypto.BTC.price}","size":34,"color":"$INK","weight":"bold","maxLines":1},
             {"type":"column","show":{"minHeight":180},"children":[
              {"type":"spacer","size":4},
              ${coin("ETH", 0)},${coin("SOL", 230)},${coin("XRP", 280)}]}]}"""),
        ),
        Triple(
            "Commute", "Your drive time with traffic and delay.",
            card("Commute", 20, """
            {"type":"column","tap":"commute","children":[
             ${label("car", "To {traffic.to}", """{"type":"text","text":"{traffic.distance}","size":15,"color":"$SUB","maxLines":1,"show":{"minWidth":250}}""")},
             {"type":"spacer","size":4,"show":{"minHeight":130}},
             {"type":"row","verticalAlign":"bottom","children":[
              {"type":"text","text":"{traffic.commute}","size":34,"color":"$INK","weight":"bold","maxLines":1},
              {"type":"spacer","size":8},
              {"type":"text","text":"{traffic.delay}","size":15,"color":"$STRONG","weight":"medium","tone":"strong","maxLines":1,"show":{"minWidth":200,"ifSet":"{traffic.delay}"}}]},
             {"type":"text","text":"{traffic.delay}","size":15,"color":"$STRONG","weight":"medium","tone":"strong","maxLines":1,"show":{"maxWidth":199,"minHeight":130,"ifSet":"{traffic.delay}"}},
             {"type":"column","show":{"minHeight":150},"children":[${eventRow(1)}]},
             {"type":"column","show":{"minHeight":250},"children":[
              ${line("weather", "{weather.temp} · {weather.condition}", "")},
              {"type":"spacer","size":16},
              ${hours()}]}]}"""),
        ),
        Triple(
            "Local news", "Top headlines for your town.",
            card("Local news", 20, """
            {"type":"column","tap":"news","children":[
             ${label("news", "Local news")},
             {"type":"spacer","size":12,"show":{"minHeight":100}},
             {"type":"spacer","size":4,"show":{"maxHeight":99}},
             {"type":"text","text":"No headlines yet","size":15,"color":"$SUB","show":{"ifEmpty":"{news.1}"}},
             {"type":"row","verticalAlign":"top","children":[
              {"type":"column","grow":true,"show":{"ifSet":"{news.1}"},"children":[
               {"type":"text","text":"{news.1}","size":17,"color":"$INK","weight":"bold","maxLines":3,"show":{"minHeight":120}},
               {"type":"text","text":"{news.1}","size":15,"color":"$INK","weight":"bold","maxLines":1,"show":{"maxHeight":119}},
               {"type":"spacer","size":4},
               {"type":"text","text":"{news.1.source}","size":13,"color":"$STRONG","weight":"medium","maxLines":1,"show":{"minHeight":120}}]},
              {"type":"spacer","size":20,"show":{"minWidth":250,"maxHeight":279}},
              {"type":"column","grow":true,"show":{"minWidth":250,"maxHeight":279},"children":[${newsRow(2, first = true)}]}]},
             {"type":"column","show":{"minHeight":280},"children":[${listOf(2 to 280, 3 to 280, 4 to 340, 5 to 400).joinToString(",") { (n, h) -> """{"type":"column","show":{"minHeight":$h},"children":[${newsRow(n)}]}""" }}]}]}"""),
        ),
        Triple(
            "Nearby events", "Concerts, games and shows near you.",
            card("Nearby events", 20, """
            {"type":"column","tap":"events","children":[
             ${label("ticket", "Near you")},
             {"type":"spacer","size":12},
             {"type":"text","text":"Nothing nearby yet","size":15,"color":"$SUB","show":{"ifEmpty":"{events.1}"}},
             {"type":"column","show":{"ifSet":"{events.1}"},"children":[
              {"type":"text","text":"{events.1}","size":20,"color":"$INK","weight":"bold","maxLines":2},
              {"type":"spacer","size":4},
              {"type":"text","text":"{events.1.when}","size":15,"color":"$STRONG","weight":"medium","tone":"strong","maxLines":1},
              {"type":"text","text":"{events.1.venue}","size":15,"color":"$SUB","maxLines":1,"show":{"minHeight":180}}]},
             {"type":"column","show":{"minHeight":230},"children":[${event(2, 0)},${event(3, 280)},${event(4, 340)}]}]}"""),
        ),
        Triple(
            "Nearby traffic", "A live traffic map around your home.",
            card("Nearby traffic", 10, """
            {"type":"column","tap":"commute","children":[
             {"type":"column","grow":true,"align":"center","verticalAlign":"center","show":{"ifEmpty":"{map.traffic}"},"children":[
              {"type":"icon","name":"car","size":28,"color":"$SUB"},
              {"type":"spacer","size":8},
              {"type":"text","text":"Add a TomTom key and your home in Data sources","size":13,"color":"$SUB","align":"center","maxLines":3}]},
             {"type":"column","grow":true,"show":{"ifSet":"{map.traffic}","family":["card","arch"]},"children":[
              {"type":"row","children":[${trafficChip(15)},{"type":"spacer","grow":true}]},
              {"type":"spacer","grow":true},
              {"type":"row","verticalAlign":"center","background":"$SOFT","cornerRadius":16,"padding":10,"show":{"size":["large","tall"],"ifSet":"{traffic.to}"},"children":[
               {"type":"icon","name":"pin","size":16,"color":"$STRONG"},
               {"type":"text","text":" {traffic.to}","size":15,"color":"$INK","weight":"medium","maxLines":1,"grow":true},
               {"type":"text","text":"{traffic.distance}","size":13,"color":"$SUB","maxLines":1}]}]},
             {"type":"column","grow":true,"align":"center","verticalAlign":"bottom","show":{"ifSet":"{map.traffic}","family":["round"]},"children":[
              ${trafficChip(15, ""","size":["large"]""")}]},
             {"type":"row","grow":true,"verticalAlign":"center","show":{"ifSet":"{map.traffic}","family":["pill"]},"children":[
              {"type":"spacer","grow":true},${trafficChip(13)}]}]}""", ""","backdrop":"map""""),
        ),

        // Battery
        Triple(
            "Device batteries", "Your phone, strap and Bluetooth devices.",
            card("Device batteries", 16, """
            {"type":"column","verticalAlign":"center","tap":"battery","children":[
             {"type":"row","verticalAlign":"center","show":{"maxHeight":129},"children":[
              {"type":"icon","name":"phone","live":"{devices.1.icon}","size":18,"color":"$SUB"},
              {"type":"text","text":" {devices.1.pct}","size":20,"color":"$INK","weight":"bold","maxLines":1,"grow":true},
              {"type":"icon","name":"bluetooth","live":"{devices.2.icon}","size":18,"color":"$SUB","show":{"ifSet":"{devices.2.name}"}},
              {"type":"text","text":" {devices.2.pct}","size":20,"color":"$INK","weight":"bold","maxLines":1,"grow":true,"show":{"ifSet":"{devices.2.name}"}},
              {"type":"icon","name":"bluetooth","live":"{devices.3.icon}","size":18,"color":"$SUB","show":{"minWidth":300,"ifSet":"{devices.3.name}"}},
              {"type":"text","text":" {devices.3.pct}","size":20,"color":"$INK","weight":"bold","maxLines":1,"grow":true,"show":{"minWidth":300,"ifSet":"{devices.3.name}"}}]},
             {"type":"column","show":{"minHeight":130},"children":[
              ${deviceBar(1, "")},
              ${deviceBar(2, "")},
              ${deviceBar(3, "")},
              ${deviceBar(4, "\"minHeight\":200,")},
              ${deviceBar(5, "\"minHeight\":250,")},
              ${deviceBar(6, "\"minHeight\":300,")}]}]}"""),
        ),
        Triple(
            "Battery", "Your battery big, and time left when tall.",
            card("Battery", 20, """
            {"type":"column","tap":"battery","children":[
             ${label("battery", "Battery", """{"type":"text","text":"{battery.temp}","size":15,"color":"$SUB","maxLines":1,"show":{"minWidth":250,"ifSet":"{battery.temp}"}}""")},
             {"type":"spacer","grow":true},
             {"type":"row","verticalAlign":"center","children":[
              {"type":"text","text":"{battery}%","size":34,"color":"$INK","weight":"bold","maxLines":1,"show":{"maxHeight":279}},
              {"type":"text","text":"{battery}%","size":48,"color":"$INK","weight":"bold","maxLines":1,"show":{"minHeight":280}},
              {"type":"spacer","size":6},
              {"type":"icon","name":"bolt","size":22,"color":"$STRONG","tone":"strong","show":{"ifSet":"{charging}"}}]},
             {"type":"text","text":"{battery.left}","size":15,"color":"$SUB","maxLines":1,"show":{"minHeight":150,"ifSet":"{battery.left}"}},
             {"type":"spacer","size":12},
             {"type":"progress","value":"{battery}","color":"$STRONG","trackColor":"$TILE","height":10,"tone":"strong"},
             {"type":"column","show":{"minHeight":280},"children":[
              {"type":"spacer","size":24},
              ${meter("Memory", "{phone.ram}", "{phone.ramPct}")},
              {"type":"spacer","size":16},
              ${meter("Storage", "{phone.storage}", "{phone.storagePct}")}]}]}"""),
        ),
        Triple(
            "Battery fill", "The widget fills up with your charge.",
            """{"name":"Battery fill","background":"$TILE","cornerRadius":28,"padding":20,
            "fill":{"value":"{battery}","color":"$STRONG","levels":[{"from":0,"color":"#FFFF5C5C"},{"from":16,"color":"#FFFFB74D"}],"levelsUpTo":30},"root":
            {"type":"column","tap":"battery","children":[
             {"type":"row","verticalAlign":"center","show":{"minHeight":130},"children":[
              {"type":"icon","name":"battery","size":16,"color":"$INK"},
              {"type":"text","text":"  Battery","size":15,"color":"$INK","weight":"medium","grow":true,"maxLines":1},
              {"type":"text","text":"{battery.left}","size":15,"color":"$INK","maxLines":1,"show":{"minWidth":250}}]},
             {"type":"spacer","grow":true},
             {"type":"row","verticalAlign":"center","children":[
              {"type":"text","text":"{battery}%","size":34,"color":"$INK","weight":"bold","maxLines":1,"show":{"maxHeight":279}},
              {"type":"text","text":"{battery}%","size":48,"color":"$INK","weight":"bold","maxLines":1,"show":{"minHeight":280}},
              {"type":"spacer","size":6},
              {"type":"icon","name":"bolt","size":22,"color":"$INK","show":{"ifSet":"{charging}"}}]},
             {"type":"text","text":"{battery.left}","size":15,"color":"$INK","maxLines":1,"show":{"minHeight":130,"maxWidth":249}},
             {"type":"column","show":{"minHeight":250},"children":[
              {"type":"spacer","size":16},
              {"type":"row","children":[{"type":"text","text":"Memory","size":15,"color":"$INK","weight":"medium","grow":true,"maxLines":1},{"type":"text","text":"{phone.ramPct}%","size":15,"color":"$INK","maxLines":1}]},
              {"type":"spacer","size":6},
              {"type":"row","children":[{"type":"text","text":"Storage","size":15,"color":"$INK","weight":"medium","grow":true,"maxLines":1},{"type":"text","text":"{phone.storagePct}%","size":15,"color":"$INK","maxLines":1}]},
              {"type":"text","text":"Drain {battery.drain} · {battery.temp}","size":13,"color":"$INK","maxLines":1,"show":{"minHeight":300}}]}]}}""",
        ),
        Triple(
            "Device batteries (circles)", "Your devices' batteries as rings.",
            card("Device batteries (circles)", 16, """
            {"type":"column","verticalAlign":"center","tap":"battery","children":[
             {"type":"row","verticalAlign":"top","grow":true,"children":[
              ${gapped(listOf(deviceRing(1), deviceRing(2), deviceRing(3, "\"minWidth\":300,"), deviceRing(4, "\"minWidth\":300,")), 8)}]},
             {"type":"column","show":{"maxWidth":299,"minHeight":130},"children":[
              {"type":"spacer","size":12},
              {"type":"row","verticalAlign":"top","children":[${gapped(listOf(deviceRing(3), deviceRing(4)), 8)}]}]},
             {"type":"column","show":{"minWidth":300,"minHeight":250},"children":[
              {"type":"spacer","size":12},
              {"type":"row","verticalAlign":"top","children":[${gapped(listOf(deviceRing(5), deviceRing(6), deviceRing(7), deviceRing(8)), 8)}]}]}]}"""),
        ),

        Triple(
            "Phone health", "Memory, storage and heat, as bars.",
            card("Phone health", 16, """
            {"type":"column","verticalAlign":"center","tap":"battery","children":[
             {"type":"row","verticalAlign":"center","show":{"maxHeight":129},"children":[
              ${phoneStat("memory", "{phone.ramPct}%")},
              ${phoneStat("storage", "{phone.storagePct}%")},
              ${phoneStat("thermometer", "{battery.temp}", "\"minWidth\":250")}]},
             {"type":"column","show":{"minHeight":130},"children":[
              {"type":"column","show":{"minHeight":250},"children":[
               ${label("phone", "Phone", """{"type":"text","text":"{battery.tempState}","size":15,"color":"$SUB","maxLines":1}""")},
               {"type":"spacer","size":12}]},
              ${phoneBar("memory", "{phone.ramPct}", "{phone.ramPct}%", FULLER_WORSE)},
              ${phoneBar("storage", "{phone.storagePct}", "{phone.storageFree}", FULLER_WORSE)},
              ${phoneBar("thermometer", "{battery.tempPct}", "{battery.temp}", """"levels":[{"from":0,"color":"#FF4CD964"},{"from":60,"color":"#FFFFB74D"},{"from":77,"color":"#FFFF5C5C"}]""")},
              ${phoneBar("battery", "{battery}", "{battery}%", DEVICE_LEVELS, "\"minHeight\":200")}]}]}"""),
        ),

        // Notifications
        Triple(
            "Missed notifications", "Texts you missed, or a smile if none.",
            card("Missed notifications", 20, """
            {"type":"column","tap":"{notify.1.open}","children":[
             {"type":"column","grow":true,"show":{"ifEmpty":"{notify.count}"},"children":[
              {"type":"row","verticalAlign":"center","grow":true,"show":{"maxHeight":129},"children":[
               {"type":"icon","name":"smile","size":30,"color":"$STRONG","tone":"strong"},
               {"type":"spacer","size":12},
               {"type":"text","text":"{notify.phrase}","size":17,"color":"$INK","weight":"bold","grow":true,"maxLines":1}]},
              {"type":"column","grow":true,"show":{"minHeight":130},"children":[
               ${label("bell", "Notifications")},
               {"type":"spacer","grow":true},
               {"type":"row","children":[
                {"type":"spacer","grow":true},
                {"type":"icon","name":"smile","size":64,"color":"$STRONG","tone":"strong","show":{"minHeight":170}},
                {"type":"icon","name":"smile","size":44,"color":"$STRONG","tone":"strong","show":{"maxHeight":169}},
                {"type":"spacer","grow":true}]},
               {"type":"spacer","grow":true},
               {"type":"row","children":[
                {"type":"spacer","grow":true},
                {"type":"text","text":"{notify.empty}","size":15,"color":"$INK","weight":"medium","maxLines":1},
                {"type":"spacer","grow":true}]}]}]},
             {"type":"column","grow":true,"show":{"ifSet":"{notify.count}"},"children":[
              {"type":"row","verticalAlign":"center","grow":true,"show":{"maxHeight":129},"children":[
               {"type":"appicon","packageName":"{notify.1.package}","size":28},
               {"type":"spacer","size":10},
               {"type":"column","grow":true,"children":[
                {"type":"text","text":"{notify.1.who}","size":15,"color":"$INK","weight":"medium","maxLines":1},
                {"type":"text","text":"{notify.1.text}","size":13,"color":"$SUB","maxLines":1}]},
               {"type":"spacer","size":8},
               ${countChip("{notify.count}")}]},
              {"type":"column","show":{"minHeight":130,"maxWidth":249},"children":[
               ${label("bell", "Missed")},
               {"type":"text","text":"{notify.new}","size":34,"color":"$INK","weight":"bold","maxLines":1},
               ${notifyRow(1, false)},
               ${notifyRow(2, false, "\"minHeight\":200,")},
               ${notifyRow(3, false, "\"minHeight\":280,")},
               ${notifyRow(4, false, "\"minHeight\":330,")},
               ${notifyRow(5, false, "\"minHeight\":380,")}]},
              {"type":"column","show":{"minHeight":130,"minWidth":250},"children":[
               ${label("bell", "Missed", """{"type":"text","text":"{notify.new}","size":15,"color":"$SUB","maxLines":1}""")},
               ${notifyRow(1, true)},
               ${notifyRow(2, true, "\"minHeight\":160,")},
               ${notifyRow(3, true, "\"minHeight\":210,")},
               ${notifyRow(4, true, "\"minHeight\":260,")},
               ${notifyRow(5, true, "\"minHeight\":310,")},
               ${notifyRow(6, true, "\"minHeight\":360,")}]}]}]}"""),
        ),

        // Side Quest
        Triple(
            "Side Quest day", "Today's torches, your hero and steps.",
            """{"name":"Side Quest day","background":"$STRONG","cornerRadius":28,"padding":20,"root":
            {"type":"column","children":[
             {"type":"row","verticalAlign":"center","show":{"maxHeight":129},"children":[
              {"type":"icon","name":"flame","size":22,"color":"$POP"},
              {"type":"text","text":" {mq.torches}","size":28,"color":"$LIGHT","weight":"bold","maxLines":1,"grow":true},
              {"type":"text","text":"{mq.steps}","size":15,"color":"$LSUB","maxLines":1}]},
             {"type":"column","grow":true,"show":{"minHeight":130},"children":[
              {"type":"row","verticalAlign":"center","children":[
               {"type":"icon","name":"flame","size":16,"color":"$LSUB"},
               {"type":"text","text":"  {mq.hero}","size":15,"color":"$LSUB","weight":"medium","grow":true,"maxLines":1},
               {"type":"text","text":"{mq.level}","size":15,"color":"$LIGHT","weight":"medium","maxLines":1}]},
              {"type":"spacer","grow":true},
              {"type":"row","verticalAlign":"bottom","children":[
               {"type":"text","text":"{mq.torches}","size":48,"color":"$LIGHT","weight":"bold","maxLines":1},
               {"type":"text","text":" torches","size":15,"color":"$LSUB","maxLines":1}]},
              {"type":"text","text":"{mq.steps} · eggs {mq.eggs}","size":15,"color":"$LSUB","maxLines":1},
              {"type":"text","text":"Slept {mq.sleep}","size":15,"color":"$LSUB","maxLines":1,"show":{"minHeight":190}}]},
             {"type":"column","show":{"minHeight":260},"children":[
              {"type":"spacer","size":8},
              ${listOf(1 to 0, 2 to 0, 3 to 330).joinToString(",") { (n, h) -> """
              {"type":"column","show":{"minHeight":$h,"ifSet":"{mq.quest.$n}"},"children":[
               {"type":"spacer","size":10},
               {"type":"row","verticalAlign":"center","children":[
                {"type":"row","cornerRadius":14,"padding":3,"tap":"{mq.quest.$n.done}","children":[{"type":"icon","name":"check","size":18,"color":"$POP"}]},
                {"type":"spacer","size":8},
                {"type":"text","text":"{mq.quest.$n}","size":15,"color":"$LIGHT","weight":"medium","grow":true,"maxLines":1}]}]}""" }}]}]}}""",
        ),
        Triple(
            "Side Quest eggs", "Your next egg as it gets ready to hatch.",
            card("Side Quest eggs", 20, """
            {"type":"column","children":[
             {"type":"row","verticalAlign":"center","show":{"maxHeight":129},"children":[
              {"type":"ring","value":"{mq.egg.1.progress}","text":"","size":36,"thickness":5,"color":"$POP","trackColor":"$TILE"},
              {"type":"spacer","size":12},
              {"type":"column","grow":true,"children":[
               {"type":"text","text":"{mq.egg.1}","size":15,"color":"$INK","weight":"bold","maxLines":1},
               {"type":"text","text":"{mq.egg.1.left}","size":13,"color":"$SUB","maxLines":1}]},
              ${pillButton("Hatch", "{mq.egg.1.hatch}")}]},
             {"type":"column","grow":true,"show":{"minHeight":130},"children":[
              ${label("egg", "Eggs", """{"type":"text","text":"{mq.eggs}","size":15,"color":"$SUB","maxLines":1}""")},
              {"type":"row","grow":true,"verticalAlign":"center","children":[
               {"type":"column","align":"center","verticalAlign":"center","grow":true,"children":[
                {"type":"ring","value":"{mq.egg.1.progress}","text":"","size":80,"thickness":8,"color":"$POP","trackColor":"$TILE"},
                {"type":"spacer","size":8},
                {"type":"text","text":"{mq.egg.1.left}","size":15,"color":"$INK","weight":"medium","align":"center","maxLines":1},
                {"type":"spacer","size":4},
                ${pillButton("Hatch", "{mq.egg.1.hatch}")}]},
               {"type":"spacer","size":20,"show":{"minWidth":250}},
               {"type":"column","grow":true,"show":{"minWidth":250},"children":[${egg(2, 0)},${egg(3, 200)}]}]},
              {"type":"column","show":{"minHeight":260,"maxWidth":249},"children":[${egg(2, 0)},${egg(3, 340)}]},
              {"type":"column","show":{"minHeight":300,"minWidth":250},"children":[${egg(4, 0)}]},
              {"type":"text","text":"{mq.eggs.ready}","size":13,"color":"$SUB","align":"center","maxLines":1,"show":{"minHeight":200,"ifSet":"{mq.eggs.ready}"}}]}]}"""),
        ),
        Triple(
            "Side Quest adventures", "Monsters out on trips and when back.",
            card("Side Quest adventures", 20, """
            {"type":"column","children":[
             ${label("paw", "Adventures", """{"type":"text","text":"{mq.adventures}","size":15,"color":"$SUB","maxLines":1}""")},
             ${adventure(1, 0).replaceFirst("""{"type":"spacer","size":12},""", """{"type":"spacer","size":8},""")},
             ${adventure(2, 200)},
             ${adventure(3, 280)},
             {"type":"column","show":{"minHeight":360},"children":[${quest(1, 0)}]}]}"""),
        ),
        Triple(
            "Side Quest quests", "Your next quests. Tap one to finish it.",
            card("Side Quest quests", 20, """
            {"type":"column","children":[
             ${label("check", "Quests", """{"type":"text","text":"{mq.quests}","size":15,"color":"$SUB","maxLines":1}""").replace("{\"type\":\"row\",\"verticalAlign\":\"center\",\"children\":[", "{\"type\":\"row\",\"verticalAlign\":\"center\",\"show\":{\"minHeight\":130},\"children\":[")},
             ${quest(1, 0)},${quest(2, 130)},${quest(3, 200)},${quest(4, 260)},${quest(5, 320)},
             {"type":"text","text":"All done for now","size":15,"color":"$SUB","show":{"ifEmpty":"{mq.quest.1}"}}]}"""),
        ),
        Triple(
            "Side Quest progress", "Steps to your next torch and the bounty.",
            card("Side Quest progress", 20, """
            {"type":"column","children":[
             ${label("flame", "Next torch", """{"type":"text","text":"{mq.torches}","size":15,"color":"$SUB","maxLines":1,"show":{"minWidth":200}}""")},
             {"type":"spacer","size":8},
             {"type":"text","text":"{mq.torch.next}","size":17,"color":"$INK","weight":"bold","maxLines":2},
             {"type":"spacer","size":8},
             {"type":"progress","value":"{mq.torch.pct}","color":"$POP","trackColor":"$TILE","height":10,"tone":"pop"},
             {"type":"column","show":{"minHeight":170},"children":[
              {"type":"spacer","size":16},
              {"type":"row","verticalAlign":"center","children":[
               {"type":"text","text":"Bounty","size":15,"color":"$SUB","weight":"medium","grow":true},
               {"type":"text","text":"{mq.bounty.ready}","size":15,"color":"$STRONG","weight":"medium","tone":"strong","maxLines":1,"show":{"ifSet":"{mq.bounty.ready}"}}]},
              ${bounty(1, 0)},${bounty(2, 230)},${bounty(3, 280)}]},
             {"type":"column","show":{"minHeight":330,"ifSet":"{mq.focus}"},"children":[
              {"type":"spacer","size":16},
              ${box("""
               {"type":"text","text":"{mq.focus}","size":15,"color":"$INK","weight":"medium","maxLines":1},
               {"type":"spacer","size":6},
               {"type":"progress","value":"{mq.focus.pct}","color":"$STRONG","trackColor":"$SOFT","height":6,"tone":"strong"}""")}]}]}"""),
        ),
        Triple(
            "Side Quest party", "Your party's levels and health.",
            card("Side Quest party", 20, """
            {"type":"column","children":[
             ${label("paw", "Party").replace("{\"type\":\"row\",\"verticalAlign\":\"center\",\"children\":[", "{\"type\":\"row\",\"verticalAlign\":\"center\",\"show\":{\"minHeight\":130},\"children\":[")},
             {"type":"spacer","size":12,"show":{"minHeight":130}},
             {"type":"row","children":[${gapped(listOf(member(1, 0), member(2, 0), "{\"type\":\"column\",\"grow\":true,\"show\":{\"minWidth\":250},\"children\":[${member(3, 0)}]}"), 16)}]},
             {"type":"column","show":{"minHeight":200},"children":[
              {"type":"spacer","size":16},
              {"type":"row","children":[${gapped(listOf("{\"type\":\"column\",\"grow\":true,\"show\":{\"maxWidth\":249},\"children\":[${member(3, 0)}]}", member(4, 0), "{\"type\":\"column\",\"grow\":true,\"show\":{\"minWidth\":250},\"children\":[${member(5, 0)}]}"), 16)}]}]},
             {"type":"column","show":{"minHeight":300},"children":[{"type":"spacer","size":8},${quest(1, 0)},${quest(2, 360)}]}]}"""),
        ),
    )
}
