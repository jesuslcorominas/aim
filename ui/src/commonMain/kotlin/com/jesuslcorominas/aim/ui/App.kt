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
import com.jesuslcorominas.aim.ui.tickets.TicketFormSheet
import com.jesuslcorominas.aim.ui.tickets.TicketsScreen
import com.jesuslcorominas.aim.ui.tickets.TicketsViewModel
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
