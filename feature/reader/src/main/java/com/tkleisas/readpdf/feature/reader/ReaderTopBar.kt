package com.tkleisas.readpdf.feature.reader

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tkleisas.readpdf.core.data.model.PageBookmark
import com.tkleisas.readpdf.core.data.model.ReaderMode
import com.tkleisas.readpdf.core.data.model.ReaderSettings
import com.tkleisas.readpdf.core.pdf.document.PdfDocumentSession
import com.tkleisas.readpdf.core.pdf.document.PdfLinkTarget
import com.tkleisas.readpdf.core.pdf.geometry.PagePoint
import com.tkleisas.readpdf.core.pdf.outline.OutlineEntry
import com.tkleisas.readpdf.feature.reader.viewer.ContinuousPdfViewer
import com.tkleisas.readpdf.feature.reader.viewer.PageThumbnailRail
import com.tkleisas.readpdf.feature.reader.viewer.PagedPdfViewer
import com.tkleisas.readpdf.feature.reader.viewer.ReaderColors
import com.tkleisas.readpdf.feature.reader.viewer.ReaderViewportState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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

