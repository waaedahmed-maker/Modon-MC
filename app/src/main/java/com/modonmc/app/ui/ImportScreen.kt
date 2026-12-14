package com.modonmc.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.modonmc.app.R
import com.modonmc.app.data.HandoffResult
import com.modonmc.app.data.ImportError
import com.modonmc.app.data.PackContent
import com.modonmc.app.data.PackItem
import com.modonmc.app.data.PackRequest
import com.modonmc.app.ui.theme.ModonMonoFamily
import com.modonmc.app.ui.theme.ModonSemantic

sealed class ImportUiState {
    object Idle : ImportUiState()
    object Copying : ImportUiState()

    data class Success(
        val item: PackItem,
        val handoff: HandoffResult,
        val request: PackRequest,
        val mismatch: Boolean
    ) : ImportUiState()

    data class Failure(val error: ImportError) : ImportUiState()
}

@Composable
fun ImportScreen(
    state: ImportUiState,
    onPick: (PackRequest) -> Unit,
    onOpen: (PackItem) -> Unit,
    onReset: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenHeader(title = stringResource(R.string.import_title))

        SectionCard {
            Text(
                text = stringResource(R.string.import_pick_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.import_pick_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )

            // Two separate entry points: an add-on, or a resource pack on its
            // own. The button only sets the expectation; the file is routed to
            // Minecraft by what its manifest actually contains.
            PillButton(
                text = stringResource(R.string.action_add_addon),
                onClick = { onPick(PackRequest.ADDON) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp)
            )
            Text(
                text = stringResource(R.string.import_addon_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(top = 6.dp)
            )

            PillButton(
                text = stringResource(R.string.action_add_resource),
                onClick = { onPick(PackRequest.RESOURCE) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
            )
            Text(
                text = stringResource(R.string.import_resource_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(top = 6.dp)
            )

            PillOutlinedButton(
                text = stringResource(R.string.action_add_world),
                onClick = { onPick(PackRequest.WORLD) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
            )
            Text(
                text = stringResource(R.string.import_world_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(top = 6.dp)
            )

            Text(
                text = stringResource(R.string.import_supported),
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = ModonMonoFamily),
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(top = 16.dp)
            )
        }

        when (state) {
            is ImportUiState.Idle -> Unit

            is ImportUiState.Copying -> SectionCard {
                Text(
                    text = stringResource(R.string.import_copying),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                )
            }

            is ImportUiState.Failure -> ResultCard(tone = ResultTone.ERROR) {
                Text(
                    text = stringResource(R.string.import_failed_title),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = when (state.error) {
                        ImportError.WRONG_TYPE -> stringResource(R.string.error_wrong_type)
                        ImportError.COPY_FAILED -> stringResource(R.string.error_copy_failed)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 4.dp)
                )
                PillButton(
                    text = stringResource(R.string.action_import_another),
                    onClick = onReset,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }

            is ImportUiState.Success -> when (state.handoff) {
                is HandoffResult.Launched -> ResultCard(tone = ResultTone.SUCCESS) {
                    Text(
                        text = stringResource(R.string.import_success_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = stringResource(R.string.import_success_body),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    if (state.mismatch) {
                        Text(
                            text = mismatchMessage(state.item),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    Text(
                        text = state.item.fileName,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = ModonMonoFamily),
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    PillOutlinedButton(
                        text = stringResource(R.string.action_import_another),
                        onClick = onReset,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }

                is HandoffResult.NotInstalled -> ResultCard(tone = ResultTone.WARNING) {
                    Text(
                        text = stringResource(R.string.error_no_minecraft_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = stringResource(R.string.error_no_minecraft_body),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    PillOutlinedButton(
                        text = stringResource(R.string.action_import_another),
                        onClick = onReset,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }

                is HandoffResult.NoHandler -> ResultCard(tone = ResultTone.WARNING) {
                    Text(
                        text = stringResource(R.string.error_no_handler_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = stringResource(R.string.error_no_handler_body),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    PillButton(
                        text = stringResource(R.string.action_open_in_minecraft),
                        onClick = { onOpen(state.item) },
                        modifier = Modifier.padding(top = 12.dp)
                    )
                    PillOutlinedButton(
                        text = stringResource(R.string.action_import_another),
                        onClick = onReset,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                is HandoffResult.FileMissing -> ResultCard(tone = ResultTone.WARNING) {
                    Text(
                        text = stringResource(R.string.import_saved_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = stringResource(R.string.library_missing_file),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    PillOutlinedButton(
                        text = stringResource(R.string.action_import_another),
                        onClick = onReset,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }

                is HandoffResult.Failed -> ResultCard(tone = ResultTone.WARNING) {
                    Text(
                        text = stringResource(R.string.import_saved_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = stringResource(R.string.error_launch_failed),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    if (state.mismatch) {
                        Text(
                            text = mismatchMessage(state.item),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    PillButton(
                        text = stringResource(R.string.action_open_in_minecraft),
                        onClick = { onOpen(state.item) },
                        modifier = Modifier.padding(top = 12.dp)
                    )
                    PillOutlinedButton(
                        text = stringResource(R.string.action_import_another),
                        onClick = onReset,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        }
    }
}

/** A note, never a block: the pack was still handed to Minecraft. */
@Composable
private fun mismatchMessage(item: PackItem): String = stringResource(
    when (item.content) {
        PackContent.RESOURCE -> R.string.import_mismatch_resource
        PackContent.WORLD -> R.string.import_mismatch_world
        else -> R.string.import_mismatch_addon
    }
)

private enum class ResultTone { SUCCESS, WARNING, ERROR }

@Composable
private fun ResultCard(tone: ResultTone, content: @Composable () -> Unit) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val container = when (tone) {
        ResultTone.SUCCESS -> if (dark) ModonSemantic.OnSuccessContainer else ModonSemantic.SuccessContainer
        ResultTone.WARNING -> if (dark) ModonSemantic.OnWarningContainer else ModonSemantic.WarningContainer
        ResultTone.ERROR -> MaterialTheme.colorScheme.errorContainer
    }
    val contentColor = when (tone) {
        ResultTone.SUCCESS -> if (dark) ModonSemantic.SuccessContainer else ModonSemantic.OnSuccessContainer
        ResultTone.WARNING -> if (dark) ModonSemantic.WarningContainer else ModonSemantic.OnWarningContainer
        ResultTone.ERROR -> MaterialTheme.colorScheme.onErrorContainer
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = container,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            Column(modifier = Modifier.padding(16.dp)) {
                content()
            }
        }
    }
}
