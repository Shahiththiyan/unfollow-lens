package com.unfollowlens.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.unfollowlens.app.domain.DiffAccountItem
import com.unfollowlens.app.domain.SnapshotDiff
import com.unfollowlens.app.ui.DiffTab

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiffBottomSheet(
    diff: SnapshotDiff,
    initialTab: DiffTab,
    onDismiss: () -> Unit,
    onOpenInstagramProfile: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Text(
                    text = "Follower Changes",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "Compared with snapshot from ${diff.formattedPreviousFullTimestamp}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(12.dp))

            PrimaryTabRow(
                selectedTabIndex = selectedTab.ordinal,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Tab(
                    selected = selectedTab == DiffTab.UNFOLLOWERS,
                    onClick = { selectedTab = DiffTab.UNFOLLOWERS },
                    text = {
                        Text("Unfollowed (${diff.newUnfollowers.size})")
                    }
                )
                Tab(
                    selected = selectedTab == DiffTab.NEW_FOLLOWERS,
                    onClick = { selectedTab = DiffTab.NEW_FOLLOWERS },
                    text = {
                        Text("New Followers (${diff.newFollowers.size})")
                    }
                )
            }

            val itemsToShow = when (selectedTab) {
                DiffTab.UNFOLLOWERS -> diff.newUnfollowers
                DiffTab.NEW_FOLLOWERS -> diff.newFollowers
            }

            if (itemsToShow.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (selectedTab == DiffTab.UNFOLLOWERS) {
                            "No one unfollowed you since the previous snapshot."
                        } else {
                            "No new followers since the previous snapshot."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                ) {
                    items(
                        items = itemsToShow,
                        key = { it.username },
                        contentType = { "diff_row" }
                    ) { item ->
                        DiffAccountRow(
                            item = item,
                            isUnfollowerTab = selectedTab == DiffTab.UNFOLLOWERS,
                            onClick = { onOpenInstagramProfile(item.username) }
                        )
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(start = 72.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiffAccountRow(
    item: DiffAccountItem,
    isUnfollowerTab: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val bgColor = if (isUnfollowerTab) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.tertiaryContainer
        }
        val contentColor = if (isUnfollowerTab) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onTertiaryContainer
        }

        Box(
            modifier = Modifier
                .size(40.dp)
                .background(bgColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = item.avatarInitial,
                style = MaterialTheme.typography.titleMedium,
                color = contentColor,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "@${item.username}",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            val statusLabel = when {
                isUnfollowerTab && item.isCurrentlyFollowing -> "You still follow them"
                isUnfollowerTab -> "You don't follow them"
                item.isCurrentlyFollowing -> "Mutual (you follow back)"
                else -> "Fan (you don't follow back)"
            }
            val subtitle = if (item.formattedDate != null) {
                if (isUnfollowerTab) "$statusLabel • Was following since ${item.formattedDate}"
                else "$statusLabel • Followed ${item.formattedDate}"
            } else {
                statusLabel
            }

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.width(8.dp))

        Icon(
            imageVector = AppIcons.OpenInNew,
            contentDescription = "Open in Instagram",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
    }
}
