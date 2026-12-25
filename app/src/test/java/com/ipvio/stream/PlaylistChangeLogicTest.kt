package com.ipvio.stream

import org.junit.Assert.*
import org.junit.Test

class PlaylistChangeLogicTest {
    @Test fun removingAnEarlierPlaylistKeepsTheSameMainPlaylist() {
        val lists = mutableListOf("a", "b", "c")
        val main = lists[2]
        lists.removeAt(0)
        assertEquals(main, lists[PlaylistChangeLogic.activeAfterRemove(0, 2, lists.size)])
    }

    @Test fun removingALaterPlaylistDoesNotMoveTheMainOne() {
        assertEquals(0, PlaylistChangeLogic.activeAfterRemove(2, 0, 2))
    }

    @Test fun removingTheMainPlaylistStaysInsideTheList() {
        assertEquals(1, PlaylistChangeLogic.activeAfterRemove(2, 2, 2))
        assertEquals(0, PlaylistChangeLogic.activeAfterRemove(0, 0, 0))
    }

    @Test fun aPlaylistIsFoundByItsAddressAfterTheListChanged() {
        assertEquals(1, PlaylistChangeLogic.positionOf(listOf("b", "c"), "c"))
        assertEquals(-1, PlaylistChangeLogic.positionOf(listOf("b", "c"), "a"))
    }
}
