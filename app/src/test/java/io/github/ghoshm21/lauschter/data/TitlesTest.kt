package io.github.ghoshm21.lauschter.data

import org.junit.Assert.assertEquals
import org.junit.Test

class TitlesTest {
    @Test
    fun dropsRepeatedCategoryAndNumbers() {
        assertEquals(
            "A Study In Scarlet - Revenge",
            Titles.tidy("Sherlock Holmes - 01 - Sherlock Holmes - A Study In Scarlet - Revenge", "Sherlock Holmes"),
        )
        assertEquals(
            "A Scandal In Bohemia",
            Titles.tidy("Sherlock Holmes - 05 - The Adventures Of Sherlock Holmes - A Scandal In Bohemia", "Sherlock Holmes"),
        )
    }

    @Test
    fun handlesSpaceSeparatedRadioNames() {
        val category = "19-New-Sunday_Suspense"
        assertEquals(
            "Byomkesh-Durgo Rahasya - Saradindu Bandopadhyay",
            Titles.tidy("Sunday Suspense   Byomkesh-Durgo Rahasya   Saradindu Bandopadhyay", category),
        )
        assertEquals("Taranath-Tantrik Amar Jiban", Titles.tidy("SundaySuspense   Taranath-Tantrik_Amar_Jiban", category))
        assertEquals("RAYBARIR PRATIMA RAHASYA - Colonel", Titles.tidy("RAYBARIR PRATIMA RAHASYA   -Colonel", category))
        assertEquals("ব্যোমকেশ বক্সী - পথের কাঁটা", Titles.tidy("ব্যোমকেশ বক্সী   পথের কাঁটা", category))
        assertEquals("New-Sunday Suspense", Titles.tidy(category))
    }

    @Test
    fun shortCategoryNamesDoNotEatOtherWords() {
        assertEquals("Gray Matter - Radio Play", Titles.tidy("Gray Matter - Radio Play", "Ray"))
        assertEquals("Radio Play", Titles.tidy("Satyajit Ray - Radio Play", "Satyajit Ray"))
    }

    @Test
    fun keepsMeaningfulNumbers() {
        assertEquals("1984 - George Orwell - 1949", Titles.tidy("5 - 1984 - George Orwell - 1949"))
        assertEquals("Ender's Game - Orson Scott Card - 1985", Titles.tidy("1 - Ender's Game - Orson Scott Card - 1985"))
        assertEquals("Part 1 Chapter 1", Titles.tidy("Part 1 Chapter 1", "6 - 1984 - George Orwell - 1949"))
    }

    @Test
    fun partsNamedAfterTheirBook() {
        val book = "1 - Ender's Game - Orson Scott Card - 1985"
        assertEquals("Part 1", Titles.tidy("001 - Ender's Game", book))
        assertEquals("Part 12", Titles.tidy("012 - Ender's Game", book))
        assertEquals("Part 1", Titles.tidy("01 001 - Ender's Game", book))
        assertEquals("Part 2", Titles.tidy("02 02 - I, Robot", "10 - I, Robot - Isaac Asimov - 1950"))
        assertEquals("Srimati", Titles.tidy("Srimati Bhayankari Comedy Drama", "Srimati Bhayankari Comedy Drama", fallback = "Srimati"))
    }

    @Test
    fun initialsWorkForBengaliAndEnglish() {
        assertEquals("বব", Titles.initials("ব্যোমকেশ বক্সী - পথের কাঁটা"))
        assertEquals("SF", Titles.initials("The Sign of Four"))
        assertEquals("C", Titles.initials("Colonel"))
        assertEquals("19", Titles.initials("1984 - 9 Stories"))
    }
}
