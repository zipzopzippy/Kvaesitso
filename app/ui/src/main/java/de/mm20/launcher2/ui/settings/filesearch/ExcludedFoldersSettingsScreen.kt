package de.mm20.launcher2.ui.settings.filesearch

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import de.mm20.launcher2.ui.R
import de.mm20.launcher2.ui.component.DismissableBottomSheet
import de.mm20.launcher2.ui.component.preferences.Preference
import de.mm20.launcher2.ui.component.preferences.PreferenceCategory
import de.mm20.launcher2.ui.component.preferences.PreferenceScreen
import kotlinx.serialization.Serializable
import java.io.File

@Serializable
data object ExcludedFoldersSettingsRoute : NavKey

@Composable
fun ExcludedFoldersSettingsScreen() {
    val viewModel: ExcludedFoldersSettingsScreenVM = viewModel()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    var showPicker by rememberSaveable { mutableStateOf(false) }

    PreferenceScreen(title = stringResource(R.string.preference_search_excluded_folders)) {
        val items = folders ?: return@PreferenceScreen
        item {
            PreferenceCategory {
                if (items.isEmpty()) {
                    Preference(
                        title = stringResource(R.string.excluded_folders_empty),
                        enabled = false,
                    )
                }
                for (folder in items) {
                    Preference(
                        title = folder.substringAfterLast('/'),
                        summary = if (folder.startsWith('/')) folder
                        else "${stringResource(R.string.storage_internal)}/$folder",
                        icon = R.drawable.folder_24px,
                        controls = {
                            IconButton(onClick = { viewModel.remove(folder) }) {
                                Icon(
                                    painterResource(R.drawable.delete_24px),
                                    stringResource(R.string.excluded_folders_remove),
                                )
                            }
                        }
                    )
                }
            }
        }
        item {
            PreferenceCategory {
                Preference(
                    title = stringResource(R.string.excluded_folders_add),
                    icon = R.drawable.add_24px,
                    onClick = { showPicker = true },
                )
            }
        }
    }

    DismissableBottomSheet(
        expanded = showPicker,
        onDismissRequest = { showPicker = false },
    ) {
        FolderPicker(
            viewModel = viewModel,
            onSelect = {
                viewModel.exclude(it)
                showPicker = false
            }
        )
    }
}

/**
 * The system's folder picker can't be used here, it refuses to select some folders (e.g. Download
 * and Android/data).
 */
@Composable
private fun FolderPicker(
    viewModel: ExcludedFoldersSettingsScreenVM,
    onSelect: (File) -> Unit,
) {
    val context = LocalContext.current
    val storages = remember { viewModel.getStorages(context) }

    // Null for the list of storages
    var folder by remember { mutableStateOf(storages.singleOrNull()) }
    var subfolders by remember { mutableStateOf<List<File>?>(null) }

    LaunchedEffect(folder) {
        subfolders = null
        subfolders = folder?.let { viewModel.getSubfolders(it) } ?: storages
    }

    val current = folder
    val isStorage = current in storages
    val canGoUp = current != null && !(isStorage && storages.size == 1)
    val goUp = { folder = if (isStorage) null else current?.parentFile }

    BackHandler(canGoUp) { goUp() }

    Column(modifier = Modifier.padding(16.dp)) {
        Row(
            modifier = Modifier.padding(start = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                when {
                    current == null -> stringResource(R.string.excluded_folders_add)
                    viewModel.isInternalStorage(current) -> stringResource(R.string.storage_internal)
                    else -> current.name
                },
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            // At the top, because the sheet is only half expanded at first
            Button(
                // Excluding all of the internal storage is what the local files switch is for
                enabled = current != null && !viewModel.isInternalStorage(current),
                onClick = { current?.let(onSelect) },
            ) {
                Text(stringResource(R.string.excluded_folders_exclude_this))
            }
        }
        LazyColumn(modifier = Modifier.fillMaxWidth().height(400.dp)) {
            if (canGoUp) {
                item(key = "..") {
                    Preference(
                        title = "..",
                        icon = R.drawable.arrow_back_24px,
                        onClick = goUp,
                        containerColor = Color.Transparent,
                    )
                }
            }
            if (subfolders?.isEmpty() == true) {
                item {
                    Preference(
                        title = stringResource(R.string.excluded_folders_no_subfolders),
                        enabled = false,
                        containerColor = Color.Transparent,
                    )
                }
            }
            items(subfolders ?: emptyList(), key = { it.path }) {
                Preference(
                    title = if (viewModel.isInternalStorage(it)) stringResource(R.string.storage_internal)
                    else it.name,
                    icon = R.drawable.folder_24px,
                    onClick = { folder = it },
                    containerColor = Color.Transparent,
                )
            }
        }
    }
}
