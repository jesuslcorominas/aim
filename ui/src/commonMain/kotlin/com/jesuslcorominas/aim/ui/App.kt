package com.jesuslcorominas.aim.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jesuslcorominas.aim.ui.theme.AimTheme
import com.jesuslcorominas.aim.ui.tickets.DeleteTicketDialog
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
    AimTheme {
        TicketsScreen(
            state = state,
            onCheckNow = viewModel::checkNow,
            onAdd = viewModel::onAddClick,
            onEdit = viewModel::onEditClick,
            onDelete = viewModel::onDeleteClick,
        )
        state.form?.let { form ->
            TicketFormSheet(form, viewModel::onFormChange, viewModel::onFormSave, viewModel::onFormDismiss)
        }
        state.pendingDelete?.let { number ->
            DeleteTicketDialog(number, viewModel::onDeleteConfirm, viewModel::onDeleteDismiss)
        }
    }
}
