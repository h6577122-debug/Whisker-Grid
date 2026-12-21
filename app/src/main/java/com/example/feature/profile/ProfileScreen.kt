package com.example.feature.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.CatStickerBadge
import com.example.core.designsystem.FramedAvatarSticker
import com.example.core.designsystem.WarmGridAtmosphere
import com.example.core.designsystem.YarnBadge
import com.example.core.designsystem.frameBackgroundColors
import com.example.core.designsystem.frameBorderColor
import com.example.core.model.AvatarFrame
import com.example.core.model.CatSticker
import com.example.core.model.PlayerProfile
import com.example.ui.theme.WhiskerTheme

private val COZY_TITLES = listOf(
    "Puzzle Purrer",
    "Nap Captain",
    "Clue Whisperer",
    "Tea & Tiles",
    "Whisker Pro",
    "Boss Catcher"
)

@Composable
fun ProfileScreen(
    profile: PlayerProfile,
    reduceMotion: Boolean = false,
    onSelectOrBuySticker: (CatSticker) -> Unit,
    onSelectOrBuyFrame: (AvatarFrame) -> Unit,
    onUpdateIdentity: (displayName: String, title: String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showRenameDialog by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        WarmGridAtmosphere(
            accentColor = MaterialTheme.colorScheme.primary,
            secondaryColor = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.fillMaxSize().alpha(0.75f)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("profile_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back)
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.profile_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        YarnBadge(tint = WhiskerTheme.boardColors.yarnAccent, size = 17.dp)
                        Text(
                            text = profile.yarn.toString(),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            // Live Profile Preview Hero Card
            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FramedAvatarSticker(
                        sticker = profile.equippedSticker,
                        frame = profile.equippedFrame,
                        size = 116.dp,
                        animateIdle = true,
                        reduceMotion = reduceMotion
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable { showRenameDialog = true }
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                            .testTag("profile_edit_name_button")
                    ) {
                        Text(
                            text = profile.displayName,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.profile_edit_name_cd),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = profile.playerTitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        ProfileStatPill(stringResource(R.string.profile_stat_cleared), profile.totalLevelsWon.toString())
                        ProfileStatPill(stringResource(R.string.profile_stat_paws), profile.totalPaws.toString())
                        ProfileStatPill(stringResource(R.string.profile_stat_cats), profile.totalCatsFound.toString())
                        ProfileStatPill(stringResource(R.string.profile_stat_stickers), "${profile.ownedStickers.size}/${CatSticker.entries.size}")
                    }
                }
            }

            // Bio Title Selector Strip
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.profile_cozy_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    COZY_TITLES.forEach { titleOption ->
                        val selected = profile.playerTitle == titleOption
                        FilterChip(
                            selected = selected,
                            onClick = { onUpdateIdentity(profile.displayName, titleOption) },
                            label = { Text(titleOption, style = MaterialTheme.typography.labelMedium) },
                            modifier = Modifier.testTag("title_chip_${titleOption.lowercase().replace(' ', '_').replace("&", "and")}")
                        )
                    }
                }
            }

            // Avatar Frame Selector
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.profile_sticker_frame),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AvatarFrame.entries.forEach { frame ->
                        val owned = frame.id in profile.ownedFrames
                        val equipped = profile.equippedFrame == frame
                        val (topBg, _) = frameBackgroundColors(frame)
                        val border = frameBorderColor(frame)

                        Surface(
                            onClick = { onSelectOrBuyFrame(frame) },
                            shape = RoundedCornerShape(18.dp),
                            color = if (equipped) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = if (equipped) 2.dp else 1.dp,
                                color = if (equipped) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.testTag("frame_option_${frame.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = topBg,
                                    border = BorderStroke(3.dp, border),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    if (equipped) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = stringResource(R.string.profile_equipped_frame_cd),
                                                tint = border,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = frame.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (!owned) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        YarnBadge(tint = WhiskerTheme.boardColors.yarnAccent, size = 10.dp)
                                        Text(
                                            text = frame.costYarn.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                } else {
                                    Text(
                                        text = stringResource(
                                            if (equipped) R.string.profile_frame_active else R.string.profile_frame_owned
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (equipped) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Die-Cut Cat Avatar Stickers Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.profile_cat_stickers),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${profile.ownedStickers.size}/${CatSticker.entries.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            CatSticker.entries.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    pair.forEach { sticker ->
                        val owned = sticker.id in profile.ownedStickers
                        val equipped = profile.equippedSticker == sticker
                        val canAfford = profile.yarn >= sticker.costYarn

                        Card(
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (equipped) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.50f)
                                } else MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(
                                width = if (equipped) 2.dp else 1.dp,
                                color = if (equipped) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = if (equipped) 3.dp else 1.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sticker_card_${sticker.id}")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(84.dp)
                                        .background(
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CatStickerBadge(
                                        sticker = sticker,
                                        size = 76.dp,
                                        animateIdle = equipped,
                                        reduceMotion = reduceMotion
                                    )
                                }

                                Text(
                                    text = sticker.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = sticker.tagline,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Spacer(Modifier.height(2.dp))

                                when {
                                    equipped -> {
                                        OutlinedButton(
                                            onClick = {},
                                            enabled = false,
                                            shape = RoundedCornerShape(14.dp),
                                            contentPadding = PaddingValues(vertical = 8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(stringResource(R.string.shop_equipped))
                                        }
                                    }
                                    owned -> {
                                        OutlinedButton(
                                            onClick = { onSelectOrBuySticker(sticker) },
                                            shape = RoundedCornerShape(14.dp),
                                            contentPadding = PaddingValues(vertical = 8.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("equip_sticker_${sticker.id}")
                                        ) {
                                            Text(stringResource(R.string.shop_equip))
                                        }
                                    }
                                    else -> {
                                        Button(
                                            onClick = { onSelectOrBuySticker(sticker) },
                                            enabled = canAfford,
                                            shape = RoundedCornerShape(14.dp),
                                            contentPadding = PaddingValues(vertical = 8.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("buy_sticker_${sticker.id}")
                                        ) {
                                            YarnBadge(tint = MaterialTheme.colorScheme.onPrimary, size = 14.dp)
                                            Spacer(Modifier.width(5.dp))
                                            Text(sticker.costYarn.toString())
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }

    if (showRenameDialog) {
        var nameInput by remember(profile.displayName) { mutableStateOf(profile.displayName) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text(stringResource(R.string.profile_rename_title)) },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { if (it.length <= 18) nameInput = it },
                    label = { Text(stringResource(R.string.profile_display_name_label)) },
                    singleLine = true,
                    supportingText = { Text("${nameInput.length}/18") },
                    modifier = Modifier.testTag("profile_name_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateIdentity(nameInput, profile.playerTitle)
                        showRenameDialog = false
                    },
                    modifier = Modifier.testTag("profile_name_save_button")
                ) {
                    Text(stringResource(R.string.profile_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text(stringResource(R.string.profile_cancel))
                }
            }
        )
    }
}

@Composable
private fun ProfileStatPill(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
