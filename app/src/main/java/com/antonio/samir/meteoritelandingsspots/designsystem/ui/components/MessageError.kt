package com.antonio.samir.meteoritelandingsspots.designsystem.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.antonio.samir.meteoritelandingsspots.R
import com.antonio.samir.meteoritelandingsspots.designsystem.ui.theme.MeteoriteLandingsTheme

const val TAG_ERROR_MESSAGE = "error_message"
const val TAG_ERROR_ACTION = "error_action"
const val TAG_EMPTY_STATE = "empty_state"

/**
 * Something went wrong. Shows the "Oops…" heading, [message], and — when both [actionLabel] and
 * [onAction] are given — a button to recover, so the user is not left on a dead end.
 */
@Composable
fun MessageError(
    @StringRes message: Int,
    modifier: Modifier = Modifier,
    @StringRes actionLabel: Int? = null,
    onAction: (() -> Unit)? = null,
) = CenteredMessage(
    title = stringResource(id = R.string.error_title),
    message = stringResource(id = message),
    modifier = modifier.testTag(TAG_ERROR_MESSAGE),
    actionLabel = actionLabel?.let { stringResource(id = it) },
    onAction = onAction,
)

/**
 * Nothing to show, which is not an error: no "Oops…" heading. Used for an empty search, where the
 * error heading above "No results found" read as if the search itself had failed.
 */
@Composable
fun EmptyState(
    @StringRes message: Int,
    modifier: Modifier = Modifier,
) = CenteredMessage(
    title = null,
    message = stringResource(id = message),
    modifier = modifier.testTag(TAG_EMPTY_STATE),
)

@Composable
private fun CenteredMessage(
    title: String?,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        // Note the absence of fillMaxSize() here: it used to be applied *after* the caller's
        // modifier, which silently overrode whatever size the caller asked for.
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (title != null) {
            Text(
                text = title,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .semantics { heading() }
                    .padding(bottom = 8.dp),
            )
        }
        Text(
            text = message,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (actionLabel != null && onAction != null) {
            Button(
                onClick = onAction,
                modifier = Modifier
                    .padding(top = 16.dp)
                    .testTag(TAG_ERROR_ACTION),
            ) {
                Text(actionLabel)
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun MessageErrorPreview() {
    MeteoriteLandingsTheme {
        MessageError(message = R.string.general_error)
    }
}

@PreviewLightDark
@Composable
private fun MessageErrorWithActionPreview() {
    MeteoriteLandingsTheme {
        MessageError(
            message = R.string.general_error,
            actionLabel = R.string.retry,
            onAction = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun EmptyStatePreview() {
    MeteoriteLandingsTheme {
        EmptyState(message = R.string.no_result_found)
    }
}
