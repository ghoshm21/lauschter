package io.github.ghoshm21.lauschter.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class LibraryScannerTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private fun touch(root: File, path: String) = File(root, path).apply {
        parentFile!!.mkdirs()
        writeText("x")
    }

    @Test
    fun buildsCategoriesAndStories() {
        val root = tmp.newFolder("Audiobooks")
        touch(root, "Sherlock Holmes/The Sign of Four/02 Two.mp3")
        touch(root, "Sherlock Holmes/The Sign of Four/01 One.mp3")
        touch(root, "Sherlock Holmes/The Sign of Four/10 - Ten.flac")
        touch(root, "Sherlock Holmes/The Sign of Four/cover.jpg")
        touch(root, "Sherlock Holmes/A Study in Scarlet/CD2/01 b.mp3")
        touch(root, "Sherlock Holmes/A Study in Scarlet/CD1/01 a.mp3")
        touch(root, "Sherlock Holmes/Short.mp3")
        touch(root, "Sunday Suspense/2019/03 Story X/01.mp3")
        touch(root, "Loose Story/01 Part.m4a")
        touch(root, "single.m4b")
        touch(root, "Empty/notes.txt")
        touch(root, ".hidden/01.mp3")

        val lib = LibraryScanner.scan(root)

        assertEquals(listOf("Sherlock Holmes", "Sunday Suspense", "Other stories"), lib.categories.map { it.title })

        val sherlock = lib.categories[0]
        assertEquals(listOf("A Study in Scarlet", "Short", "The Sign of Four"), sherlock.books.map { it.title })
        val sign = sherlock.books[2]
        assertEquals(listOf("One", "Two", "Ten"), sign.parts.map { it.title })
        assertEquals(File(root, "Sherlock Holmes/The Sign of Four").absolutePath, sign.id)
        assertEquals(listOf("cover.jpg"), sign.coverImages.map { it.uri.substringAfterLast('/') })
        val scarlet = sherlock.books[0]
        assertEquals(listOf("CD1", "CD2"), scarlet.parts.map { File(it.path).parentFile!!.name })
        assertTrue(sherlock.books[1].coverImages.isEmpty())

        assertEquals(listOf("2019 / Story X"), lib.categories[1].books.map { it.title })
        assertEquals(listOf("Loose Story", "single"), lib.categories[2].books.map { it.title })
    }

    @Test
    fun keepsKnownDurationsOnlyForUnchangedFiles() {
        val root = tmp.newFolder("Lib")
        val file = touch(root, "Cat/Story/01 a.mp3")
        val first = LibraryScanner.scan(root)
        val withDuration = first.withDurations(mapOf(file.absolutePath to 5000L))
        val known = withDuration.allParts().associateBy { it.path }

        assertEquals(5000L, LibraryScanner.scan(root, known).allParts().single().durationMs)

        file.writeText("changed content")
        file.setLastModified(file.lastModified() + 10_000)
        assertEquals(0L, LibraryScanner.scan(root, known).allParts().single().durationMs)
    }

    @Test
    fun cleansTitlesAndSortsNaturally() {
        assertEquals("In Quest of a Solution", LibraryScanner.cleanTitle("03 - In Quest of a Solution"))
        assertEquals("Chapter 1", LibraryScanner.cleanTitle("Chapter 1"))
        assertEquals("Part 1", LibraryScanner.cleanTitle("01"))
        assertEquals(listOf("1", "2", "10"), listOf("10", "2", "1").sortedWith(NaturalOrder))
    }

    @Test
    fun fractionUsesDurationsWhenKnown() {
        val parts = listOf(1000L, 3000L).mapIndexed { i, d -> AudioPart("p$i", "t", d, 0, 0) }
        val book = Book("id", "t", "c", emptyList(), emptyList(), parts)
        assertEquals(0.5f, book.fraction(1, 1000L), 0.001f)
        assertEquals(4000L, book.totalDurationMs)
    }

    @Test
    fun discFoldersStayOneStoryNextToNonAudioFolders() {
        val root = tmp.newFolder("Lib2")
        touch(root, "Cat/Big Book/CD1/01.mp3")
        touch(root, "Cat/Big Book/CD2/01.mp3")
        touch(root, "Cat/Big Book/Artwork/front.jpg")
        File(root, "Cat/Big Book/Empty").mkdirs()
        val books = LibraryScanner.scan(root).categories.single().books
        assertEquals(listOf("Big Book"), books.map { it.title })
        assertEquals(2, books.single().parts.size)
    }

    @Test
    fun aOnePartStoryShowsTheStoryTitleForItsPart() {
        val root = tmp.newFolder("Lib3")
        touch(root, "Sherlock Holmes/Sherlock Holmes - 52 - S03 - S01 - The Remarkable Performance/Sherlock Holmes - 52 - S03 - S01 - The Remarkable Performance.mp3")
        val book = LibraryScanner.scan(root).categories.single().books.single()
        assertEquals(book.title, book.parts.single().title)
    }

    @Test
    fun discFoldersWithAudioOneLevelDeeperStayOneStory() {
        val root = tmp.newFolder("Lib4")
        touch(root, "Cat/Deep Book/CD1/Tracks/01.mp3")
        touch(root, "Cat/Deep Book/CD1/Tracks/02.mp3")
        touch(root, "Cat/Deep Book/CD2/Tracks/01.mp3")
        val books = LibraryScanner.scan(root).categories.single().books
        assertEquals(listOf("Deep Book"), books.map { it.title })
        assertEquals(
            listOf("CD1/Tracks/01.mp3", "CD1/Tracks/02.mp3", "CD2/Tracks/01.mp3"),
            books.single().parts.map { it.path.substringAfter("Deep Book/") },
        )
    }
}
