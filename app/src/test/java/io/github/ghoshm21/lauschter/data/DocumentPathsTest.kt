package io.github.ghoshm21.lauschter.data

import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentPathsTest {
    @Test
    fun internalStorageMatchesTheOldPathIds() {
        assertEquals("/storage/emulated/0/AUDIOBOOKS/Sherlock Holmes", DocumentPaths.pathFor("primary:AUDIOBOOKS/Sherlock Holmes"))
        assertEquals("/storage/emulated/0", DocumentPaths.pathFor("primary:"))
    }

    @Test
    fun sdCardsMatchTheOldPathIds() {
        assertEquals("/storage/1A2B-3C4D/music/MUSIC/AUDIOBOOKS", DocumentPaths.pathFor("1A2B-3C4D:music/MUSIC/AUDIOBOOKS"))
    }

    @Test
    fun otherProvidersGetAStableNonPathId() {
        assertEquals("/storage/emulated/0/Download/Books", DocumentPaths.pathFor("raw:/storage/emulated/0/Download/Books"))
        assertEquals("doc:msf:1234", DocumentPaths.pathFor("msf:1234"))
        assertEquals("doc:12345", DocumentPaths.pathFor("12345"))
    }

    @Test
    fun displayNames() {
        assertEquals("Internal storage › AUDIOBOOKS", DocumentPaths.displayName("primary:AUDIOBOOKS"))
        assertEquals("SD card › music › MUSIC", DocumentPaths.displayName("1A2B-3C4D:music/MUSIC"))
    }
}
