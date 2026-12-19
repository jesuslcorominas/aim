package com.jesuslcorominas.aim.data

import com.jesuslcorominas.aim.core.repository.LotteryRepository
import com.jesuslcorominas.aim.core.repository.TicketRepository
import com.jesuslcorominas.aim.data.local.SettingsTicketRepository
import com.jesuslcorominas.aim.data.remote.LotteryRepositoryImpl
import com.jesuslcorominas.aim.data.remote.createHttpClient
import com.russhwolf.settings.Settings

/** Builds the data layer; the DI module in ui wires it. */
object DataFactory {
    fun ticketRepository(settings: Settings): TicketRepository = SettingsTicketRepository(settings)

    fun lotteryRepository(): LotteryRepository = LotteryRepositoryImpl(createHttpClient())
}
