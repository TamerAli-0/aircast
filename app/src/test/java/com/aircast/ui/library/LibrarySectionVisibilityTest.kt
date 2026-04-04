package com.aircast.ui.library

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibrarySectionVisibilityTest {

    // Mirror the allSectionsEmpty helper function that LibraryScreen will use
    private fun allSectionsEmpty(
        historyCount: Int,
        downloadsCount: Int,
        videosCount: Int,
        channelsCount: Int,
        hasActiveServer: Boolean
    ): Boolean = historyCount == 0 &&
            downloadsCount == 0 &&
            videosCount == 0 &&
            channelsCount == 0 &&
            !hasActiveServer

    @Test
    fun allEmpty_returnsTrue() {
        assertTrue(allSectionsEmpty(0, 0, 0, 0, false))
    }

    @Test
    fun historyNonEmpty_returnsFalse() {
        assertFalse(allSectionsEmpty(1, 0, 0, 0, false))
    }

    @Test
    fun downloadsNonEmpty_returnsFalse() {
        assertFalse(allSectionsEmpty(0, 3, 0, 0, false))
    }

    @Test
    fun videosNonEmpty_returnsFalse() {
        assertFalse(allSectionsEmpty(0, 0, 5, 0, false))
    }

    @Test
    fun channelsNonEmpty_returnsFalse() {
        assertFalse(allSectionsEmpty(0, 0, 0, 10, false))
    }

    @Test
    fun activeServer_returnsFalse() {
        assertFalse(allSectionsEmpty(0, 0, 0, 0, true))
    }
}
