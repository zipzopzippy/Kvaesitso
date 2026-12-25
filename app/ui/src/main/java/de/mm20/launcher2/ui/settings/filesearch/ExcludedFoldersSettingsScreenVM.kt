package de.mm20.launcher2.ui.settings.filesearch

import android.content.Context
import android.os.Environment
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.mm20.launcher2.preferences.search.FileSearchSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.io.File

class ExcludedFoldersSettingsScreenVM : ViewModel(), KoinComponent {
    private val fileSearchSettings: FileSearchSettings by inject()

    private val internalStorage = Environment.getExternalStorageDirectory()

    val folders = fileSearchSettings.excludedFolders
        .map { it.sortedWith(String.CASE_INSENSITIVE_ORDER) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)

    /**
     * The internal storage, followed by any SD cards and USB drives
     */
    fun getStorages(context: Context): List<File> {
        return listOf(internalStorage) + context.getExternalFilesDirs(null)
            .filterNotNull()
            .map { File(it.path.substringBefore("/Android/")) }
            .filter { it != internalStorage }
    }

    fun isInternalStorage(folder: File) = folder == internalStorage

    suspend fun getSubfolders(folder: File): List<File> = withContext(Dispatchers.IO) {
        folder.listFiles { it -> it.isDirectory && !it.isHidden }
            ?.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
            ?: emptyList()
    }

    fun exclude(folder: File) {
        val path = if (folder.startsWith(internalStorage)) {
            folder.relativeTo(internalStorage).path
        } else {
            folder.path
        }
        fileSearchSettings.setFolderExcluded(path, true)
    }

    fun remove(folder: String) {
        fileSearchSettings.setFolderExcluded(folder, false)
    }
}
