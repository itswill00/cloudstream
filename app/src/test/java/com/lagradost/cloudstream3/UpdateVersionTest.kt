package com.lagradost.cloudstream3

import com.lagradost.cloudstream4.viewmodels.isNewerVersion
import com.lagradost.cloudstream4.viewmodels.parseVersionScore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Guards the update check against offering the installed version again. */
class UpdateVersionTest {
    @Test
    fun `same version in different labels is not newer`() {
        assertFalse(isNewerVersion("v1.3.0", "1.3.0"))
        assertFalse(isNewerVersion("StreamNest-1.3.0", "1.3.0"))
        assertFalse(isNewerVersion("StreamNest-1.3.0.apk", "1.3.0"))
        assertFalse(isNewerVersion("1.3.0", "1.3.0"))
    }

    @Test
    fun `older version is not newer`() {
        assertFalse(isNewerVersion("v1.2.0", "1.3.0"))
        assertFalse(isNewerVersion("v0.9.9", "1.0.0"))
    }

    @Test
    fun `newer version is newer`() {
        assertTrue(isNewerVersion("v1.3.1", "1.3.0"))
        assertTrue(isNewerVersion("v1.4.0", "1.3.9"))
        assertTrue(isNewerVersion("v2.0.0", "1.99.99"))
    }

    @Test
    fun `minor version is not compared as text`() {
        assertTrue(isNewerVersion("v1.10.0", "1.9.0"))
        assertFalse(isNewerVersion("v1.9.0", "1.10.0"))
    }

    @Test
    fun `unparseable versions do not trigger an update`() {
        assertFalse(isNewerVersion("nightly", "1.3.0"))
        assertFalse(isNewerVersion("v1.3.1", "unknown"))
    }

    @Test
    fun `score encodes version segments`() {
        assertEquals(parseVersionScore("1.3.0"), parseVersionScore("StreamNest-1.3.0.apk"))
        assertTrue(parseVersionScore("1.10.0")!! > parseVersionScore("1.9.0")!!)
    }
}
