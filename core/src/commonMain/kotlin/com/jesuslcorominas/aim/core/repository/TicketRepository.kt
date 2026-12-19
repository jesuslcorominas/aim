package com.jesuslcorominas.aim.core.repository

import com.jesuslcorominas.aim.core.model.AppState
import kotlinx.coroutines.flow.Flow

/** Persistent state of the app. */
interface TicketRepository {
    val state: Flow<AppState>

    suspend fun current(): AppState

    /** Applies [transform] atomically and stores the result. */
    suspend fun update(transform: (AppState) -> AppState): AppState
}
