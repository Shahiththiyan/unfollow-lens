package com.unfollowlens.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.unfollowlens.app.data.parser.ImportError
import com.unfollowlens.app.domain.AccountItem
import com.unfollowlens.app.domain.DashboardSummary
import com.unfollowlens.app.domain.DashboardTab
import com.unfollowlens.app.domain.SnapshotDiff
import com.unfollowlens.app.domain.SortOption
import com.unfollowlens.app.ui.components.AppIcons
import com.unfollowlens.app.ui.components.DateFormatters
import com.unfollowlens.app.ui.components.DiffBottomSheet
import com.unfollowlens.app.ui.components.ExportGuideCard
import com.unfollowlens.app.ui.components.ExportGuideSheet
import com.unfollowlens.app.ui.components.SnapshotHistorySheet
import kotlinx.coroutines.flow.Flow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    events: Flow<UiEvent>,
    onImportZipClick: () -> Unit,
    onSelectTab: (DashboardTab) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSortOptionChange: (SortOption) -> Unit,
    onSelectSnapshot: (Long) -> Unit,
    onDeleteSnapshot: (Long) -> Unit,
    onToggleWhitelist: (username: String, whitelisted: Boolean, showUndo: Boolean) -> Unit,
    onDismissError: () -> Unit,
    onOpenInstagramProfile: (String) -> Unit,
    onOpenInstagramApp: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var showGuideSheet by rememberSaveable { mutableStateOf(false) }
    var showHistorySheet by rememberSaveable { mutableStateOf(false) }
    var activeDiffSheetTab by rememberSaveable { mutableStateOf<DiffTab?>(null) }

    // Instant local search input so typing is 0ms lag-free
    var localSearchText by rememberSaveable { mutableStateOf(uiState.searchQuery) }

    LaunchedEffect(events) {
        events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(event.message)
                }
                is UiEvent.ShowWhitelistSnackbar -> {
                    val label = if (event.whitelisted) {
                        "Moved @${event.username} to Ignored"
                    } else {
                        "Restored @${event.username}"
                    }
                    val result = snackbarHostState.showSnackbar(
                        message = label,
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        onToggleWhitelist(event.username, !event.whitelisted, false)
                    }
                }
                is UiEvent.OpenDiffSheet -> {
                    activeDiffSheetTab = event.initialTab
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "UnfollowLens",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                        val active = uiState.activeSnapshot
                        if (active != null) {
                            val formattedDate = remember(active.importedAtMillis) {
                                DateFormatters.formatShortSnapshotDate(active.importedAtMillis)
                            }
                            Surface(
                                onClick = { showHistorySheet = true },
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = formattedDate,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                },
                actions = {
                    if (uiState.snapshots.isNotEmpty()) {
                        IconButton(onClick = { showHistorySheet = true }) {
                            Icon(
                                imageVector = AppIcons.History,
                                contentDescription = "Snapshot History"
                            )
                        }
                        FilledTonalIconButton(
                            onClick = onImportZipClick,
                            enabled = !uiState.isImporting
                        ) {
                            Icon(
                                imageVector = AppIcons.FolderZip,
                                contentDescription = "Import .zip"
                            )
                        }
                    }
                    IconButton(onClick = { showGuideSheet = true }) {
                        Icon(
                            imageVector = AppIcons.HelpOutline,
                            contentDescription = "How to Export from Instagram"
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (uiState.isImporting) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "Analyzing Instagram .zip locally on your phone…",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            when {
                uiState.isInitialLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                uiState.activeSnapshot == null -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        item(key = "welcome_guide") {
                            ExportGuideCard(
                                onImportZipClick = onImportZipClick,
                                onOpenInstagramApp = onOpenInstagramApp
                            )
                        }
                    }
                }

                else -> {
                    val listState = rememberLazyListState()

                    // Fixed, ultra-clean Top Tabs + Single-Line Search & Sort Strip (no stickyHeader jank!)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                    ) {
                        DashboardTabsRow(
                            selectedTab = uiState.selectedTab,
                            summary = uiState.summary,
                            onSelectTab = onSelectTab
                        )
                        CompactSearchAndSortRow(
                            searchQuery = localSearchText,
                            sortOption = uiState.sortOption,
                            onSearchQueryChange = { newText ->
                                localSearchText = newText
                                onSearchQueryChange(newText)
                            },
                            onSortOptionChange = onSortOptionChange
                        )
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                    }

                    // Pure, lightweight 120fps LazyColumn
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        if (localSearchText.isBlank()) {
                            item(key = "bento_overview", contentType = "overview") {
                                BentoOverviewSection(
                                    summary = uiState.summary,
                                    diff = uiState.snapshotDiff,
                                    snapshotCount = uiState.snapshots.size,
                                    onHeroClick = { onSelectTab(DashboardTab.NOT_FOLLOWING_BACK) },
                                    onOpenDiffTab = { tab -> activeDiffSheetTab = tab },
                                    onOpenHistory = { showHistorySheet = true },
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                                )
                            }
                        }

                        if (uiState.displayedAccounts.isEmpty()) {
                            item(key = "empty_state", contentType = "empty") {
                                EmptyTabMessage(
                                    tab = uiState.selectedTab,
                                    hasSearchQuery = localSearchText.isNotBlank()
                                )
                            }
                        } else {
                            items(
                                items = uiState.displayedAccounts,
                                key = { item -> item.username },
                                contentType = { "account_row" }
                            ) { item ->
                                val onRowClick = remember(item.username) {
                                    { onOpenInstagramProfile(item.username) }
                                }
                                val onWhitelistClick = remember(item.username, item.isWhitelisted) {
                                    { onToggleWhitelist(item.username, !item.isWhitelisted, true) }
                                }
                                FastAccountRow(
                                    item = item,
                                    selectedTab = uiState.selectedTab,
                                    onRowClick = onRowClick,
                                    onToggleWhitelist = onWhitelistClick
                                )
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                    modifier = Modifier.padding(start = 70.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showGuideSheet) {
        ExportGuideSheet(
            onDismiss = { showGuideSheet = false },
            onImportZipClick = onImportZipClick,
            onOpenInstagramApp = onOpenInstagramApp
        )
    }

    if (showHistorySheet) {
        SnapshotHistorySheet(
            snapshots = uiState.snapshots,
            activeSnapshotId = uiState.activeSnapshot?.id,
            onSelectSnapshot = onSelectSnapshot,
            onDeleteSnapshot = onDeleteSnapshot,
            onImportNewClick = onImportZipClick,
            onDismiss = { showHistorySheet = false }
        )
    }

    val diffTabToShow = activeDiffSheetTab
    val currentDiff = uiState.snapshotDiff
    if (diffTabToShow != null && currentDiff != null) {
        DiffBottomSheet(
            diff = currentDiff,
            initialTab = diffTabToShow,
            onDismiss = { activeDiffSheetTab = null },
            onOpenInstagramProfile = onOpenInstagramProfile
        )
    }

    val error = uiState.importError
    if (error != null) {
        ImportErrorDialog(
            error = error,
            onDismiss = onDismissError,
            onShowChecklist = {
                onDismissError()
                showGuideSheet = true
            }
        )
    }
}

@Composable
private fun BentoOverviewSection(
    summary: DashboardSummary,
    diff: SnapshotDiff?,
    snapshotCount: Int,
    onHeroClick: () -> Unit,
    onOpenDiffTab: (DiffTab) -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Hero Card: Not Following Back
        Card(
            onClick = onHeroClick,
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Not Following Back",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold
                    )
                    val subtitle = if (summary.hiddenByWhitelistCount > 0) {
                        "Tap any account below to open in Instagram (${summary.hiddenByWhitelistCount} ignored)"
                    } else {
                        "Tap any account below to review or unfollow in Instagram"
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = summary.notFollowingBackCount.toString(),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        // Compact 4-column Stat Strip
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp, horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CompactStatColumn("Following", summary.totalFollowing, Modifier.weight(1f))
                CompactStatColumn("Followers", summary.totalFollowers, Modifier.weight(1f))
                CompactStatColumn("Mutuals", summary.mutualsCount, Modifier.weight(1f))
                CompactStatColumn("Fans", summary.fansCount, Modifier.weight(1f))
            }
        }

        // Snapshot Diff Strip (when >= 2 snapshots exist)
        if (diff != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Card(
                    onClick = { onOpenDiffTab(DiffTab.UNFOLLOWERS) },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = AppIcons.PersonRemove,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "${diff.newUnfollowers.size} Unfollowed",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "Since ${diff.formattedPreviousDate}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                            )
                        }
                    }
                }

                Card(
                    onClick = { onOpenDiffTab(DiffTab.NEW_FOLLOWERS) },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = AppIcons.PersonAdd,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "+${diff.newFollowers.size} New",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                text = "Since ${diff.formattedPreviousDate}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            }
        } else if (snapshotCount == 1) {
            Text(
                text = "Tip: Import a newer .zip later to see New Unfollowers & New Followers.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .clickable(onClick = onOpenHistory)
                    .padding(horizontal = 4.dp)
            )
        }
    }
}

@Composable
private fun CompactStatColumn(
    label: String,
    value: Int,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DashboardTabsRow(
    selectedTab: DashboardTab,
    summary: DashboardSummary,
    onSelectTab: (DashboardTab) -> Unit
) {
    PrimaryScrollableTabRow(
        selectedTabIndex = selectedTab.ordinal,
        containerColor = MaterialTheme.colorScheme.surface,
        edgePadding = 12.dp,
        divider = {}
    ) {
        DashboardTab.entries.forEach { tab ->
            val count = when (tab) {
                DashboardTab.NOT_FOLLOWING_BACK -> summary.notFollowingBackCount
                DashboardTab.FANS -> summary.fansCount
                DashboardTab.MUTUALS -> summary.mutualsCount
                DashboardTab.WHITELIST -> summary.whitelistCount
            }
            val isSelected = selectedTab == tab
            Tab(
                selected = isSelected,
                onClick = { onSelectTab(tab) },
                text = {
                    Text(
                        text = "${tab.label} ($count)",
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            )
        }
    }
}

@Composable
private fun CompactSearchAndSortRow(
    searchQuery: String,
    sortOption: SortOption,
    onSearchQueryChange: (String) -> Unit,
    onSortOptionChange: (SortOption) -> Unit
) {
    var sortMenuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Lightweight pill search bar using BasicTextField (faster & much sleeker than OutlinedTextField)
        Row(
            modifier = Modifier
                .weight(1f)
                .height(40.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (searchQuery.isEmpty()) {
                    Text(
                        text = "Search @username…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (searchQuery.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .clickable { onSearchQueryChange("") },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Clear,
                        contentDescription = "Clear search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Compact Sort Pill Button
        Box {
            Row(
                modifier = Modifier
                    .height(40.dp)
                    .clip(RoundedCornerShape(50))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(50))
                    .clickable { sortMenuExpanded = true }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = AppIcons.Sort,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = sortOption.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }

            DropdownMenu(
                expanded = sortMenuExpanded,
                onDismissRequest = { sortMenuExpanded = false }
            ) {
                SortOption.entries.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.label) },
                        leadingIcon = {
                            if (option == sortOption) {
                                Icon(Icons.Outlined.Check, contentDescription = null)
                            }
                        },
                        onClick = {
                            onSortOptionChange(option)
                            sortMenuExpanded = false
                        }
                    )
                }
            }
        }
    }
}

/**
 * Ultra-lightweight account row with zero Surface nesting or runtime date parsing for 120Hz scrolling.
 */
@Composable
private fun FastAccountRow(
    item: AccountItem,
    selectedTab: DashboardTab,
    onRowClick: () -> Unit,
    onToggleWhitelist: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onRowClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = item.avatarInitial,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "@${item.username}",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item.subtitleForTab(selectedTab),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (selectedTab == DashboardTab.NOT_FOLLOWING_BACK || selectedTab == DashboardTab.WHITELIST) {
            IconButton(
                onClick = onToggleWhitelist,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = if (item.isWhitelisted) {
                        AppIcons.Restore
                    } else {
                        AppIcons.VisibilityOff
                    },
                    contentDescription = if (item.isWhitelisted) {
                        "Restore from Ignored"
                    } else {
                        "Ignore / Whitelist account"
                    },
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(Modifier.width(4.dp))
        }

        Icon(
            imageVector = AppIcons.OpenInNew,
            contentDescription = "Open in Instagram",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun EmptyTabMessage(
    tab: DashboardTab,
    hasSearchQuery: Boolean
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        contentAlignment = Alignment.Center
    ) {
        val text = if (hasSearchQuery) {
            "No matching @usernames in ${tab.label}."
        } else {
            when (tab) {
                DashboardTab.NOT_FOLLOWING_BACK -> "Everyone you follow follows you back (or is in your Ignored list)!"
                DashboardTab.FANS -> "No fans found—you follow back all of your followers."
                DashboardTab.MUTUALS -> "No mutual accounts in this snapshot."
                DashboardTab.WHITELIST -> "No ignored accounts yet.\nTap the eye-slash icon next to any brand or celebrity in 'Not Following' to hide them."
            }
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ImportErrorDialog(
    error: ImportError,
    onDismiss: () -> Unit,
    onShowChecklist: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(error.title, fontWeight = FontWeight.Bold) },
        text = { Text(error.message) },
        confirmButton = {
            TextButton(onClick = onShowChecklist) {
                Text("Step-by-Step Guide")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
