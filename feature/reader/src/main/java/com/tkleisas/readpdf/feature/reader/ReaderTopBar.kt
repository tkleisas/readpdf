package com.tkleisas.readpdf.feature.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tkleisas.readpdf.core.data.model.ReaderMode
import com.tkleisas.readpdf.core.data.model.ReaderSettings

@Composable
internal fun ReaderTopBar(
    title: String,
    pageIndicator: String,
    isBookmarked: Boolean,
    onBack: () -> Unit,
    onToggleBookmark: () -> Unit,
    onSearchClick: (() -> Unit)?,
    onMenuClick: () -> Unit,
    menuContent: @Composable () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(64.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.reader_back),
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = pageIndicator,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (onSearchClick != null) {
                IconButton(onClick = onSearchClick) {
                    Icon(
                        painter = painterResource(R.drawable.ic_search),
                        contentDescription = stringResource(R.string.reader_search),
                    )
                }
            }
            IconButton(onClick = onToggleBookmark) {
                Icon(
                    painter = painterResource(
                        if (isBookmarked) {
                            R.drawable.ic_bookmark_filled
                        } else {
                            R.drawable.ic_bookmark_outline
                        },
                    ),
                    contentDescription = stringResource(
                        if (isBookmarked) {
                            R.string.reader_bookmark_remove
                        } else {
                            R.string.reader_bookmark_add
                        },
                    ),
                )
            }
            Box {
                IconButton(onClick = onMenuClick) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.reader_menu),
                    )
                }
                menuContent()
            }
        }
    }
}

@Composable
internal fun ReaderOverflowMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    isTablet: Boolean,
    settings: ReaderSettings,
    onJumpToPage: () -> Unit,
    onShowOutline: () -> Unit,
    onShowBookmarks: () -> Unit,
    onPrint: () -> Unit,
    onShowAbout: () -> Unit,
    onSetReaderMode: (ReaderMode) -> Unit,
    onSetInvertPages: () -> Unit,
    onSetKeepScreenOn: () -> Unit,
    onToggleThumbnailRail: () -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
    ) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.reader_jump_to_page)) },
            onClick = onJumpToPage,
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.reader_contents)) },
            onClick = onShowOutline,
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.reader_bookmarks)) },
            onClick = onShowBookmarks,
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.reader_print)) },
            onClick = onPrint,
        )
        if (isTablet) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.reader_thumbnails)) },
                trailingIcon = {
                    if (settings.showTabletThumbnailRail) {
                        CheckMark()
                    }
                },
                onClick = onToggleThumbnailRail,
            )
        }
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text(stringResource(R.string.reader_mode_continuous)) },
            trailingIcon = {
                if (settings.readerMode == ReaderMode.CONTINUOUS) CheckMark()
            },
            onClick = { onSetReaderMode(ReaderMode.CONTINUOUS) },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.reader_mode_paged)) },
            trailingIcon = {
                if (settings.readerMode == ReaderMode.PAGED) CheckMark()
            },
            onClick = { onSetReaderMode(ReaderMode.PAGED) },
        )
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text(stringResource(R.string.reader_invert_pages)) },
            trailingIcon = { if (settings.invertPageColors) CheckMark() },
            onClick = onSetInvertPages,
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.reader_keep_awake)) },
            trailingIcon = { if (settings.keepScreenOn) CheckMark() },
            onClick = onSetKeepScreenOn,
        )
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text(stringResource(R.string.reader_about)) },
            onClick = onShowAbout,
        )
    }
}

@Composable
private fun CheckMark() {
    Icon(Icons.Default.Check, contentDescription = null)
}

