package io.github.ghoshm21.lauschter.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.ghoshm21.lauschter.data.Book

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryScreen(vm: MainViewModel, categoryId: String) {
    val category = vm.category(categoryId)
    if (category == null) {
        // The folder disappeared in a rescan.
        LaunchedEffect(categoryId) { vm.back() }
        return
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(category.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            vm.categorySummary(category),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = vm::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to library") }
                },
                actions = {
                    IconButton(onClick = { vm.openSearch(category) }) {
                        Icon(Icons.Filled.Search, "Search in ${category.title}")
                    }
                },
            )
        },
        bottomBar = { vm.currentBook()?.let { MiniPlayer(it, vm) } },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), state = rememberListPosition(vm, "category:$categoryId")) {
            items(category.books, key = { it.id }) { book ->
                BookRow(book, vm.bookStatus(book), isCurrent = book.id == vm.currentBookId) { vm.openBook(book) }
            }
        }
    }
}

@Composable
internal fun BookRow(book: Book, status: BookStatus, isCurrent: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (isCurrent) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BookCover(book, Modifier.size(48.dp).clip(RoundedCornerShape(6.dp)), sizePx = 128)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                book.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (status.finished) Icon(Icons.Filled.Check, null, Modifier.size(14.dp), tint = DoneGreen)
                Text(status.text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (status.fraction != null && !status.finished) {
                LinearProgressIndicator(
                    progress = { status.fraction },
                    modifier = Modifier.fillMaxWidth().padding(top = 3.dp).height(3.dp),
                    drawStopIndicator = {},
                )
            }
        }
    }
}

@Composable
fun MiniPlayer(book: Book, vm: MainViewModel) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { if (vm.player.bookId == book.id) vm.showPlayer() else vm.openBook(book) }
                .navigationBarsPadding()
                .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BookCover(book, Modifier.size(40.dp).clip(RoundedCornerShape(4.dp)), sizePx = 128, fontSize = MaterialTheme.typography.bodyMedium.fontSize)
            Column(Modifier.weight(1f)) {
                Text(book.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val part = vm.player.fileTitle.takeIf { vm.player.bookId == book.id }
                if (!part.isNullOrEmpty()) {
                    Text(
                        "%02d · %s".format(vm.player.fileIndex + 1, part),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = vm::togglePlay) {
                Icon(
                    if (vm.player.playing) AppIcons.Pause else AppIcons.Play,
                    contentDescription = if (vm.player.playing) "Pause" else "Play",
                    modifier = Modifier.size(28.dp),
                )
            }
        }
    }
}
