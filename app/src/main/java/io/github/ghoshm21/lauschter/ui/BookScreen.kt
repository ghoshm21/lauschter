package io.github.ghoshm21.lauschter.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ghoshm21.lauschter.data.AudioPart
import io.github.ghoshm21.lauschter.data.Book
import io.github.ghoshm21.lauschter.data.BookProgress
import java.util.Locale

private enum class PartState { Done, Current, Upcoming }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookScreen(vm: MainViewModel, bookId: String) {
    val book = vm.book(bookId)
    if (book == null) {
        LaunchedEffect(bookId) { vm.back() }
        return
    }
    val progress = vm.progressOf(book)
    val started = progress != null
    val finished = progress?.finished == true
    var confirmRestart by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        vm.categoryOf(book)?.title.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = vm::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize()) {
            item { Header(book, progress) }
            item {
                Column(
                    Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(onClick = { vm.resume(book) }, modifier = Modifier.fillMaxWidth().height(44.dp)) {
                        Icon(AppIcons.Play, null, Modifier.size(18.dp))
                        Text(resumeLabel(book, progress), modifier = Modifier.padding(start = 8.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        // A one-part story's part *is* the story: only the confirmed "Restart story" is offered,
                        // so a single mis-tap can't wipe the bookmark.
                        if (book.parts.size > 1) {
                            OutlinedButton(
                                onClick = { vm.restartPart(book) },
                                enabled = started && !finished,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(AppIcons.Restart, null, Modifier.size(16.dp))
                                Text("Restart part", fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp))
                            }
                        }
                        OutlinedButton(
                            onClick = { confirmRestart = true },
                            enabled = started,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(AppIcons.ToStart, null, Modifier.size(16.dp))
                            Text("Restart story", fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp))
                        }
                    }
                }
            }
            item { HorizontalDivider() }
            itemsIndexed(book.parts, key = { _, part -> part.path }) { index, part ->
                val state = when {
                    progress == null -> PartState.Upcoming
                    finished || index < progress.fileIndex -> PartState.Done
                    index == progress.fileIndex -> PartState.Current
                    else -> PartState.Upcoming
                }
                val livePosition = if (state == PartState.Current) progress?.positionMs else null
                val liveDuration = if (state == PartState.Current && vm.player.bookId == book.id) vm.player.durationMs else 0L
                PartRow(index, book.parts.size, part, state, livePosition, liveDuration) { vm.playPart(book, index) }
                HorizontalDivider()
            }
        }
    }

    if (confirmRestart) {
        AlertDialog(
            onDismissRequest = { confirmRestart = false },
            title = { Text("Restart the story?") },
            text = {
                val where = progress?.let { if (it.finished) "finished" else "Part ${it.fileIndex + 1} at ${formatTime(it.positionMs)}" }
                Text("Your place in ${book.title} ($where) will be cleared and playback starts from Part 1.")
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmRestart = false
                    vm.restartStory(book)
                }) { Text("Restart") }
            },
            dismissButton = { TextButton(onClick = { confirmRestart = false }) { Text("Cancel") } },
        )
    }
}

private fun resumeLabel(book: Book, progress: BookProgress?): String = when {
    progress == null -> "Play from the start"
    progress.finished -> "Play again"
    book.parts.size > 1 -> "Resume · Part ${progress.fileIndex + 1} at ${formatTime(progress.positionMs)}"
    else -> "Resume at ${formatTime(progress.positionMs)}"
}

@Composable
private fun Header(book: Book, progress: BookProgress?) {
    Row(
        Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BookCover(book, Modifier.size(88.dp).clip(RoundedCornerShape(8.dp)), sizePx = 256, fontSize = 30.sp)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(book.title, style = MaterialTheme.typography.titleMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
            val total = book.totalDurationMs
            val partsText = if (book.parts.size == 1) "1 part" else "${book.parts.size} parts"
            Text(
                if (total > 0) "$partsText · ${formatDuration(total)}" else partsText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            progressLine(book, progress, total)?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

private fun progressLine(book: Book, progress: BookProgress?, total: Long): String? {
    if (progress == null) return null
    if (progress.finished) return "Finished"
    val done = progress.fileIndex
    val doneText = if (done == 1) "1 part done" else "$done parts done"
    if (total <= 0) return doneText
    val left = total - book.elapsedMs(progress.fileIndex, progress.positionMs)
    return "$doneText · ${formatDuration(left)} left"
}

@Composable
private fun PartRow(
    index: Int,
    partCount: Int,
    part: AudioPart,
    state: PartState,
    positionMs: Long?,
    liveDurationMs: Long,
    onClick: () -> Unit,
) {
    val current = state == PartState.Current
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (current) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .clickable(onClick = onClick)
            .height(44.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Wide enough for the longest number in this story ("01" … "164"), so titles stay aligned.
        val digits = maxOf(2, partCount.toString().length)
        // In sp, so the column grows with the system font size like the number does.
        val numberWidth = with(LocalDensity.current) { (8.5f * digits + 4f).sp.toDp() }
        Box(Modifier.width(numberWidth)) {
            if (current) {
                Icon(AppIcons.NowPlaying, "Current part", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
            } else {
                Text(
                    String.format(Locale.US, "%0${digits}d", index + 1),
                    fontSize = 13.sp,
                    color = muted,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        Text(
            part.title,
            modifier = Modifier.weight(1f),
            fontSize = 13.sp,
            fontWeight = if (current) FontWeight.Medium else FontWeight.Normal,
            color = when (state) {
                PartState.Done -> muted
                PartState.Current -> MaterialTheme.colorScheme.primary
                PartState.Upcoming -> MaterialTheme.colorScheme.onSurface
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val duration = part.durationMs.takeIf { it > 0 } ?: liveDurationMs
        when {
            state == PartState.Done -> Icon(Icons.Filled.Check, "Finished", Modifier.size(16.dp), tint = DoneGreen)
            current && positionMs != null -> Text(
                if (duration > 0) "${formatTime(positionMs)} / ${formatTime(duration)}" else formatTime(positionMs),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.primary,
            )
            duration > 0 -> Text(formatTime(duration), fontSize = 12.sp, color = muted)
        }
    }
}
