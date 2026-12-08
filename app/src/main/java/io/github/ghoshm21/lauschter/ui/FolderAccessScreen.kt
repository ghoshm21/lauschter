package io.github.ghoshm21.lauschter.ui

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp

/**
 * Android 11+: the audiobook folder is chosen in Android's own folder picker. The app then keeps
 * read access to that folder (and everything inside it) without any storage permission.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderAccessScreen(vm: MainViewModel) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) vm.chooseLibraryTree(uri)
    }
    val hadFolder = vm.libraryRoot != null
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
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "Choose the folder that holds your categories (for example Sherlock Holmes), " +
                    "each with one folder per story.",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.widthIn(max = 480.dp),
            )
            Text(
                "Lauschter only reads this folder. It needs no other access to your files.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.widthIn(max = 480.dp),
            )
            if (hadFolder && vm.needsFolderAccess()) {
                Text(
                    "Access to the folder ${vm.libraryRoot} was lost. Please choose it again; your bookmarks are kept.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.widthIn(max = 480.dp),
                )
            }
            Button(onClick = { picker.launch(null) }, modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth()) {
                Text(if (hadFolder) "Choose another folder" else "Choose folder")
            }
            val config = LocalConfiguration.current
            Text(
                "${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})" +
                    " · ${config.screenWidthDp}×${config.screenHeightDp} dp",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
