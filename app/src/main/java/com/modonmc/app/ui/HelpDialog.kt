package com.modonmc.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.modonmc.app.R

@Composable
fun HelpDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.help_title), style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HelpBlock(
                    title = stringResource(R.string.help_intro_title),
                    body = stringResource(R.string.help_intro_body)
                )
                HelpBlock(
                    title = stringResource(R.string.help_no_folder_title),
                    body = stringResource(R.string.help_no_folder_body)
                )
                HelpBlock(
                    title = stringResource(R.string.help_library_title),
                    body = stringResource(R.string.help_library_body)
                )
                HelpBlock(
                    title = stringResource(R.string.help_link_title),
                    body = stringResource(R.string.help_link_body)
                )
                Text(
                    text = stringResource(R.string.help_steps_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                StepRow(number = 1, text = stringResource(R.string.help_step_1))
                StepRow(number = 2, text = stringResource(R.string.help_step_2))
                StepRow(number = 3, text = stringResource(R.string.help_step_3))
                StepRow(number = 4, text = stringResource(R.string.help_step_4))
                Text(
                    text = stringResource(R.string.help_footer),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}

@Composable
private fun HelpBlock(title: String, body: String) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

@Composable
private fun StepRow(number: Int, text: String) {
    Column {
        Text(
            text = number.toString() + ".",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
