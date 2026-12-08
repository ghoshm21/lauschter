package io.github.ghoshm21.lauschter.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ghoshm21.lauschter.data.Book
import io.github.ghoshm21.lauschter.data.Category
import io.github.ghoshm21.lauschter.data.CoverLoader
import io.github.ghoshm21.lauschter.data.Titles
import java.util.Locale
import kotlin.math.abs

val DoneGreen = Color(0xFF8FD19E)

private val AppColors = darkColorScheme(
    primary = Color(0xFFFFB74D),
    onPrimary = Color(0xFF3A2500),
    primaryContainer = Color(0xFF2A2418),
    onPrimaryContainer = Color(0xFFFFB74D),
    background = Color(0xFF131211),
    onBackground = Color(0xFFEEEAE5),
    surface = Color(0xFF131211),
    onSurface = Color(0xFFEEEAE5),
    surfaceVariant = Color(0xFF221F1C),
    onSurfaceVariant = Color(0xFFA8A29B),
    surfaceContainer = Color(0xFF1E1C1A),
    surfaceContainerHigh = Color(0xFF26231F),
    outline = Color(0xFF4A4540),
    outlineVariant = Color(0xFF2E2B28),
)

/** A list state that remembers its scroll position in the view model while you visit other screens. */
@Composable
fun rememberListPosition(vm: MainViewModel, key: String): LazyListState {
    val state = remember(key) {
        val (index, offset) = vm.scrollPosition(key)
        LazyListState(index, offset)
    }
    DisposableEffect(key) {
        onDispose { vm.saveScrollPosition(key, state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset) }
    }
    return state
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AppColors, content = content)
}

@Composable
fun BookCover(book: Book, modifier: Modifier = Modifier, sizePx: Int = 256, fontSize: TextUnit = 18.sp) {
    Cover(key = "b:${book.id}@$sizePx", title = book.title, modifier = modifier, fontSize = fontSize) {
        CoverLoader.forBook(book, sizePx)
    }
}

@Composable
fun CategoryCover(category: Category, modifier: Modifier = Modifier, sizePx: Int = 256, fontSize: TextUnit = 30.sp) {
    Cover(key = "c:${category.id}@$sizePx", title = category.title, modifier = modifier, fontSize = fontSize) {
        CoverLoader.forCategory(category, sizePx)
    }
}

/** Cover art, or a coloured tile with the title's initials when there is none. */
@Composable
private fun Cover(
    key: String,
    title: String,
    modifier: Modifier,
    fontSize: TextUnit,
    load: suspend () -> Bitmap?,
) {
    val generation = CoverLoader.generation
    var bitmap by remember(key) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(key, generation) { load()?.let { bitmap = it } }
    val (background, foreground) = placeholderColors(title)
    Box(modifier.background(background), contentAlignment = Alignment.Center) {
        val b = bitmap
        if (b != null) {
            Image(
                b.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Text(Titles.initials(title), color = foreground, fontSize = fontSize, fontFamily = FontFamily.Serif)
        }
    }
}

private val PLACEHOLDERS = listOf(
    Color(0xFF1F4E5A) to Color(0xFFE8DCC4),
    Color(0xFF5A2E4E) to Color(0xFFF1DCE8),
    Color(0xFF6B2420) to Color(0xFFF5D9D0),
    Color(0xFF263A6B) to Color(0xFFDCE4F5),
    Color(0xFF4A3A22) to Color(0xFFF0E2C8),
    Color(0xFF2F3B2A) to Color(0xFFDDE8D2),
    Color(0xFF3D2A4A) to Color(0xFFE6DAF0),
)

private fun placeholderColors(title: String): Pair<Color, Color> =
    PLACEHOLDERS[abs(title.hashCode() % PLACEHOLDERS.size)]


fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%d:%02d", m, s)
}

/** "2 h 41 m" / "48 m". */
fun formatDuration(ms: Long): String {
    val minutes = (ms / 60_000).coerceAtLeast(0)
    return if (minutes >= 60) "${minutes / 60} h ${minutes % 60} m" else "$minutes m"
}

fun formatSpeed(speed: Float): String =
    String.format(Locale.US, "%.2f", speed).trimEnd('0').let { if (it.endsWith('.')) it + "0" else it } + "×"

/** Material icons that aren't in the small core icon set. */
object AppIcons {
    val Play = icon("Play", "M8,5v14l11,-7z")
    val Pause = icon("Pause", "M6,19h4L10,5H6v14zM14,5v14h4L18,5h-4z")
    val SkipPrevious = icon("SkipPrevious", "M6,6h2v12L6,18zM9.5,12l8.5,6L18,6z")
    val SkipNext = icon("SkipNext", "M6,18l8.5,-6L6,6v12zM16,6v12h2L18,6h-2z")
    val Rewind = icon(
        "Rewind",
        "M12,5V1L7,6l5,5V7c3.31,0 6,2.69 6,6s-2.69,6 -6,6 -6,-2.69 -6,-6H4c0,4.42 3.58,8 8,8s8,-3.58 8,-8 -3.58,-8 -8,-8z",
    )
    val FastForward = icon(
        "FastForward",
        "M12,5V1l5,5 -5,5V7c-3.31,0 -6,2.69 -6,6s2.69,6 6,6 6,-2.69 6,-6h2c0,4.42 -3.58,8 -8,8s-8,-3.58 -8,-8 3.58,-8 8,-8z",
    )
    val Restart = icon(
        "Restart",
        "M12,5V1L7,6l5,5V7c3.31,0 6,2.69 6,6s-2.69,6 -6,6 -6,-2.69 -6,-6H4c0,4.42 3.58,8 8,8s8,-3.58 8,-8 -3.58,-8 -8,-8z",
    )
    val ToStart = icon("ToStart", "M6,6h2v12H6zM20,6v12l-9,-6z")
    val NowPlaying = icon("NowPlaying", "M4,10h3v10H4zM10.5,4h3v16h-3zM17,13h3v7h-3z")
    val Folder = icon("Folder", "M10,4H4c-1.1,0 -2,0.9 -2,2v12c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V8c0,-1.1 -0.9,-2 -2,-2h-8l-2,-2z")
    val Moon = icon("Moon", "M12,3c-4.97,0 -9,4.03 -9,9s4.03,9 9,9 9,-4.03 9,-9c0,-0.46 -0.04,-0.92 -0.1,-1.36 -0.98,1.37 -2.58,2.26 -4.4,2.26 -2.98,0 -5.4,-2.42 -5.4,-5.4 0,-1.81 0.89,-3.42 2.26,-4.4C12.92,3.04 12.46,3 12,3z")
    val ListParts = icon("ListParts", "M3,13h2v-2H3v2zM3,17h2v-2H3v2zM3,9h2V7H3v2zM7,13h14v-2H7v2zM7,17h14v-2H7v2zM7,7v2h14V7H7z")

    private fun icon(name: String, path: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
            .addPath(addPathNodes(path), fill = SolidColor(Color.Black))
            .build()
}
