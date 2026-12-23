package com.jesuslcorominas.aim.ui.tickets

/**
 * The photos of the numbers, kept by the app in its own private storage. A ticket only keeps the name
 * this store gives back; several tickets read from the same photo share it.
 */
interface TicketPhotoStore {
    /** Keeps a reduced copy of the image at [source] (a platform URI) and gives its name, or null if it cannot be read. */
    suspend fun import(source: String): String?

    /** Whether the photo [name] is still there: a restored backup brings the numbers but not their photos. */
    fun exists(name: String): Boolean

    /** Deletes every photo whose name is not in [names]. */
    suspend fun retainOnly(names: Set<String>)
}

/** Where photos cannot be kept (iOS for now): no ticket gets one. */
object NoTicketPhotoStore : TicketPhotoStore {
    override suspend fun import(source: String): String? = null

    override fun exists(name: String) = false

    override suspend fun retainOnly(names: Set<String>) = Unit
}
