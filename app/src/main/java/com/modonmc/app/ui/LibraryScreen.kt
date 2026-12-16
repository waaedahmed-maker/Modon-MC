package com.modonmc.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.modonmc.app.R
import com.modonmc.app.data.PackContent
import com.modonmc.app.data.PackItem
import com.modonmc.app.data.PackKind
import com.modonmc.app.ui.theme.ModonMonoFamily

@Composable
fun LibraryScreen(
    packs: List<PackItem>,
    missingFiles: Set<String>,
    iconPath: (PackItem) -> String?,
    queuedIds: Set<String>,
    queuedCount: Int,
    onSendNext: () -> Unit,
    onImport: () -> Unit,
    onOpen: (PackItem) -> Unit,
    onDelete: (PackItem) -> Unit,
    onShowHelp: () -> Unit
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
                    title = stringResource(R.string.library_title),
                    modifier = Modifier.weight(1f)
                )
                if (packs.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.library_count, packs.size),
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
                    text = stringResource(R.string.library_info_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.library_info_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
                PillTextButton(
                    text = stringResource(R.string.library_info_action),
                    onClick = onShowHelp
                )
            }
        }

        if (packs.isEmpty()) {
            item {
                EmptyState(
                    title = stringResource(R.string.library_empty_title),
                    body = stringResource(R.string.library_empty_body),
                    actionLabel = stringResource(R.string.action_import_pack),
                    onAction = onImport
                )
            }
        } else {
            items(items = packs, key = { it.id }) { pack ->
                PackRow(
                    pack = pack,
                    fileMissing = pack.id in missingFiles,
                    queued = pack.id in queuedIds,
                    iconPath = iconPath(pack),
                    onOpen = { onOpen(pack) },
                    onDelete = { pendingDelete = pack }
                )
            }
            item {
                PillOutlinedButton(
                    text = stringResource(R.string.action_import_pack),
                    onClick = onImport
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
private fun PackRow(
    pack: PackItem,
    fileMissing: Boolean,
    queued: Boolean,
    iconPath: String?,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    val kindLabel = packLabel(pack)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpen() },
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PackThumbnail(iconPath = iconPath, fallback = kindLabel)

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pack.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = kindLabel + " · " + formatBytes(pack.sizeBytes) + " · " + FormattedDate(pack.importedAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = pack.fileName,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = ModonMonoFamily),
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                // The copy is gone, either because "Clear old files" freed the
                // space or because it was removed elsewhere. The row stays, and
                // says what to do about it.
                if (fileMissing) {
                    Text(
                        text = stringResource(R.string.library_file_cleared),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            StatusChip(
                text = stringResource(
                    when {
                        // Imported in a batch and waiting its turn: the chip
                        // says so instead of the generic "not sent yet".
                        queued -> R.string.status_queued
                        pack.isDelivered -> R.string.status_delivered
                        else -> R.string.status_not_delivered
                    }
                ),
                delivered = pack.isDelivered
            )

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
                            onOpen()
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

/**
 * Labels the row by what the pack's manifest says it holds, and only falls back
 * to the extension when the manifest could not be read.
 */
@Composable
private fun packLabel(pack: PackItem): String = stringResource(
    when (pack.content) {
        PackContent.WORLD -> R.string.type_world
        PackContent.ADDON_BUNDLE -> R.string.type_bundle
        PackContent.BEHAVIOR -> R.string.type_behavior
        PackContent.RESOURCE -> R.string.type_resource
        PackContent.UNKNOWN -> when (pack.kind) {
            PackKind.WORLD -> R.string.type_world
            PackKind.ADDON -> R.string.type_addon
            PackKind.PACK -> R.string.type_pack
        }
    }
)
