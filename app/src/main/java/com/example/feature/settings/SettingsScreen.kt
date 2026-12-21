package com.example.feature.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.core.common.CampaignCatalog
import com.example.core.common.LocaleHelper
import com.example.core.model.PlayerProfile
import com.example.core.model.SettingsState
import com.example.core.model.ThemePreference
import com.example.data.ads.AdEntitlementState
import com.example.data.stats.LevelStatEntity

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: SettingsState,
    profile: PlayerProfile,
    avgWinMs: Long,
    recentStats: List<LevelStatEntity>,
    onUpdateSettings: ((SettingsState) -> SettingsState) -> Unit,
    onResetInstallId: () -> Unit,
    onOpenPrivacyOptions: () -> Unit,
    onBack: () -> Unit,
    adEntitlement: AdEntitlementState = AdEntitlementState(),
    onToggleNotifications: (Boolean) -> Unit = { enabled ->
        onUpdateSettings { it.copy(notificationsEnabled = enabled) }
    },
    onSelectLanguage: (String) -> Unit = { tag ->
        onUpdateSettings { it.copy(preferredLanguage = tag) }
    },
    onNotificationPermissionDenied: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showPrivacyDialog by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    val privacyUrl = stringResource(R.string.settings_privacy_url)
    val context = LocalContext.current

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onToggleNotifications(true)
        } else {
            onToggleNotifications(false)
            onNotificationPermissionDenied()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back)
                    )
                }
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // Lifetime Stats Card (Room-backed)
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.settings_stats_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatTile(stringResource(R.string.settings_stat_cleared), profile.totalLevelsWon.toString())
                        StatTile(stringResource(R.string.settings_stat_cats), profile.totalCatsFound.toString())
                        StatTile(stringResource(R.string.settings_stat_streak), profile.bestWinStreak.toString())
                        StatTile(
                            stringResource(R.string.settings_stat_avg_time),
                            if (avgWinMs > 0) CampaignCatalog.formatDuration(avgWinMs) else "—"
                        )
                    }
                    if (recentStats.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = stringResource(R.string.settings_recent_boards),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        recentStats.take(4).forEach { entry ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                val boardTitle = when {
                                    entry.campaignNumber > 0 -> stringResource(R.string.game_level_title, entry.campaignNumber)
                                    entry.mode == "DAILY" -> stringResource(R.string.game_daily_title)
                                    entry.mode == "ZEN" -> stringResource(R.string.game_zen_title)
                                    else -> entry.mode
                                }
                                Text(
                                    text = boardTitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (entry.won) {
                                        stringResource(
                                            R.string.settings_recent_paws_format,
                                            entry.paws,
                                            CampaignCatalog.formatDuration(entry.durationMs)
                                        )
                                    } else stringResource(R.string.settings_recent_retry),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (entry.won) MaterialTheme.colorScheme.secondary
                                    else MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }

            // Feedback & Reminders Section
            SettingsSectionCard(title = stringResource(R.string.settings_audio_haptics)) {
                ToggleRow(
                    title = stringResource(R.string.settings_sound),
                    subtitle = stringResource(R.string.settings_sound_desc),
                    checked = settings.soundEnabled,
                    testTag = "toggle_sound",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(soundEnabled = v) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ToggleRow(
                    title = stringResource(R.string.settings_music),
                    subtitle = stringResource(R.string.settings_music_desc),
                    checked = settings.musicEnabled,
                    testTag = "toggle_music",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(musicEnabled = v) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ToggleRow(
                    title = stringResource(R.string.settings_haptics),
                    subtitle = stringResource(R.string.settings_haptics_desc),
                    checked = settings.hapticsEnabled,
                    testTag = "toggle_haptics",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(hapticsEnabled = v) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ToggleRow(
                    title = stringResource(R.string.settings_notifications),
                    subtitle = stringResource(R.string.settings_notifications_desc),
                    checked = settings.notificationsEnabled,
                    testTag = "toggle_notifications",
                    onCheckedChange = { enable ->
                        if (!enable) {
                            onToggleNotifications(false)
                        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                onToggleNotifications(true)
                            } else {
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        } else {
                            onToggleNotifications(true)
                        }
                    }
                )
            }

            // Accessibility, Theme & Language
            SettingsSectionCard(title = stringResource(R.string.settings_accessibility)) {
                Text(
                    text = stringResource(R.string.settings_dark_mode),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(8.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    ThemePreference.entries.forEachIndexed { idx, pref ->
                        val themeLabel = when (pref) {
                            ThemePreference.SYSTEM -> stringResource(R.string.settings_theme_system)
                            ThemePreference.LIGHT -> stringResource(R.string.settings_theme_light)
                            ThemePreference.DARK -> stringResource(R.string.settings_theme_dark)
                        }
                        SegmentedButton(
                            selected = settings.themePreference == pref,
                            onClick = { onUpdateSettings { it.copy(themePreference = pref) } },
                            shape = SegmentedButtonDefaults.itemShape(idx, ThemePreference.entries.size),
                            label = { Text(themeLabel, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.settings_language),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.settings_language_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val activeTag = LocaleHelper.normalizeTag(settings.preferredLanguage)
                    LocaleHelper.SUPPORTED_LANGUAGES.forEach { option ->
                        val label = if (option.tag.isEmpty()) {
                            stringResource(R.string.settings_language_system)
                        } else option.nativeLabel
                        val chipTag = "lang_chip_${option.tag.ifEmpty { "system" }}"
                        FilterChip(
                            selected = activeTag == option.tag,
                            onClick = { onSelectLanguage(option.tag) },
                            label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                            modifier = Modifier.testTag(chipTag)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ToggleRow(
                    title = stringResource(R.string.settings_color_blind),
                    subtitle = stringResource(R.string.settings_color_blind_desc),
                    checked = settings.colorBlindMode,
                    testTag = "toggle_color_blind",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(colorBlindMode = v) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ToggleRow(
                    title = stringResource(R.string.settings_reduce_motion),
                    subtitle = stringResource(R.string.settings_reduce_motion_desc),
                    checked = settings.reduceMotion,
                    testTag = "toggle_reduce_motion",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(reduceMotion = v) } }
                )
            }

            // Privacy & Data (Zero IAP — ads-only + UMP Privacy Options + Privacy Policy summary)
            SettingsSectionCard(title = stringResource(R.string.settings_privacy_section)) {
                ToggleRow(
                    title = stringResource(R.string.settings_consent_ads),
                    subtitle = stringResource(R.string.settings_consent_desc),
                    checked = settings.consentAds,
                    testTag = "toggle_consent_ads",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(consentAds = v) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ToggleRow(
                    title = stringResource(R.string.settings_consent_analytics),
                    subtitle = stringResource(R.string.settings_consent_analytics_desc),
                    checked = settings.consentAnalytics,
                    testTag = "toggle_consent_analytics",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(consentAnalytics = v) } }
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenPrivacyOptions,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_privacy_options_button")
                    ) {
                        Text(
                            text = stringResource(R.string.settings_privacy_options),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    OutlinedButton(
                        onClick = onResetInstallId,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_reset_id_button")
                    ) {
                        Text(
                            text = stringResource(R.string.settings_reset_install_id),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                TextButton(
                    onClick = { showPrivacyDialog = true },
                    modifier = Modifier.testTag("settings_privacy_summary_button")
                ) {
                    Text(stringResource(R.string.settings_privacy_summary))
                }
                if (settings.installId.isNotBlank()) {
                    Text(
                        text = stringResource(R.string.settings_local_id_format, settings.installId.take(8)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!adEntitlement.adsRemoved && !adEntitlement.billingAvailable) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.settings_remove_ads_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = stringResource(R.string.settings_version),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 16.dp)
            )
        }
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text(stringResource(R.string.settings_privacy_summary)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.settings_privacy_summary_body),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = stringResource(R.string.settings_privacy_terms_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = privacyUrl,
                        style = MaterialTheme.typography.labelSmall.copy(textDecoration = TextDecoration.Underline),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { runCatching { uriHandler.openUri(privacyUrl) } }
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { runCatching { uriHandler.openUri(privacyUrl) } },
                    modifier = Modifier.testTag("settings_privacy_open_url_button")
                ) {
                    Text(stringResource(R.string.settings_privacy_read_online))
                }
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) {
                    Text(stringResource(R.string.game_ok))
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun StatTile(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
