package com.sidequest.widgetmaker.spec

import java.time.LocalDateTime

/**
 * A quote from Reformed theologians and confessions, a new one each hour ({quote} and {quote.author}): things to
 * turn over during the day, and to talk about. Shuffled, so neighbours in the list don't follow each other.
 */
object Quotes {
    val ALL = listOf(
        "Man's chief end is to glorify God, and to enjoy him forever." to "Westminster Shorter Catechism",
        "I am not my own, but belong to my faithful Savior Jesus Christ." to "Heidelberg Catechism",
        "Without knowledge of self there is no knowledge of God." to "John Calvin",
        "The human mind is a perpetual forge of idols." to "John Calvin",
        "We are not our own; we are God's." to "John Calvin",
        "Prayer is the chief exercise of faith." to "John Calvin",
        "At once righteous and a sinner." to "Martin Luther",
        "Peace if possible, truth at all costs." to "Martin Luther",
        "Faith is a living, daring confidence in God's grace." to "Martin Luther",
        "Be killing sin or it will be killing you." to "John Owen",
        "There is no death of sin without the death of Christ." to "John Owen",
        "There is more mercy in Christ than sin in us." to "Richard Sibbes",
        "Till sin be bitter, Christ will not be sweet." to "Thomas Watson",
        "Satan promises the best, but pays with the worst." to "Thomas Brooks",
        "Praise God for the hammer, the file, and the furnace." to "Samuel Rutherford",
        "In prayer it is better to have a heart without words than words without a heart." to "John Bunyan",
        "One leak will sink a ship, and one sin will destroy a sinner." to "John Bunyan",
        "Grace is but glory begun, and glory is but grace perfected." to "Jonathan Edwards",
        "Resolved, never to do anything I should be afraid to do if it were the last hour of my life." to "Jonathan Edwards",
        "For every look at yourself, take ten looks at Christ." to "Robert Murray M'Cheyne",
        "What a man is alone on his knees before God, that he is, and nothing more." to "Robert Murray M'Cheyne",
        "I have a great need for Christ; I have a great Christ for my need." to "Charles Spurgeon",
        "God is too good to be unkind and too wise to be mistaken." to "Charles Spurgeon",
        "I have learned to kiss the wave that throws me against the Rock of Ages." to "Charles Spurgeon",
        "Grace does not abolish nature, but restores it." to "Herman Bavinck",
        "God is most glorified in us when we are most satisfied in him." to "John Piper",
        "Missions exists because worship doesn't." to "John Piper",
        "Coram Deo: all of life is lived before the face of God." to "R.C. Sproul",
        "We are more sinful than we ever dared believe, yet more loved than we ever dared hope." to "Tim Keller",
        "Religion says I obey, therefore I'm accepted. The gospel says I'm accepted, therefore I obey." to "Tim Keller",
    )

    /** A step through the list that visits every quote once before repeating, far from the last one. */
    private val STRIDE: Int = (ALL.size * 5 / 13 downTo 2).first { gcd(it, ALL.size) == 1 }

    private tailrec fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)

    /** The quote for the hour that [time] is in: the same all hour, a new one on the hour. */
    fun of(time: LocalDateTime): Pair<String, String> {
        val hour = time.toLocalDate().toEpochDay() * 24 + time.hour
        return ALL[Math.floorMod(hour * STRIDE, ALL.size.toLong()).toInt()]
    }
}
