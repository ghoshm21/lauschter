package io.github.ghoshm21.lauschter.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ghoshm21.lauschter.data.Book
import io.github.ghoshm21.lauschter.data.Category

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: MainViewModel) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Library") },
                actions = {
                    IconButton(onClick = { vm.openSearch() }) { Icon(Icons.Filled.Search, "Search all stories") }
                    IconButton(onClick = vm::scan, enabled = !vm.scanning) {
                        Icon(Icons.Filled.Refresh, "Rescan library")
                    }
                    IconButton(onClick = vm::openSetup) { Icon(AppIcons.Folder, "Change audiobook folder") }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            val library = vm.library
            if (vm.scanning && library != null) LinearProgressIndicator(Modifier.fillMaxWidth())
            when {
                library == null && vm.scanning -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                library == null || library.categories.isEmpty() -> Box(
                    Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "No audiobooks found in\n${vm.libraryRoot}\n\nPut each category in its own folder, " +
                            "and each story in a folder inside it.",
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                else -> LazyVerticalGrid(
                    // As many columns as fit: 2 on the M11S or a phone, more on tablets and in landscape.
                    columns = GridCells.Adaptive(minSize = 150.dp),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // currentBookId (not currentBook(), which reads live player state) keeps the
                    // grid from recomposing on every position tick while playing.
                    vm.currentBookId?.let(vm::book)?.let { book ->
                        sectionLabel("Continue listening")
                        item(span = { GridItemSpan(maxLineSpan) }) { ContinueCard(book, vm) }
                    }
                    sectionLabel("Categories")
                    items(library.categories, key = { it.id }) { category ->
                        CategoryTile(category, vm.categorySummary(category)) { vm.openCategory(category) }
                    }
                }
            }
        }
    }
}

private fun LazyGridScope.sectionLabel(text: String) {
    item(span = { GridItemSpan(maxLineSpan) }) {
        Text(
            text.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            letterSpacing = 0.8.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun ContinueCard(book: Book, vm: MainViewModel) {
    val progress = vm.progressOf(book)
    val category = vm.categoryOf(book)
    val detail = buildList {
        category?.let { add(it.title) }
        if (book.parts.size > 1) add("Part ${(progress?.fileIndex ?: 0) + 1} of ${book.parts.size}")
    }.joinToString(" · ")
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable { vm.resume(book) }
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BookCover(book, Modifier.size(56.dp).clip(RoundedCornerShape(6.dp)), sizePx = 128)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(book.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            LinearProgressIndicator(
                progress = { progress?.let { if (it.finished) 1f else book.fraction(it.fileIndex, it.positionMs) } ?: 0f },
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(3.dp),
                drawStopIndicator = {},
            )
        }
        FilledIconButton(onClick = vm::togglePlay, modifier = Modifier.size(44.dp)) {
            Icon(
                if (vm.player.playing) AppIcons.Pause else AppIcons.Play,
                contentDescription = if (vm.player.playing) "Pause" else "Play",
            )
        }
    }
}

@Composable
private fun CategoryTile(category: Category, summary: String, onClick: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        CategoryCover(category, Modifier.fillMaxWidth().height(96.dp).clip(RoundedCornerShape(8.dp)))
        Column {
            Text(
                category.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
