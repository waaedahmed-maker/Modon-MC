package com.modonmc.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.modonmc.app.R
import com.modonmc.app.data.PackItem
import com.modonmc.app.ui.theme.ModonMonoFamily

/**
 * The Worlds tab.
 *
 * Worlds are their own section rather than rows in the pack list, because they
 * are a different thing: one file that is a whole save, not a pack that is
 * enabled inside one.
 *
 * What this list can hold is bounded by Android, and the screen says so instead
 * of pretending otherwise: the game keeps its worlds under
 * `Android/data/com.mojang.minecraftpe`, which Android 11 and later blocks every
 * app from reading, so only worlds imported or downloaded through this app can
 * be listed, described and copied out.
 */
@Composable
fun WorldsScreen(
    worlds: List<PackItem>,
    selected: PackItem?,
    missingFiles: Set<String>,
    exportingId: String?,
    iconPath: (PackItem) -> String?,
    queuedIds: Set<String>,
    queuedCount: Int,
    onSendNext: () -> Unit,
    onSelect: (PackItem?) -> Unit,
    onOpen: (PackItem) -> Unit,
    onExport: (PackItem) -> Unit,
    onDelete: (PackItem) -> Unit,
    onImport: () -> Unit
) {
    if (selected != null) {
        WorldDetail(
            world = selected,
            fileMissing = selected.id in missingFiles,
            exporting = exportingId == selected.id,
            iconPath = iconPath(selected),
            onBack = { onSelect(null) },
            onOpen = { onOpen(selected) },
            onExport = { onExport(selected) },
            onDelete = { onDelete(selected) }
        )
    } else {
        WorldList(
            worlds = worlds,
            missingFiles = missingFiles,
            iconPath = iconPath,
            queuedIds = queuedIds,
            queuedCount = queuedCount,
            onSendNext = onSendNext,
            onSelect = onSelect,
            onOpen = onOpen,
            onDelete = onDelete,
            onImport = onImport
        )
    }
}

@Composable
private fun WorldList(
    worlds: List<PackItem>,
    missingFiles: Set<String>,
    iconPath: (PackItem) -> String?,
    queuedIds: Set<String>,
    queuedCount: Int,
    onSendNext: () -> Unit,
    onSelect: (PackItem) -> Unit,
    onOpen: (PackItem) -> Unit,
    onDelete: (PackItem) -> Unit,
    onImport: () -> Unit
) {
    var pendingDelete by remember { mutableStateOf<PackItem?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ScreenHeader(
                    title = stringResource(R.string.worlds_title),
                    modifier = Modifier.weight(1f)
                )
                if (worlds.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.worlds_count, worlds.size),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        item {
            QueueBanner(count = queuedCount, onSendNext = onSendNext)
        }

        item {
            SectionCard {
                Text(
                    text = stringResource(R.string.worlds_info_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.worlds_info_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }

        if (worlds.isEmpty()) {
            item {
                EmptyState(
                    title = stringResource(R.string.worlds_empty_title),
                    body = stringResource(R.string.worlds_empty_body),
                    actionLabel = stringResource(R.string.action_add_world),
                    onAction = onImport
                )
            }
        } else {
            items(items = worlds, key = { it.id }) { world ->
                WorldRow(
                    world = world,
                    fileMissing = world.id in missingFiles,
                    queued = world.id in queuedIds,
                    iconPath = iconPath(world),
                    onOpenDetail = { onSelect(world) },
                    onOpenGame = { onOpen(world) },
                    onDelete = { pendingDelete = world }
                )
            }
        }
    }

    val toDelete = pendingDelete
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.delete_title), style = MaterialTheme.typography.titleLarge) },
            text = { Text(stringResource(R.string.delete_body), style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    onDelete(toDelete)
                }) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun WorldRow(
    world: PackItem,
    fileMissing: Boolean,
    queued: Boolean,
    iconPath: String?,
    onOpenDetail: () -> Unit,
    onOpenGame: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenDetail() },
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PackThumbnail(
                iconPath = iconPath,
                fallback = stringResource(R.string.type_world)
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = world.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatBytes(world.sizeBytes) + " · " + FormattedDate(world.importedAt) +
                        " · " + stringResource(R.string.worlds_files, world.entryCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = world.fileName,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = ModonMonoFamily),
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (fileMissing) {
                    Text(
                        text = stringResource(R.string.library_file_cleared),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else if (queued) {
                    Text(
                        text = stringResource(R.string.status_queued),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = stringResource(R.string.cd_more),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.library_menu_open)) },
                        onClick = {
                            menuOpen = false
                            onOpenGame()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.worlds_details)) },
                        onClick = {
                            menuOpen = false
                            onOpenDetail()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.library_menu_delete)) },
                        onClick = {
                            menuOpen = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

/** One world: what it is, what is inside it, and the way to get a copy out. */
@Composable
private fun WorldDetail(
    world: PackItem,
    fileMissing: Boolean,
    exporting: Boolean,
    iconPath: String?,
    onBack: () -> Unit,
    onOpen: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit
) {
    var confirmDelete by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.worlds_back),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = stringResource(R.string.world_detail_title),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        SectionCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PackThumbnail(
                    iconPath = iconPath,
                    fallback = stringResource(R.string.type_world)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = world.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = world.fileName,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = ModonMonoFamily),
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }

            Column(modifier = Modifier.padding(top = 8.dp)) {
                KeyValueRow(
                    label = stringResource(R.string.world_detail_name),
                    value = world.levelName ?: stringResource(R.string.world_detail_unknown)
                )
                KeyValueRow(
                    label = stringResource(R.string.world_detail_size),
                    value = formatBytes(world.sizeBytes)
                )
                KeyValueRow(
                    label = stringResource(R.string.world_detail_added),
                    value = FormattedDate(world.importedAt)
                )
                KeyValueRow(
                    label = stringResource(R.string.world_detail_files),
                    value = if (world.entryCount > 0) {
                        world.entryCount.toString()
                    } else {
                        stringResource(R.string.world_detail_unknown)
                    }
                )
                KeyValueRow(
                    label = stringResource(R.string.world_detail_status),
                    value = stringResource(
                        if (world.isDelivered) R.string.status_delivered else R.string.status_not_delivered
                    )
                )
            }

            if (fileMissing) {
                Text(
                    text = stringResource(R.string.library_file_cleared),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }

        SectionCard {
            Text(
                text = stringResource(R.string.world_export_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.world_export_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
            PillButton(
                text = if (exporting) {
                    stringResource(R.string.action_exporting)
                } else {
                    stringResource(R.string.action_export_world)
                },
                onClick = onExport,
                enabled = !exporting && !fileMissing,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
            )
        }

        PillOutlinedButton(
            text = stringResource(R.string.action_open_in_minecraft),
            onClick = onOpen,
            modifier = Modifier.fillMaxWidth()
        )
        PillOutlinedButton(
            text = stringResource(R.string.action_delete_from_library),
            onClick = { confirmDelete = true },
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_title), style = MaterialTheme.typography.titleLarge) },
            text = { Text(stringResource(R.string.delete_body), style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete()
                }) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}
