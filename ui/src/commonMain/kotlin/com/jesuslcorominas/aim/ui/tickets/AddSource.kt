package com.jesuslcorominas.aim.ui.tickets

import com.russhwolf.settings.Settings

/** Ways of adding a number. */
enum class AddSource { PHOTO, GALLERY, MANUAL }

/**
 * The way of adding the user chose to keep: with one, «AÑADIR» goes straight to it and a small button
 * next to it opens the choice again. Kept on the device, like the tickets.
 */
class AddSourceStore(
    private val settings: Settings,
) {
    var remembered: AddSource?
        get() = settings.getStringOrNull(KEY)?.let { saved -> AddSource.entries.firstOrNull { it.name == saved } }
        set(value) {
            if (value == null) settings.remove(KEY) else settings.putString(KEY, value.name)
        }

    private companion object {
        const val KEY = "add_source"
    }
}
