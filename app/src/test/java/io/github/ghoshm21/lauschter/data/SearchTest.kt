package io.github.ghoshm21.lauschter.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTest {
    private fun book(title: String, category: String) =
        Book("$category/$title", title, category, emptyList(), emptyList(), listOf(AudioPart("$category/$title.mp3", title, 0, 0, 0)))

    private val library = Library(
        "/root",
        listOf(
            Category("Sunday Suspense", "Sunday Suspense", emptyList(), listOf(
                book("Byomkesh Makorshar Rawsh Shorodindu Bandopadhyay", "Sunday Suspense"),
                book("Adwitiyo Byomkesh", "Sunday Suspense"),
                book("Nana Rônger Din", "Sunday Suspense"),
                book("ব্যোমকেশ বক্সী - পথের কাঁটা", "Sunday Suspense"),
                book("Tarini Khuro Juti Satyajit Ray", "Sunday Suspense"),
            )),
            Category("Feluda", "Feluda", emptyList(), listOf(book("Gangtok-e Gondogol", "Feluda"))),
        ),
    )
    private val index = Search.index(library)
    private fun titles(q: String) = Search.filter(index, q).map { it.title }

    @Test
    fun everyWordMustMatchAnyOrderAnyCase() {
        assertEquals(listOf("Byomkesh Makorshar Rawsh Shorodindu Bandopadhyay"), titles("shorodindu BYOMKESH"))
        assertTrue(titles("satyajit tarini").contains("Tarini Khuro Juti Satyajit Ray"))
    }

    @Test
    fun titlesStartingWithTheWordComeFirst() {
        assertEquals(
            listOf("Byomkesh Makorshar Rawsh Shorodindu Bandopadhyay", "Adwitiyo Byomkesh"),
            titles("byomkesh"),
        )
    }

    @Test
    fun accentsAndBengaliAndCategoryNames() {
        assertEquals(listOf("Nana Rônger Din"), titles("ronger"))
        assertEquals(listOf("ব্যোমকেশ বক্সী - পথের কাঁটা"), titles("ব্যোমকেশ"))
        assertEquals(listOf("Gangtok-e Gondogol"), titles("feluda gangtok"))
    }

    @Test
    fun emptyQueryFindsNothing() {
        assertEquals(emptyList<String>(), titles("  "))
    }
}
