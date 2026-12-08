package io.github.ghoshm21.lauschter.data

/**
 * Turns folder and file names into short display titles. Files on disk are never renamed.
 *
 *   "Sherlock Holmes - 05 - The Adventures Of Sherlock Holmes - A Scandal In Bohemia"
 *       (in category "Sherlock Holmes")  → "A Scandal In Bohemia"
 *   "Sunday Suspense   Byomkesh-Durgo Rahasya   Saradindu Bandopadhyay"
 *       (in category "19-New-Sunday_Suspense") → "Byomkesh-Durgo Rahasya - Saradindu Bandopadhyay"
 *   "001 - Ender's Game" (in book "Ender's Game - …") → "Part 1"
 *
 * Rules: split on " - ", " -- ", " – " or runs of 2+ spaces; drop segments that repeat the
 * [context] (the category or book name); drop the first leading number; tidy "_" and spaces.
 */
object Titles {
    private val SEPARATOR = Regex("\\s+-{1,2}\\s+|\\s{2,}|\\s+[–—]\\s+")
    private val NUMBER = Regex("^\\d+(\\s+\\d+)*$") // "05" or "01 001"
    private val LEADING_NUMBER = Regex("^\\d+[\\s._)\\]:-]+(?=\\p{L})")
    private val SPACES = Regex("\\s+")
    /** A segment this long or longer is dropped when the context contains it ("Dune" in "2 - Dune - …"). */
    private const val MIN_SEGMENT_MATCH = 4

    /**
     * A segment is dropped for containing the context only when the context is at least this long,
     * so a short category like "Ray" doesn't eat "Gray Matter".
     */
    private const val MIN_CONTEXT_MATCH = 6

    /**
     * @param context name of the containing category/book; segments repeating it are dropped.
     * @param fallback used when nothing is left (e.g. a part named exactly like its book).
     */
    fun tidy(raw: String, context: String? = null, fallback: String? = null): String {
        val base = raw.replace('_', ' ').trim()
        val ctx = context?.let(::normalize).orEmpty()
        val segments = base.split(SEPARATOR)
            .map { it.trim().trim('-', '.', ' ') }
            .filter { it.isNotEmpty() }

        var droppedNumber: String? = null
        val kept = mutableListOf<String>()
        for (segment in segments) {
            val n = normalize(segment)
            when {
                NUMBER.matches(segment) && kept.isEmpty() && droppedNumber == null -> droppedNumber = segment
                n.length >= MIN_SEGMENT_MATCH && ctx.contains(n) -> Unit
                ctx.length >= MIN_CONTEXT_MATCH && n.contains(ctx) -> Unit
                else -> kept += segment
            }
        }
        if (kept.isNotEmpty() && droppedNumber == null) {
            // "03 In Quest of a Solution" → "In Quest of a Solution"
            kept[0] = kept[0].replace(LEADING_NUMBER, "")
        }
        val result = kept.joinToString(" - ").replace(SPACES, " ").trim()
        return when {
            result.isNotEmpty() -> result
            fallback != null -> fallback
            droppedNumber != null -> "Part ${droppedNumber.split(' ').last().trimStart('0').ifEmpty { "0" }}"
            else -> base.replace(SPACES, " ")
        }
    }

    private fun normalize(s: String): String = s.lowercase().filter { it.isLetterOrDigit() }

    private val SKIP_WORDS = setOf("the", "a", "an", "of", "and", "in")

    /** Word separators: anything but letters, digits and combining marks (Bengali vowel signs, hasant). */
    private val NOT_WORD = Regex("[^\\p{L}\\p{N}\\p{M}]+")

    /** Up to two initials for a placeholder cover: "The Sign of Four" → "SF", "ব্যোমকেশ বক্সী" → "বব". */
    fun initials(title: String): String {
        val words = title.split(NOT_WORD).filter { it.isNotEmpty() && Character.isLetterOrDigit(it.codePointAt(0)) }
        val main = words.filter { it.lowercase() !in SKIP_WORDS }.ifEmpty { words }
        return main.take(2).joinToString("") { String(Character.toChars(it.codePointAt(0))).uppercase() }
    }
}
