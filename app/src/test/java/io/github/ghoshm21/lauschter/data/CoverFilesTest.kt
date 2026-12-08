package io.github.ghoshm21.lauschter.data

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class CoverFilesTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private fun names(dir: File) = CoverFiles.candidates(dir).map { it.name }

    @Test
    fun skipsMacOsAppleDoubleFiles() {
        val d = tmp.newFolder("story")
        listOf("._01.jpg", "01.jpg", "._cover.jpg", "notes.txt").forEach { File(d, it).writeText("x") }
        assertEquals(listOf("01.jpg"), names(d))
    }

    @Test
    fun preferredNamesInPriorityOrderThenNaturalOrder() {
        val d = tmp.newFolder("story2")
        listOf("10.jpg", "2.png", "front.jpg", "folder.webp", "Cover.JPG", "poster.jpeg").forEach { File(d, it).writeText("x") }
        assertEquals(listOf("Cover.JPG", "folder.webp", "front.jpg", "poster.jpeg", "2.png", "10.jpg"), names(d))
    }
}
