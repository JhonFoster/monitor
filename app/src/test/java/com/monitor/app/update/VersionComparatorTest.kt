package com.monitor.app.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionComparatorTest {

    @Test
    fun detectsNewerVersionsAcrossFormats() {
        assertTrue(VersionComparator.isNewer("0.04", "0.03"))
        assertTrue(VersionComparator.isNewer("v0.04", "0.03"))
        assertTrue(VersionComparator.isNewer("0.10", "0.09"))
        assertTrue(VersionComparator.isNewer("1.0.0", "0.99"))
        assertTrue(VersionComparator.isNewer("0.03.1", "0.03"))
    }

    @Test
    fun returnsFalseForSameOrOlderVersions() {
        assertFalse(VersionComparator.isNewer("0.03", "0.03"))
        assertFalse(VersionComparator.isNewer("v0.03", "0.03"))
        assertFalse(VersionComparator.isNewer("0.02", "0.03"))
        assertFalse(VersionComparator.isNewer("0.03", "1.0.0"))
        assertFalse(VersionComparator.isNewer("", "0.03"))
    }
}
