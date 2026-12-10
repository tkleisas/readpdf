package com.tkleisas.readpdf.feature.reader

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

@Composable
internal fun SelectionToolbar(
    hasText: Boolean,
    onCopy: () -> Unit,
    onSelectAll: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.testTag("reader_selection_toolbar"),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = onCopy,
                enabled = hasText,
                modifier = Modifier.testTag("reader_selection_copy"),
            ) {
                Text(stringResource(R.string.reader_copy))
            }
            TextButton(
                onClick = onSelectAll,
                modifier = Modifier.testTag("reader_selection_all"),
            ) {
                Text(stringResource(R.string.reader_select_all))
            }
            TextButton(
                onClick = onDone,
                modifier = Modifier.testTag("reader_selection_done"),
            ) {
                Text(stringResource(R.string.reader_done))
            }
        }
    }
}

