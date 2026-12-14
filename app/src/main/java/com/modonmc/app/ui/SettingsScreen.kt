package com.modonmc.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.modonmc.app.BuildConfig
import com.modonmc.app.R
import com.modonmc.app.data.SettingsStore
import com.modonmc.app.ui.theme.ModonMonoFamily

const val REPO_URL = "https://github.com/waaedahmed-maker/Modon-MC"

@Composable
fun SettingsScreen(
    language: String,
    theme: String,
    storageBytes: Long,
    storageFiles: Int,
    onLanguageChange: (String) -> Unit,
    onThemeChange: (String) -> Unit,
    onClearFiles: () -> Unit,
    onShowHelp: () -> Unit,
    onOpenRepo: () -> Unit
) {
    var confirmClear by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenHeader(title = stringResource(R.string.settings_title))

        SectionCard {
            Text(
                text = stringResource(R.string.settings_language),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            ChoiceRow(
                options = listOf(
                    SettingsStore.SYSTEM to stringResource(R.string.settings_system),
                    SettingsStore.ARABIC to stringResource(R.string.settings_arabic),
                    SettingsStore.ENGLISH to stringResource(R.string.settings_english)
                ),
                selected = language,
                onSelect = onLanguageChange,
                modifier = Modifier.padding(top = 12.dp)
            )
        }

        SectionCard {
            Text(
                text = stringResource(R.string.settings_theme),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            ChoiceRow(
                options = listOf(
                    SettingsStore.SYSTEM to stringResource(R.string.settings_system),
                    SettingsStore.LIGHT to stringResource(R.string.settings_light),
                    SettingsStore.DARK to stringResource(R.string.settings_dark)
                ),
                selected = theme,
                onSelect = onThemeChange,
                modifier = Modifier.padding(top = 12.dp)
            )
        }

        SectionCard {
            Text(
                text = stringResource(R.string.settings_storage_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.settings_storage_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
            Text(
                text = if (storageFiles > 0) {
                    stringResource(R.string.settings_storage_used, formatBytes(storageBytes), storageFiles)
                } else {
                    stringResource(R.string.settings_storage_empty)
                },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 12.dp)
            )
            PillOutlinedButton(
                text = stringResource(R.string.action_clear_old_files),
                onClick = { confirmClear = true },
                modifier = Modifier.padding(top = 12.dp)
            )
        }

        SectionCard {
            Text(
                text = stringResource(R.string.settings_how_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.settings_how_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
            PillTextButton(
                text = stringResource(R.string.library_info_action),
                onClick = onShowHelp
            )
        }

        SectionCard {
            Text(
                text = stringResource(R.string.settings_about_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            KeyValueRow(
                label = stringResource(R.string.app_name),
                value = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenRepo() }
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.settings_repo),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.repo_url_display),
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = ModonMonoFamily),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            KeyValueRow(
                label = stringResource(R.string.settings_license),
                value = stringResource(R.string.license_name)
            )
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.clear_title), style = MaterialTheme.typography.titleLarge) },
            text = { Text(stringResource(R.string.clear_body), style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    onClearFiles()
                }) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun ChoiceRow(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { option ->
            ChoiceChip(
                label = option.second,
                selected = option.first == selected,
                onClick = { onSelect(option.first) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(CircleShape)
            .clickable { onClick() },
        shape = CircleShape,
        color = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        }
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp)
        )
    }
}
