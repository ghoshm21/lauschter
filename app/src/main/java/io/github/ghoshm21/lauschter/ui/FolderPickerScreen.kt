package io.github.ghoshm21.lauschter.ui

import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.ghoshm21.lauschter.data.NaturalOrder
import io.github.ghoshm21.lauschter.data.isInternalStorage
import io.github.ghoshm21.lauschter.data.storageRoots
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderPickerScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val roots = remember { storageRoots(context) }
    var dir by remember { mutableStateOf(vm.libraryRoot?.let(::File)?.takeIf { it.isDirectory }) }
    // System Back goes up one folder (to the storage list at the top), like the ".." row.
    BackHandler(enabled = dir != null) { dir = dir?.let { parentOf(it, roots) } }
    val current = dir
    // Listing a big folder on an SD card is slow, so do it off the main thread.
    var subfolders by remember(current) { mutableStateOf<List<File>>(emptyList()) }
    LaunchedEffect(current) {
        subfolders = withContext(Dispatchers.IO) {
            current?.listFiles()
                ?.filter { it.isDirectory && !it.name.startsWith(".") }
                ?.sortedWith(compareBy(NaturalOrder) { it.name })
                .orEmpty()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Audiobook folder") },
                navigationIcon = {
                    if (vm.canGoBack()) {
                        IconButton(onClick = vm::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Cancel") }
                    }
                },
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Column(Modifier.navigationBarsPadding().padding(12.dp)) {
                    if (current != null) {
                        Text(
                            current.path,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Button(
                            onClick = { vm.chooseLibraryRoot(current.path) },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        ) { Text("Use this folder") }
                    } else {
                        Text(
                            "Pick the folder that holds your categories (e.g. Sherlock Holmes), each with one folder per story.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    DeviceLine()
                }
            }
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding)) {
            if (current == null) {
                items(roots) { root ->
                    FolderRow(
                        name = if (isInternalStorage(root)) "Internal storage" else "SD card (${root.name})",
                        detail = root.path,
                    ) { dir = root }
                }
            } else {
                item {
                    FolderRow(name = "..", detail = "Up one level") {
                        dir = parentOf(current, roots)
                    }
                }
                items(subfolders) { folder -> FolderRow(name = folder.name, detail = null) { dir = folder } }
            }
        }
    }
}

@Composable
private fun FolderRow(name: String, detail: String?, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = detail?.let { { Text(it) } },
        modifier = Modifier.clickable(onClick = onClick),
    )
    HorizontalDivider()
}

/** Shows what the player reports about itself; handy when first sideloading onto a new device. */
@Composable
private fun DeviceLine() {
    val config = LocalConfiguration.current
    Text(
        "${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})" +
            " · ${config.screenWidthDp}×${config.screenHeightDp} dp",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp),
    )
}

/** One folder up; null (the storage list) when [dir] is a storage root. */
private fun parentOf(dir: File, roots: List<File>): File? =
    if (roots.any { it.canonicalPath == dir.canonicalPath }) null else dir.parentFile
