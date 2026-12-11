package com.unfollowlens.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class GuideStep(
    val number: Int,
    val title: String,
    val menuPath: String?,
    val description: String,
    val tip: String? = null,
    val showOpenInstagramButton: Boolean = false
)

private val beginnerSteps = listOf(
    GuideStep(
        number = 1,
        title = "Open Accounts Center in Instagram",
        menuPath = "Profile → ☰ Menu → Accounts Center",
        description = "Open Instagram, tap your Profile (bottom right), tap the ☰ menu (top right) to open Settings and activity, then tap \"Accounts Center\" at the top.",
        tip = "Can't find it? Type \"Export\" in the Search bar at the top of Settings and activity!",
        showOpenInstagramButton = true
    ),
    GuideStep(
        number = 2,
        title = "Create an Export to Your Device",
        menuPath = "Your information and permissions → Export your information → Create export",
        description = "Tap \"Your information and permissions\" → \"Export your information\" (some accounts say \"Download your information\") → tap \"Create export\" → choose your Instagram profile → tap \"Export to device\"."
    ),
    GuideStep(
        number = 3,
        title = "Select ONLY \"Followers and following\"",
        menuPath = "Customize information → Clear all → Followers and following → Save",
        description = "On the Confirm your export screen, tap \"Customize information\" (or \"Some of your information\"), tap \"Clear all\" at the top, scroll to Connections, check ONLY \"Followers and following\", and tap Save.",
        tip = "Skipping photos, reels, and messages shrinks wait time from hours to ~5–15 minutes!"
    ),
    GuideStep(
        number = 4,
        title = "Set Date Range to \"All time\"",
        menuPath = "Date range → All time → Save  •  Format → JSON or HTML",
        description = "Tap \"Date range\", pick \"All time\", and tap Save (do NOT leave it on \"Last year\" or older followers will be missing). For Format, both JSON (recommended) and HTML work automatically."
    ),
    GuideStep(
        number = 5,
        title = "Start Export & Download the .zip",
        menuPath = "Start export → Enter password → Download (within 4 days)",
        description = "Tap \"Start export\" and enter your Instagram password if asked. When Instagram notifies/emails you (~5–15 mins), return to Export your information, tap \"Download\", and the .zip saves to your Downloads folder."
    ),
    GuideStep(
        number = 6,
        title = "Pick the .zip File Here (Don't Unzip!)",
        menuPath = "Select Downloaded .zip File → Downloads → instagram-....zip",
        description = "Do NOT extract or open the .zip file. Come back to UnfollowLens, tap \"Select Downloaded .zip File\", open your phone's Downloads folder, and tap the downloaded .zip file."
    )
)

@Composable
fun ExportGuideCard(
    onImportZipClick: () -> Unit,
    onOpenInstagramApp: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero CTA Card at the top
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(50)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "100% Offline • No Login Needed • Account Safe",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Text(
                    text = "See Who Doesn't Follow You Back",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = "Already downloaded your Instagram export .zip file? Pick it from your Downloads folder below—supports both JSON and HTML exports.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 20.sp
                )

                Button(
                    onClick = onImportZipClick,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(vertical = 14.dp, horizontal = 18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = AppIcons.FolderZip,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Select Downloaded .zip File",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Beginner Step-by-Step Section Header
        Column(
            modifier = Modifier.padding(horizontal = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "Don't have the .zip file yet?",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Follow these 6 easy steps to get your official file from Instagram:",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        beginnerSteps.forEach { step ->
            StepInstructionCard(
                step = step,
                onOpenInstagramApp = onOpenInstagramApp
            )
        }

        Button(
            onClick = onImportZipClick,
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(vertical = 14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(AppIcons.FolderZip, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(
                text = "I Have My .zip — Import Now",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportGuideSheet(
    onDismiss: () -> Unit,
    onImportZipClick: () -> Unit,
    onOpenInstagramApp: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "How to Get Your Instagram .zip File",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "Beginner-friendly guide — takes ~1 minute to request in Instagram:",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            beginnerSteps.forEach { step ->
                StepInstructionCard(
                    step = step,
                    onOpenInstagramApp = onOpenInstagramApp
                )
            }

            Spacer(Modifier.height(4.dp))

            Button(
                onClick = {
                    onDismiss()
                    onImportZipClick()
                },
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(vertical = 14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(AppIcons.FolderZip, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Select Downloaded .zip File",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun StepInstructionCard(
    step: GuideStep,
    onOpenInstagramApp: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = step.number.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = step.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (step.menuPath != null) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = step.menuPath,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Text(
                text = step.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 20.sp
            )

            if (step.tip != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "Tip: ${step.tip}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            if (step.showOpenInstagramButton) {
                OutlinedButton(
                    onClick = onOpenInstagramApp,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Open Instagram App")
                }
            }
        }
    }
}
