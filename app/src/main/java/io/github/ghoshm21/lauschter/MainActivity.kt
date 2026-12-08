package io.github.ghoshm21.lauschter

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.ghoshm21.lauschter.ui.AppTheme
import io.github.ghoshm21.lauschter.ui.FolderPickerScreen
import io.github.ghoshm21.lauschter.ui.BookScreen
import io.github.ghoshm21.lauschter.ui.CategoryScreen
import io.github.ghoshm21.lauschter.ui.HomeScreen
import io.github.ghoshm21.lauschter.ui.MainViewModel
import io.github.ghoshm21.lauschter.ui.PlayerScreen
import io.github.ghoshm21.lauschter.ui.Route
import io.github.ghoshm21.lauschter.ui.SearchScreen
import io.github.ghoshm21.lauschter.ui.FolderAccessScreen
import io.github.ghoshm21.lauschter.data.CoverLoader
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CoverLoader.init(this)
        // Draw behind the system bars (forced on Android 15+); the app is always dark, so light bar icons.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            AppTheme {
                Surface(Modifier.fillMaxSize()) { App() }
            }
        }
    }
}

/**
 * Android 10 and older read the library by path and need the storage permission. Android 11+ reads it
 * through the folder picker's grant and needs no storage permission at all.
 */
private val usesFolderPicker: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

private fun permissionsToRequest(): Array<String> = arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)

private fun hasStorageAccess(context: Context): Boolean =
    usesFolderPicker ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

@Composable
private fun App(vm: MainViewModel = viewModel()) {
    val context = LocalContext.current
    var hasAccess by remember { mutableStateOf(hasStorageAccess(context)) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { hasAccess = hasStorageAccess(context) }

    LaunchedEffect(Unit) { if (!hasAccess) launcher.launch(permissionsToRequest()) }
    // Android 13+: ask once to show the playback notification (playback works either way).
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    // Re-check after the user returns from the system settings screen.
    LifecycleResumeEffect(Unit) {
        hasAccess = hasStorageAccess(context)
        onPauseOrDispose { }
    }
    LaunchedEffect(hasAccess) { if (hasAccess) vm.onStorageAccessGranted() }

    if (!hasAccess) {
        PermissionScreen(
            onRequest = { launcher.launch(permissionsToRequest()) },
            onOpenSettings = {
                context.startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null),
                    ),
                )
            },
        )
    } else {
        BackHandler(enabled = vm.canGoBack()) { vm.back() }
        when (val route = vm.route) {
            Route.Home -> HomeScreen(vm)
            is Route.CategoryPage -> CategoryScreen(vm, route.id)
            is Route.BookPage -> BookScreen(vm, route.id)
            Route.NowPlaying -> PlayerScreen(vm)
            is Route.SearchPage -> SearchScreen(vm, route.categoryId)
            Route.Setup -> if (usesFolderPicker) FolderAccessScreen(vm) else FolderPickerScreen(vm)
        }
    }
}

@Composable
private fun PermissionScreen(onRequest: () -> Unit, onOpenSettings: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "This player needs access to your audio files to find your audiobooks.",
            textAlign = TextAlign.Center,
        )
        Button(onClick = onRequest) { Text("Allow access") }
        OutlinedButton(onClick = onOpenSettings) { Text("Open app settings") }
    }
}
