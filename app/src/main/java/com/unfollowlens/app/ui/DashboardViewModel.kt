package com.unfollowlens.app.ui

import android.content.ContentResolver
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.unfollowlens.app.data.local.SnapshotEntity
import com.unfollowlens.app.data.parser.ImportError
import com.unfollowlens.app.data.parser.ImportException
import com.unfollowlens.app.data.repository.SnapshotRepository
import com.unfollowlens.app.domain.AccountItem
import com.unfollowlens.app.domain.ComparisonCalculator
import com.unfollowlens.app.domain.DashboardSummary
import com.unfollowlens.app.domain.DashboardTab
import com.unfollowlens.app.domain.SnapshotDiff
import com.unfollowlens.app.domain.SortOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class DiffTab(val label: String) {
    UNFOLLOWERS("New Unfollowers"),
    NEW_FOLLOWERS("New Followers")
}

@Immutable
data class DashboardUiState(
    val isInitialLoading: Boolean = true,
    val isImporting: Boolean = false,
    val snapshots: List<SnapshotEntity> = emptyList(),
    val activeSnapshot: SnapshotEntity? = null,
    val summary: DashboardSummary = DashboardSummary(),
    val selectedTab: DashboardTab = DashboardTab.NOT_FOLLOWING_BACK,
    val searchQuery: String = "",
    val sortOption: SortOption = SortOption.USERNAME_ASC,
    val displayedAccounts: List<AccountItem> = emptyList(),
    val snapshotDiff: SnapshotDiff? = null,
    val importError: ImportError? = null
)

sealed interface UiEvent {
    data class ShowWhitelistSnackbar(val username: String, val whitelisted: Boolean) : UiEvent
    data class ShowMessage(val message: String) : UiEvent
    data class OpenDiffSheet(val initialTab: DiffTab) : UiEvent
}

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class DashboardViewModel(
    private val repository: SnapshotRepository
) : ViewModel() {

    private val selectedSnapshotId = MutableStateFlow<Long?>(null)
    private val selectedTab = MutableStateFlow(DashboardTab.NOT_FOLLOWING_BACK)
    private val rawSearchQuery = MutableStateFlow("")
    private val sortOption = MutableStateFlow(SortOption.USERNAME_ASC)
    private val isImporting = MutableStateFlow(false)
    private val importError = MutableStateFlow<ImportError?>(null)

    private val eventChannel = Channel<UiEvent>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    private val snapshotsFlow = repository.observeSnapshots()
    private val whitelistFlow = repository.observeWhitelist()

    private val activeSnapshotFlow = combine(
        snapshotsFlow,
        selectedSnapshotId
    ) { snapshots, requestedId ->
        if (snapshots.isEmpty()) {
            null
        } else {
            snapshots.firstOrNull { it.id == requestedId } ?: snapshots.first()
        }
    }.distinctUntilChanged()

    private val activeCategorizedFlow = combine(
        activeSnapshotFlow.flatMapLatest { snapshot ->
            if (snapshot == null) flowOf(emptyList())
            else repository.observeAccountsForSnapshot(snapshot.id)
        },
        whitelistFlow
    ) { records, whitelist ->
        ComparisonCalculator.categorize(records, whitelist)
    }.flowOn(Dispatchers.Default)

    private val activeDiffFlow = combine(
        activeSnapshotFlow,
        snapshotsFlow
    ) { active, allSnapshots ->
        active?.id to allSnapshots.size
    }
        .distinctUntilChanged()
        .mapLatest { (activeId, totalCount) ->
            if (activeId == null || totalCount < 2) {
                null
            } else {
                repository.computeDiffAgainstPredecessor(activeId)
            }
        }

    private val debouncedQueryFlow = rawSearchQuery
        .debounce { query -> if (query.isEmpty()) 0L else 90L }
        .distinctUntilChanged()

    private data class FilterState(
        val tab: DashboardTab,
        val query: String,
        val sort: SortOption
    )

    private data class TransientState(
        val isImporting: Boolean,
        val error: ImportError?
    )

    private val filterStateFlow = combine(selectedTab, debouncedQueryFlow, sortOption, ::FilterState)
    private val transientStateFlow = combine(isImporting, importError, ::TransientState)

    val uiState: StateFlow<DashboardUiState> = combine(
        snapshotsFlow,
        activeSnapshotFlow,
        activeCategorizedFlow,
        activeDiffFlow,
        combine(filterStateFlow, transientStateFlow, ::Pair)
    ) { snapshots, activeSnapshot, categorized, diff, (filter, transient) ->
        val displayed = ComparisonCalculator.filterAndSort(
            items = categorized.listForTab(filter.tab),
            tab = filter.tab,
            searchQuery = filter.query,
            sortOption = filter.sort
        )

        DashboardUiState(
            isInitialLoading = false,
            isImporting = transient.isImporting,
            snapshots = snapshots,
            activeSnapshot = activeSnapshot,
            summary = categorized.summary,
            selectedTab = filter.tab,
            searchQuery = filter.query,
            sortOption = filter.sort,
            displayedAccounts = displayed,
            snapshotDiff = diff,
            importError = transient.error
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = DashboardUiState()
        )

    fun importZip(contentResolver: ContentResolver, uri: Uri) {
        if (isImporting.value) return
        viewModelScope.launch {
            isImporting.value = true
            importError.value = null
            try {
                val outcome = repository.importZipUri(contentResolver, uri)
                selectedSnapshotId.value = outcome.snapshot.id
                val diff = outcome.diffFromPrevious
                if (diff != null && (diff.newUnfollowers.isNotEmpty() || diff.newFollowers.isNotEmpty())) {
                    val defaultTab = if (diff.newUnfollowers.isNotEmpty()) {
                        DiffTab.UNFOLLOWERS
                    } else {
                        DiffTab.NEW_FOLLOWERS
                    }
                    eventChannel.send(UiEvent.OpenDiffSheet(defaultTab))
                } else {
                    eventChannel.send(
                        UiEvent.ShowMessage(
                            "Imported ${outcome.snapshot.followingCount} following & ${outcome.snapshot.followersCount} followers."
                        )
                    )
                }
            } catch (e: ImportException) {
                importError.value = e.error
            } catch (_: Exception) {
                importError.value = ImportError.EmptyOrCorruptZip
            } finally {
                isImporting.value = false
            }
        }
    }

    fun selectTab(tab: DashboardTab) {
        selectedTab.value = tab
    }

    fun updateSearchQuery(query: String) {
        rawSearchQuery.value = query
    }

    fun updateSortOption(option: SortOption) {
        sortOption.value = option
    }

    fun selectSnapshot(snapshotId: Long) {
        selectedSnapshotId.value = snapshotId
    }

    fun deleteSnapshot(snapshotId: Long) {
        viewModelScope.launch {
            repository.deleteSnapshot(snapshotId)
            if (selectedSnapshotId.value == snapshotId) {
                selectedSnapshotId.value = null
            }
            eventChannel.send(UiEvent.ShowMessage("Snapshot deleted"))
        }
    }

    fun setWhitelisted(username: String, whitelisted: Boolean, showUndo: Boolean = true) {
        viewModelScope.launch {
            repository.setWhitelisted(username, whitelisted)
            if (showUndo) {
                eventChannel.send(UiEvent.ShowWhitelistSnackbar(username, whitelisted))
            }
        }
    }

    fun dismissImportError() {
        importError.value = null
    }

    class Factory(private val repository: SnapshotRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DashboardViewModel(repository) as T
        }
    }
}
