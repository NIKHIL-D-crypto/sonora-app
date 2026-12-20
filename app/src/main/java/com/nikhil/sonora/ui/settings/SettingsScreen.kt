package com.nikhil.sonora.ui.settings

import android.content.Context
import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nikhil.sonora.R
import com.nikhil.sonora.domain.AppSettings
import com.nikhil.sonora.domain.FolderSummary
import com.nikhil.sonora.domain.MIN_SONG_SECONDS_OPTIONS
import com.nikhil.sonora.domain.MusicFilter
import com.nikhil.sonora.domain.ThemeMode
import com.nikhil.sonora.domain.isFolderVisible
import com.nikhil.sonora.ui.components.CenteredMessage
import com.nikhil.sonora.ui.components.songCountText

@StringRes
private fun ThemeMode.labelRes(): Int = when (this) {
    ThemeMode.SYSTEM -> R.string.theme_system
    ThemeMode.LIGHT -> R.string.theme_light
    ThemeMode.DARK -> R.string.theme_dark
}

private fun appVersion(context: Context): String =
    try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    } catch (e: Exception) {
        ""
    }

/** The Settings tab: theme, which songs count as music, and which folders are shown. */
@Composable
fun SettingsScreen(
    settings: AppSettings,
    folderCount: Int,
    onThemeMode: (ThemeMode) -> Unit,
    onDynamicColor: (Boolean) -> Unit,
    onMinSongSeconds: (Int) -> Unit,
    onHideRecordings: (Boolean) -> Unit,
    onOpenFolders: () -> Unit,
) {
    val context = LocalContext.current
    val versionName = remember { appVersion(context) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp),
        )

        SectionTitle(stringResource(R.string.settings_appearance))
        ChipRow {
            ThemeMode.entries.forEach { mode ->
                FilterChip(
                    selected = settings.themeMode == mode,
                    onClick = { onThemeMode(mode) },
                    label = { Text(stringResource(mode.labelRes())) },
                )
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SwitchRow(
                title = stringResource(R.string.dynamic_color),
                description = stringResource(R.string.dynamic_color_desc),
                checked = settings.dynamicColor,
                onCheckedChange = onDynamicColor,
            )
        }

        SectionTitle(stringResource(R.string.settings_library))
        Text(
            text = stringResource(R.string.min_length_label),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        ChipRow {
            MIN_SONG_SECONDS_OPTIONS.forEach { seconds ->
                FilterChip(
                    selected = settings.minSongSeconds == seconds,
                    onClick = { onMinSongSeconds(seconds) },
                    label = {
                        Text(
                            if (seconds == 0) {
                                stringResource(R.string.min_length_off)
                            } else {
                                stringResource(R.string.min_length_seconds, seconds)
                            },
                        )
                    },
                )
            }
        }
        SwitchRow(
            title = stringResource(R.string.hide_recordings),
            description = stringResource(R.string.hide_recordings_desc),
            checked = settings.hideRecordings,
            onCheckedChange = onHideRecordings,
        )
        ListItem(
            modifier = Modifier.clickable(onClick = onOpenFolders),
            headlineContent = { Text(stringResource(R.string.music_folders)) },
            supportingContent = {
                Text(
                    text = stringResource(R.string.music_folders_summary, folderCount),
                )
            },
        )

        SectionTitle(stringResource(R.string.settings_about))
        Text(
            text = stringResource(R.string.about_version, versionName),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Text(
            text = stringResource(R.string.about_offline),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 24.dp),
        )
    }
}

/**
 * Every folder that contains music, each with a switch. Folders that look like recordings are
 * off by default (see "Hide recordings"). [onReset] forgets all the choices made here.
 */
@Composable
fun FolderSettingsScreen(
    folders: List<FolderSummary>,
    settings: AppSettings,
    onBack: () -> Unit,
    onSetVisible: (path: String, visible: Boolean) -> Unit,
    onReset: () -> Unit,
) {
    val hasChoices = settings.shownFolders.isNotEmpty() || settings.hiddenFolders.isNotEmpty()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, top = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_back),
                    contentDescription = stringResource(R.string.back),
                )
            }
            Text(
                text = stringResource(R.string.music_folders),
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onReset, enabled = hasChoices) {
                Text(stringResource(R.string.folders_reset))
            }
        }
        Text(
            text = stringResource(R.string.folders_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )

        if (folders.isEmpty()) {
            CenteredMessage(
                title = stringResource(R.string.folders_empty_title),
                body = stringResource(R.string.folders_settings_empty_body),
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(folders, key = { it.path }) { folder ->
                    val visible = isFolderVisible(folder.path, settings)
                    ListItem(
                        modifier = Modifier.clickable { onSetVisible(folder.path, !visible) },
                        headlineContent = {
                            Text(text = folder.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        },
                        supportingContent = {
                            Column {
                                Text(
                                    text = songCountText(folder.songCount) + " · " + folder.path,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (MusicFilter.isRecordingFolder(folder.path)) {
                                    Text(
                                        text = stringResource(R.string.folder_recordings_hint),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        },
                        trailingContent = {
                            Switch(
                                checked = visible,
                                onCheckedChange = { onSetVisible(folder.path, it) },
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 24.dp, end = 16.dp, bottom = 8.dp),
    )
}

@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        content()
    }
}

@Composable
private fun SwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    ListItem(
        modifier = Modifier.clickable { onCheckedChange(!checked) },
        headlineContent = { Text(title) },
        supportingContent = { Text(description) },
        trailingContent = { Switch(checked = checked, onCheckedChange = onCheckedChange) },
    )
}
