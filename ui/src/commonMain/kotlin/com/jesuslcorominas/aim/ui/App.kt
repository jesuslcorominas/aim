package com.jesuslcorominas.aim.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jesuslcorominas.aim.ui.scan.AddSourceSheet
import com.jesuslcorominas.aim.ui.scan.MessageDialog
import com.jesuslcorominas.aim.ui.scan.ScanReviewSheet
import com.jesuslcorominas.aim.ui.scan.ScanningDialog
import com.jesuslcorominas.aim.ui.scan.rememberTicketScanner
import com.jesuslcorominas.aim.ui.theme.AimTheme
import com.jesuslcorominas.aim.ui.tickets.AddSource
import com.jesuslcorominas.aim.ui.tickets.DeleteTicketDialog
import com.jesuslcorominas.aim.ui.tickets.HistoryScreen
import com.jesuslcorominas.aim.ui.tickets.MainPrizesScreen
import com.jesuslcorominas.aim.ui.tickets.PhotoViewer
import com.jesuslcorominas.aim.ui.tickets.RemovePhotoDialog
import com.jesuslcorominas.aim.ui.tickets.TicketBackActions
import com.jesuslcorominas.aim.ui.tickets.TicketFormSheet
import com.jesuslcorominas.aim.ui.tickets.TicketsScreen
import com.jesuslcorominas.aim.ui.tickets.TicketsViewModel
import com.jesuslcorominas.aim.ui.tickets.rememberPhotoPicker
import com.jesuslcorominas.aim.ui.tickets.rememberTicketSharer
import org.koin.compose.viewmodel.koinViewModel

/** Root of the app, shared by Android and iOS. Koin must be started before. */
@Composable
fun App(viewModel: TicketsViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.onResume()
        onPauseOrDispose { viewModel.onPause() }
    }
    val scanner = rememberTicketScanner(viewModel::onScanEvent)
    // The number the camera or the gallery is choosing a photo for. Saved: Android may kill the app while
    // the camera is open, and the photo must still go to its number when it comes back.
    var photoTarget by rememberSaveable { mutableStateOf<String?>(null) }
    val picker =
        rememberPhotoPicker(
            onPicked = { source ->
                viewModel.onPhotoPicked(photoTarget, source)
                photoTarget = null
            },
            onCancelled = { photoTarget = null },
        )
    val sharer = rememberTicketSharer()
    val back =
        TicketBackActions(
            canTakePhoto = picker.canTakePhoto,
            canPickImage = picker.canPickImage,
            canShare = sharer.canShare,
            onShare = sharer::share,
            onPhotoClick = viewModel::onPhotoClick,
            onTakePhoto = {
                photoTarget = it
                picker.takePhoto()
            },
            onPickImage = {
                photoTarget = it
                picker.pickImage()
            },
            onRemovePhoto = viewModel::onRemovePhotoClick,
            onNotes = viewModel::onNotesClick,
        )
    var choosingSource by remember { mutableStateOf(false) }
    var showingHistory by rememberSaveable { mutableStateOf(false) }
    var showingMainPrizes by rememberSaveable { mutableStateOf(false) }
    AimTheme {
        if (showingHistory && state.history.isNotEmpty()) {
            HistoryScreen(state.history, onBack = { showingHistory = false })
            return@AimTheme
        }
        state.mainPrizes?.takeIf { showingMainPrizes }?.let { prizes ->
            MainPrizesScreen(prizes, onBack = { showingMainPrizes = false })
            return@AimTheme
        }
        state.viewingPhoto?.let {
            PhotoViewer(it, viewModel::onPhotoViewerClose)
            return@AimTheme
        }
        TicketsScreen(
            state = state,
            onCheckNow = viewModel::checkNow,
            onAdd = {
                when (state.addSource) {
                    null -> choosingSource = true
                    // A kept photo on a device without camera: ask instead.
                    AddSource.PHOTO -> if (scanner.canTakePhoto) scanner.takePhoto() else choosingSource = true
                    AddSource.GALLERY -> scanner.pickImage()
                    AddSource.MANUAL -> viewModel.onAddClick()
                }
            },
            onUnlockAddSource = {
                viewModel.onAddSourceForgotten()
                choosingSource = true
            },
            onEdit = viewModel::onEditClick,
            onDelete = viewModel::onDeleteClick,
            onSortChange = viewModel::onSortChange,
            onHistory = { showingHistory = true },
            onMainPrizes = { showingMainPrizes = true },
            onFlip = viewModel::onFlip,
            back = back,
        )
        state.form?.let { form ->
            TicketFormSheet(
                form,
                state.playedByNumber,
                viewModel::onFormChange,
                viewModel::onFormSave,
                viewModel::onFormDismiss,
            )
        }
        state.pendingDelete?.let { number ->
            DeleteTicketDialog(number, viewModel::onDeleteConfirm, viewModel::onDeleteDismiss)
        }
        state.pendingPhotoRemoval?.let { number ->
            RemovePhotoDialog(number, viewModel::onRemovePhotoConfirm, viewModel::onRemovePhotoDismiss)
        }
        if (choosingSource) {
            AddSourceSheet(
                canTakePhoto = scanner.canTakePhoto,
                remembered = state.addSource,
                onChoose = { source, remember ->
                    choosingSource = false
                    viewModel.onAddSourceChosen(source, remember)
                    when (source) {
                        AddSource.PHOTO -> scanner.takePhoto()
                        AddSource.GALLERY -> scanner.pickImage()
                        AddSource.MANUAL -> viewModel.onAddClick()
                    }
                },
                onDismiss = { choosingSource = false },
            )
        }
        if (state.scanning) ScanningDialog()
        state.scanReview?.let { review ->
            ScanReviewSheet(review, state.playedByNumber, viewModel::onScanConfirm, viewModel::onScanDismiss)
        }
        state.message?.let { MessageDialog(it, viewModel::onMessageShown) }
    }
}
