package io.github.ghoshm21.lauschter.data

import java.text.Normalizer

/**
 * Story search: a story matches when every word of the query appears in its title or its category
 * name. Case and accents are ignored ("Rônger" matches "ronger"); Bengali works the same way.
 * Titles that start with the first query word come first, then titles with a word starting with it.
 */
object Search {
    class Entry(val book: Book, val key: String, val titleKey: String)

    private val COMBINING_MARKS = Regex("\\p{Mn}+")
    private val SEPARATORS = Regex("[^\\p{L}\\p{N}\\p{M}]+")

    fun normalize(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
            .replace(COMBINING_MARKS, "")
            .replace(SEPARATORS, " ")
            .trim()

    fun index(library: Library): List<Entry> = library.categories.flatMap { category ->
        category.books.map { book ->
            val title = normalize(book.title)
            Entry(book, "$title ${normalize(category.title)}", title)
        }
    }

    fun filter(entries: List<Entry>, query: String): List<Book> {
        val words = normalize(query).split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        val first = words.first()
        return entries
            .filter { e -> words.all { e.key.contains(it) } }
            .sortedWith(
                compareBy<Entry> {
                    when {
                        it.titleKey.startsWith(first) -> 0
                        it.titleKey.contains(" $first") -> 1
                        else -> 2
                    }
                }.thenBy(NaturalOrder) { it.book.title },
            )
            .map { it.book }
    }
}
