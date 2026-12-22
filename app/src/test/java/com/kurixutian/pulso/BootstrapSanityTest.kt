package com.kurixutian.pulso

import com.kurixutian.pulso.data.HIMIG_EXCLUDED_PACKAGES
import com.kurixutian.pulso.data.PRESET_SCHEMA_VERSION
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BootstrapSanityTest {
    @Test
    fun himigExcludedPackages_containsReleaseAndDebugIds() {
        assertTrue(HIMIG_EXCLUDED_PACKAGES.contains("com.kurixutian.himig"))
        assertTrue(HIMIG_EXCLUDED_PACKAGES.contains("com.kurixutian.himig.debug"))
        assertEquals(2, HIMIG_EXCLUDED_PACKAGES.size)
    }

    @Test
    fun presetSchemaVersion_isOne() {
        assertEquals(1, PRESET_SCHEMA_VERSION)
    }
}
