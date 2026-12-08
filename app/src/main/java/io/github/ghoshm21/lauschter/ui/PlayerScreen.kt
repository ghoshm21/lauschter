package io.github.ghoshm21.lauschter.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.abs

private val PillPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
private val SPEEDS = listOf(0.75f, 1f, 1.1f, 1.25f, 1.5f, 1.75f, 2f)
private val SLEEP_MINUTES = listOf(10, 15, 30, 45, 60, 90)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(vm: MainViewModel) {
    val book = vm.currentBook()
    // Until the player reports the story just chosen, don't show the previous story's part and time.
    val ui = vm.player.takeIf { it.bookId == book?.id } ?: PlayerUi(bookId = book?.id)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        book?.let { vm.categoryOf(it)?.title } ?: "Now playing",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = vm::back) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                },
            )
        },
    ) { padding ->
        // On tablets and in landscape, keep the player a comfortable width in the middle.
        Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (book != null) {
                BookCover(
                    book,
                    Modifier
                        .fillMaxWidth(0.55f)
                        .widthIn(max = 280.dp)
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(8.dp)),
                    sizePx = 512,
                    fontSize = 44.sp,
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                book?.title ?: ui.fileTitle,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                if (ui.fileCount > 1) "Part ${ui.fileIndex + 1} of ${ui.fileCount} · ${ui.fileTitle}" else ui.fileTitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            vm.playbackError?.let { message -> ErrorBanner(message, onDismiss = vm::dismissError) }

            PositionBar(ui, onSeek = vm::seekTo)

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = vm::previousFile, enabled = ui.fileIndex > 0) {
                    Icon(AppIcons.SkipPrevious, "Previous part")
                }
                SkipButton(AppIcons.Rewind, "15", "Back 15 seconds", vm::seekBack)
                FilledIconButton(onClick = vm::togglePlay, modifier = Modifier.size(64.dp)) {
                    Icon(
                        if (ui.playing) AppIcons.Pause else AppIcons.Play,
                        contentDescription = if (ui.playing) "Pause" else "Play",
                        modifier = Modifier.size(36.dp),
                    )
                }
                SkipButton(AppIcons.FastForward, "30", "Forward 30 seconds", vm::seekForward)
                IconButton(onClick = vm::nextFile, enabled = ui.fileIndex < ui.fileCount - 1) {
                    Icon(AppIcons.SkipNext, "Next part")
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                SpeedButton(ui.speed, vm::setSpeed)
                SleepButton(vm.sleepEndsAt, vm::setSleepTimer)
                OutlinedButton(onClick = vm::showParts, contentPadding = PillPadding) {
                    Icon(AppIcons.ListParts, null, Modifier.size(16.dp))
                    Text("Parts", modifier = Modifier.padding(start = 6.dp))
                }
            }
        }
        }
    }
}

@Composable
private fun ErrorBanner(message: String, onDismiss: () -> Unit) {
    Row(
        Modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(start = 12.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            message,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
        )
        TextButton(onClick = onDismiss) { Text("OK") }
    }
}

@Composable
private fun PositionBar(ui: PlayerUi, onSeek: (Long) -> Unit) {
    // Keyed on the part: if the part changes mid-drag (it ended, or a hardware Next), the drag is
    // dropped instead of seeking the new part to the old part's time.
    var dragging by remember(ui.bookId, ui.fileIndex) { mutableStateOf<Float?>(null) }
    // After release, show the chosen position until the player reports it (or 1.5 s pass), so the
    // thumb doesn't jump back to the old position for a moment.
    var pending by remember(ui.bookId, ui.fileIndex) { mutableStateOf<Float?>(null) }
    // Give up after 1.5 s whatever happens (keyed on `pending` only, so position ticks can't restart it)…
    LaunchedEffect(pending) {
        if (pending != null) {
            delay(1_500)
            pending = null
        }
    }
    // …or as soon as the player reports a position close to the chosen one.
    LaunchedEffect(ui.positionMs) {
        pending?.let { if (abs(ui.positionMs - it) < 1_500f) pending = null }
    }
    val duration = ui.durationMs.coerceAtLeast(1).toFloat()
    val shown = dragging ?: pending ?: ui.positionMs.toFloat().coerceIn(0f, duration)
    Slider(
        value = shown,
        onValueChange = { dragging = it },
        onValueChangeFinished = {
            dragging?.let {
                pending = it
                onSeek(it.toLong())
            }
            dragging = null
        },
        valueRange = 0f..duration,
        enabled = ui.durationMs > 0,
        modifier = Modifier.padding(top = 8.dp),
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(formatTime(shown.toLong()), style = MaterialTheme.typography.bodySmall)
        Text(
            if (ui.durationMs > 0) "-" + formatTime(ui.durationMs - shown.toLong()) else "",
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun SkipButton(icon: ImageVector, label: String, description: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(56.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, description, Modifier.size(44.dp))
            Text(label, fontSize = 10.sp, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun SpeedButton(speed: Float, onSelect: (Float) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }, contentPadding = PillPadding) { Text(formatSpeed(speed)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            SPEEDS.forEach { s ->
                DropdownMenuItem(
                    text = { Text(formatSpeed(s)) },
                    onClick = {
                        onSelect(s)
                        open = false
                    },
                )
            }
        }
    }
}

@Composable
private fun SleepButton(endsAt: Long, onSelect: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    // Tick once a second only while a timer is running.
    LaunchedEffect(endsAt) {
        now = System.currentTimeMillis()
        while (now < endsAt) {
            delay(1000)
            now = System.currentTimeMillis()
        }
    }
    val remaining = endsAt - now
    Box {
        OutlinedButton(onClick = { open = true }, contentPadding = PillPadding) {
            Icon(AppIcons.Moon, "Sleep timer", Modifier.size(16.dp))
            Text(if (remaining > 0) formatTime(remaining) else "Off", modifier = Modifier.padding(start = 6.dp))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (remaining > 0) {
                DropdownMenuItem(text = { Text("Cancel timer") }, onClick = {
                    onSelect(0)
                    open = false
                })
            }
            SLEEP_MINUTES.forEach { m ->
                DropdownMenuItem(text = { Text("$m minutes") }, onClick = {
                    onSelect(m)
                    open = false
                })
            }
        }
    }
}
