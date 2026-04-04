package com.aircast.ui.browser

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp

@Composable
internal fun BrowserToolbar(
    uiState: BrowserUiState,
    urlText: String,
    isFocused: Boolean,
    isBookmarked: Boolean,
    isConnected: Boolean,
    selectedDeviceName: String?,
    onUrlTextChanged: (String) -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    onNavigate: (String) -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onRefresh: () -> Unit,
    onBookmarkToggle: () -> Unit,
    onCastClick: () -> Unit,
    adBlockEnabled: Boolean,
    onAdBlockToggle: () -> Unit,
    desktopModeEnabled: Boolean,
    onDesktopModeToggle: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(isFocused) {
        if (isFocused) {
            // Don't clear — keep current URL so user sees what they're editing.
            // The OutlinedTextField is editable (readOnly=false when focused) and
            // the keyboard opens so user can type over or edit the URL.
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, enabled = uiState.canGoBack, modifier = Modifier.size(36.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", modifier = Modifier.size(20.dp),
                tint = if (uiState.canGoBack) MaterialTheme.colorScheme.onSurface
                       else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f))
        }
        IconButton(onClick = onForward, enabled = uiState.canGoForward, modifier = Modifier.size(36.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowForward, "Forward", modifier = Modifier.size(20.dp),
                tint = if (uiState.canGoForward) MaterialTheme.colorScheme.onSurface
                       else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f))
        }

        OutlinedTextField(
            value = if (isFocused) urlText else uiState.currentUrl.ifBlank { "" },
            onValueChange = { if (isFocused) onUrlTextChanged(it) },
            readOnly = !isFocused,
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester)
                .onFocusChanged { state ->
                    if (state.isFocused && !isFocused) onFocusChanged(true)
                    else if (!state.isFocused && isFocused) onFocusChanged(false)
                },
            placeholder = {
                Text(if (isFocused) "Search or paste URL" else "Search or enter URL",
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodySmall,
            keyboardActions = KeyboardActions(onDone = {
                onNavigate(urlText)
                focusManager.clearFocus()
            }),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done)
        )

        IconButton(onClick = onRefresh, modifier = Modifier.size(36.dp)) {
            Icon(if (uiState.isLoading) Icons.Filled.Close else Icons.Filled.Refresh,
                if (uiState.isLoading) "Stop" else "Refresh", modifier = Modifier.size(20.dp))
        }

        IconButton(onClick = onBookmarkToggle, modifier = Modifier.size(36.dp)) {
            Icon(if (isBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                "Bookmark", modifier = Modifier.size(20.dp),
                tint = if (isBookmarked) MaterialTheme.colorScheme.primary
                       else MaterialTheme.colorScheme.onSurface)
        }

        IconButton(onClick = onCastClick, modifier = Modifier.size(36.dp)) {
            Icon(if (isConnected) Icons.Default.CastConnected else Icons.Default.Cast,
                if (isConnected) "Connected to $selectedDeviceName" else "Connect to device",
                modifier = Modifier.size(20.dp),
                tint = if (isConnected) MaterialTheme.colorScheme.primary
                       else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
        }

        IconButton(onClick = onAdBlockToggle, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = Icons.Filled.Security,
                contentDescription = if (adBlockEnabled) "Disable ad blocker (global)" else "Enable ad blocker (global)",
                modifier = Modifier.size(20.dp),
                tint = if (adBlockEnabled) MaterialTheme.colorScheme.primary
                       else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
            )
        }

        IconButton(onClick = onDesktopModeToggle, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = Icons.Filled.Computer,
                contentDescription = if (desktopModeEnabled) "Desktop mode on" else "Desktop mode off",
                modifier = Modifier.size(20.dp),
                tint = if (desktopModeEnabled) MaterialTheme.colorScheme.primary
                       else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
            )
        }
    }
}
