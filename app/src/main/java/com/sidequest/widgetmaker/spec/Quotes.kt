package com.sidequest.widgetmaker.spec

import java.time.LocalDate

/** A short saying for each day ({quote} and {quote.author}), the same all day, a new one at midnight. */
object Quotes {
    /** Short enough for a lock screen line; old enough to be anyone's. */
    val ALL = listOf(
        "Well begun is half done" to "Aristotle",
        "Know thyself" to "Socrates",
        "This too shall pass" to "Proverb",
        "Fortune favors the bold" to "Virgil",
        "Make haste slowly" to "Augustus",
        "Seize the day" to "Horace",
        "Little by little, a little becomes a lot" to "Proverb",
        "Act, don't react" to "Epictetus",
        "Waste no more time" to "Marcus Aurelius",
        "What we think, we become" to "Buddha",
        "The obstacle is the way" to "Marcus Aurelius",
        "Patience is bitter, its fruit sweet" to "Rousseau",
        "Simplicity is the ultimate sophistication" to "Proverb",
        "Do one thing every day that scares you" to "Proverb",
        "No one is free who is not master of himself" to "Epictetus",
        "Luck is what happens when preparation meets opportunity" to "Seneca",
        "We suffer more in imagination than in reality" to "Seneca",
        "Begin at once to live" to "Seneca",
        "He who has a why can bear almost any how" to "Nietzsche",
        "Turn your face to the sun" to "Proverb",
        "Every day is a fresh start" to "Proverb",
        "A journey of a thousand miles begins with one step" to "Lao Tzu",
        "Nature does not hurry, yet everything is done" to "Lao Tzu",
        "Be the change" to "Proverb",
        "Happiness depends upon ourselves" to "Aristotle",
        "Quality is not an act, it is a habit" to "Aristotle",
        "Look deep into nature" to "Proverb",
        "Dwell on the beauty of life" to "Marcus Aurelius",
        "Keep your face always toward the sunshine" to "Walt Whitman",
        "Not all those who wander are lost" to "Proverb",
        "Energy and persistence conquer all things" to "Benjamin Franklin",
        "Well done is better than well said" to "Benjamin Franklin",
        "Lost time is never found again" to "Benjamin Franklin",
        "Stay hungry, stay curious" to "Proverb",
        "Rest is not idleness" to "John Lubbock",
        "Kindness is never wasted" to "Aesop",
        "Slow and steady wins the race" to "Aesop",
        "Little friends may prove great friends" to "Aesop",
        "The best way out is always through" to "Robert Frost",
        "Dare to be wise" to "Horace",
    )

    fun of(day: LocalDate): Pair<String, String> = ALL[Math.floorMod(day.toEpochDay(), ALL.size.toLong()).toInt()]
}
