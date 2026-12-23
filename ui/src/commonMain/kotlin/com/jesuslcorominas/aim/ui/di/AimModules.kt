package com.jesuslcorominas.aim.ui.di

import com.jesuslcorominas.aim.core.usecase.AddTicketUseCase
import com.jesuslcorominas.aim.core.usecase.CheckTicketsUseCase
import com.jesuslcorominas.aim.core.usecase.DeleteTicketUseCase
import com.jesuslcorominas.aim.core.usecase.EditTicketUseCase
import com.jesuslcorominas.aim.core.usecase.SetTicketPhotoUseCase
import com.jesuslcorominas.aim.data.DataFactory
import com.jesuslcorominas.aim.ui.tickets.AddSourceStore
import com.jesuslcorominas.aim.ui.tickets.TicketSortStore
import com.jesuslcorominas.aim.ui.tickets.TicketsViewModel
import org.koin.core.KoinApplication
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** Common bindings. The platform module provides `Settings`, `PrizeNotifier` and `TicketPhotoStore`. */
val commonModule =
    module {
        single { DataFactory.ticketRepository(get()) }
        single { DataFactory.lotteryRepository() }
        factory { AddTicketUseCase(get()) }
        factory { EditTicketUseCase(get()) }
        factory { DeleteTicketUseCase(get()) }
        factory { SetTicketPhotoUseCase(get()) }
        // Single: its lock keeps the foreground loop and the background job from checking at once.
        single { CheckTicketsUseCase(get(), get(), get()) }
        single { AddSourceStore(get()) }
        single { TicketSortStore(get()) }
        viewModel { TicketsViewModel(get(), get(), get(), get(), get(), get(), get(), get(), get()) }
    }

fun initKoin(
    platformModule: Module,
    config: KoinApplication.() -> Unit = {},
): KoinApplication =
    startKoin {
        config()
        modules(platformModule, commonModule)
    }
