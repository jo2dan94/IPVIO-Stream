package com.ipvio.stream

/** Positions in the playlist list when it changes underneath an action. Pure logic, no Android. */
object PlaylistChangeLogic {
    /** The position of the main playlist after the one at [removed] is gone; [sizeAfter] = entries left. */
    fun activeAfterRemove(removed: Int, active: Int, sizeAfter: Int): Int =
        (if (removed < active) active - 1 else active).coerceIn(0, maxOf(sizeAfter - 1, 0))

    /** Where the playlist with this address is now, or -1 when it is gone. */
    fun positionOf(urls: List<String>, url: String): Int = urls.indexOf(url)
}
