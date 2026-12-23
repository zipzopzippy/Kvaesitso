package de.mm20.launcher2.preferences.search

import de.mm20.launcher2.preferences.LauncherDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

data class FavoritesSettingsData(
    val columns: Int,
    val frequentlyUsed: Boolean,
    val frequentlyUsedRows: Int,
    val manuallySortedInSearch: Boolean,
)

class FavoritesSettings internal constructor(
    private val dataStore: LauncherDataStore,
) : Flow<FavoritesSettingsData> by (dataStore.data.map {
    FavoritesSettingsData(
        columns = it.gridColumnCount,
        frequentlyUsed = it.favoritesFrequentlyUsed,
        frequentlyUsedRows = it.favoritesFrequentlyUsedRows,
        manuallySortedInSearch = it.favoritesManuallySortedInSearch,
    )
}.distinctUntilChanged()) {

    val showEditButton
        get() = dataStore.data.map { it.favoritesEditButton }.distinctUntilChanged()

    fun setShowEditButton(showEditButton: Boolean) {
        dataStore.update { it.copy(favoritesEditButton = showEditButton) }
    }

    /**
     * Whether manually sorted pinned items are shown in the favorites above the app grid.
     */
    val manuallySortedInSearch: Flow<Boolean>
        get() = dataStore.data.map { it.favoritesManuallySortedInSearch }.distinctUntilChanged()

    fun setManuallySortedInSearch(manuallySortedInSearch: Boolean) {
        dataStore.update { it.copy(favoritesManuallySortedInSearch = manuallySortedInSearch) }
    }

    val frequentlyUsed: Flow<Boolean>
        get() = dataStore.data.map { it.favoritesFrequentlyUsed }.distinctUntilChanged()

    fun setFrequentlyUsed(frequentlyUsed: Boolean) {
        dataStore.update { it.copy(favoritesFrequentlyUsed = frequentlyUsed) }
    }

    val frequentlyUsedRows: Flow<Int>
        get() = dataStore.data.map { it.favoritesFrequentlyUsedRows }.distinctUntilChanged()

    fun setFrequentlyUsedRows(frequentlyUsedRows: Int) {
        dataStore.update { it.copy(favoritesFrequentlyUsedRows = frequentlyUsedRows) }
    }

    /**
     * Keys of the apps that must not be suggested as frequently used
     */
    val frequentlyUsedExcluded: Flow<Set<String>>
        get() = dataStore.data.map { it.favoritesFrequentlyUsedExcluded }.distinctUntilChanged()

    fun setFrequentlyUsedExcluded(key: String, excluded: Boolean) {
        dataStore.update {
            it.copy(
                favoritesFrequentlyUsedExcluded = if (excluded) {
                    it.favoritesFrequentlyUsedExcluded + key
                } else {
                    it.favoritesFrequentlyUsedExcluded - key
                }
            )
        }
    }

    val compactTags: Flow<Boolean>
        get() = dataStore.data.map { it.favoritesCompactTags }.distinctUntilChanged()

    fun setCompactTags(compactTags: Boolean) {
        dataStore.update { it.copy(favoritesCompactTags = compactTags) }
    }
}