package com.aircast.ui.browser

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.aircast.domain.model.Bookmark

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun BookmarksSheet(
    bookmarks: List<Bookmark>,
    onBookmarkClick: (url: String) -> Unit,
    onRemoveBookmark: (url: String) -> Unit,
    onSiteSettings: (url: String) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Text("Bookmarks", style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))

        LazyColumn(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
            items(bookmarks, key = { it.url }) { bookmark ->
                ListItem(
                    headlineContent = {
                        Text(bookmark.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                    supportingContent = {
                        Text(bookmark.url, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                    },
                    leadingContent = {
                        if (bookmark.faviconUrl != null) {
                            AsyncImage(model = bookmark.faviconUrl, contentDescription = null,
                                modifier = Modifier.size(24.dp))
                        }
                    },
                    trailingContent = {
                        IconButton(onClick = { onRemoveBookmark(bookmark.url) }) {
                            Icon(Icons.Default.Delete, "Remove",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.6f))
                        }
                    },
                    modifier = Modifier.combinedClickable(
                        onClick = {
                            onDismiss()
                            onBookmarkClick(bookmark.url)
                        },
                        onLongClick = { onSiteSettings(bookmark.url) }
                    )
                )
            }
            if (bookmarks.isEmpty()) {
                item {
                    Text("No bookmarks yet",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                        modifier = Modifier.padding(16.dp))
                }
            }
        }
    }
}
