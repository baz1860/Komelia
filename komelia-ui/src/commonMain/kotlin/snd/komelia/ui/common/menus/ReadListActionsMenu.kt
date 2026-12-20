package snd.komelia.ui.common.menus

import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.snd_r.komelia.ui.komelia_ui.generated.resources.Res
import io.github.snd_r.komelia.ui.komelia_ui.generated.resources.readlist_delete
import io.github.snd_r.komelia.ui.komelia_ui.generated.resources.readlist_delete_confirm_body
import io.github.snd_r.komelia.ui.komelia_ui.generated.resources.readlist_delete_confirm_confirm
import io.github.snd_r.komelia.ui.komelia_ui.generated.resources.readlist_delete_confirm_title
import io.github.snd_r.komelia.ui.komelia_ui.generated.resources.readlist_delete_downloaded
import io.github.snd_r.komelia.ui.komelia_ui.generated.resources.readlist_delete_downloaded_confirm_body
import io.github.snd_r.komelia.ui.komelia_ui.generated.resources.readlist_delete_downloaded_confirm_title
import io.github.snd_r.komelia.ui.komelia_ui.generated.resources.readlist_download
import io.github.snd_r.komelia.ui.komelia_ui.generated.resources.readlist_download_confirm
import io.github.snd_r.komelia.ui.komelia_ui.generated.resources.readlist_edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import snd.komelia.ui.LocalKomgaState
import snd.komelia.ui.LocalOfflineMode
import snd.komelia.ui.LocalOfflineTaskEmitter
import snd.komelia.ui.dialogs.ConfirmationDialog
import snd.komelia.ui.dialogs.permissions.DownloadNotificationRequestDialog
import snd.komelia.ui.dialogs.readlistedit.ReadListEditDialog
import snd.komga.client.readlist.KomgaReadList

/** True when [ReadListActionsMenu] has at least one item for the current user and mode. */
@Composable
fun readListActionsAvailable(): Boolean {
    val isAdmin = LocalKomgaState.current.authenticatedUser.collectAsState().value?.roleAdmin() ?: true
    val isOffline = LocalOfflineMode.current.collectAsState().value
    val taskEmitter = LocalOfflineTaskEmitter.current
    return (isAdmin && !isOffline) || taskEmitter != null
}

@Composable
fun ReadListActionsMenu(
    readList: KomgaReadList,
    onReadListDelete: () -> Unit,
    expanded: Boolean,
    onDismissRequest: () -> Unit,
) {
    val isAdmin = LocalKomgaState.current.authenticatedUser.collectAsState().value?.roleAdmin() ?: true
    val isOffline = LocalOfflineMode.current.collectAsState().value
    val taskEmitter = LocalOfflineTaskEmitter.current
    // Not tied to composition: the card overlay hosting this menu can leave composition
    // as soon as the menu closes, which would cancel a task submission half way.
    val coroutineScope = remember { CoroutineScope(Dispatchers.Default + SupervisorJob()) }

    var showDeleteDialog by remember { mutableStateOf(false) }
    if (showDeleteDialog) {
        ConfirmationDialog(
            title = stringResource(Res.string.readlist_delete_confirm_title),
            body = stringResource(Res.string.readlist_delete_confirm_body),
            confirmText = stringResource(Res.string.readlist_delete_confirm_confirm, readList.name),
            onDialogConfirm = {
                onReadListDelete()
                onDismissRequest()

            },
            onDialogDismiss = {
                showDeleteDialog = false
                onDismissRequest()
            },
            buttonConfirmColor = MaterialTheme.colorScheme.errorContainer
        )
    }
    var showEditDialog by remember { mutableStateOf(false) }
    if (showEditDialog) {
        ReadListEditDialog(readList = readList, onDismissRequest = {
            showEditDialog = false
            onDismissRequest()
        })
    }

    var showDownloadDialog by remember { mutableStateOf(false) }
    if (showDownloadDialog && taskEmitter != null) {
        var permissionRequested by remember { mutableStateOf(false) }
        DownloadNotificationRequestDialog { permissionRequested = true }

        if (permissionRequested) {
            ConfirmationDialog(
                stringResource(Res.string.readlist_download_confirm, readList.name),
                onDialogConfirm = { coroutineScope.launch { taskEmitter.downloadReadList(readList.id) } },
                onDialogDismiss = {
                    showDownloadDialog = false
                    onDismissRequest()
                }
            )
        }
    }

    var showDeleteDownloadedDialog by remember { mutableStateOf(false) }
    if (showDeleteDownloadedDialog && taskEmitter != null) {
        ConfirmationDialog(
            title = stringResource(Res.string.readlist_delete_downloaded_confirm_title),
            body = stringResource(Res.string.readlist_delete_downloaded_confirm_body, readList.name),
            onDialogConfirm = {
                coroutineScope.launch { taskEmitter.deleteReadList(readList.id) }
                onDismissRequest()
            },
            onDialogDismiss = {
                showDeleteDownloadedDialog = false
                onDismissRequest()
            },
            buttonConfirmColor = MaterialTheme.colorScheme.errorContainer
        )
    }

    val showDropdown = derivedStateOf {
        expanded && !showDeleteDialog && !showDownloadDialog && !showDeleteDownloadedDialog
    }
    DropdownMenu(
        expanded = showDropdown.value,
        onDismissRequest = onDismissRequest
    ) {
        if (isAdmin && !isOffline) {
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.readlist_edit)) },
                onClick = { showEditDialog = true },
            )
        }

        if (!isOffline && taskEmitter != null) {
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.readlist_download)) },
                onClick = { showDownloadDialog = true },
            )
        }

        if (isOffline && taskEmitter != null) {
            DangerMenuItem(
                text = stringResource(Res.string.readlist_delete_downloaded),
                onClick = { showDeleteDownloadedDialog = true },
            )
        }

        if (isAdmin && !isOffline) {
            DangerMenuItem(
                text = stringResource(Res.string.readlist_delete),
                onClick = { showDeleteDialog = true },
            )
        }
    }
}

@Composable
private fun DangerMenuItem(text: String, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered = interactionSource.collectIsHoveredAsState()
    DropdownMenuItem(
        text = { Text(text) },
        onClick = onClick,
        modifier = Modifier
            .hoverable(interactionSource)
            .then(
                if (isHovered.value) Modifier.background(MaterialTheme.colorScheme.errorContainer)
                else Modifier
            )
    )
}
