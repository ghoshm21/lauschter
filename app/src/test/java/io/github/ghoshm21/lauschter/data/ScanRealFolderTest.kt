package io.github.ghoshm21.lauschter.data

import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Prints how the scanner groups a real folder. Skipped unless SCAN_DIR is set:
 *   SCAN_DIR=/path/to/AUDIOBOOKS ./gradlew testDebugUnitTest --tests '*ScanRealFolderTest*' -i
 */
class ScanRealFolderTest {
    @Test
    fun printLibrary() {
        val dir = System.getenv("SCAN_DIR")
        assumeTrue("SCAN_DIR not set", !dir.isNullOrBlank())
        val library = LibraryScanner.scan(File(dir!!))
        val out = StringBuilder()
        for (category in library.categories) {
            out.append("CATEGORY ${category.title}  (${category.books.size} stories)\n")
            for (book in category.books.take(8)) {
                out.append("   STORY ${book.title}  [${book.parts.size} parts]\n")
                for (part in book.parts.take(3)) out.append("      - ${part.title}\n")
                if (book.parts.size > 3) out.append("      … ${book.parts.size - 3} more\n")
            }
            if (category.books.size > 8) out.append("   … ${category.books.size - 8} more stories\n")
        }
        File(System.getenv("SCAN_OUT") ?: "build/scan-report.txt").writeText(out.toString())
    }
}
