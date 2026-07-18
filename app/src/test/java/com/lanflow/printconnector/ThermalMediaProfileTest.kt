package com.lanflow.printconnector

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ThermalMediaProfileTest {
    @Test
    fun resolvesAdvertisedMediaIds() {
        assertEquals(
            ThermalMediaProfile.PAPER_58_MM,
            ThermalMediaProfile.fromMediaId("LANFLOW_58X200_MM"),
        )
        assertEquals(
            ThermalMediaProfile.PAPER_80_MM,
            ThermalMediaProfile.fromMediaId("LANFLOW_80X200_MM"),
        )
    }

    @Test
    fun rejectsMissingOrUnknownAttributes() {
        assertNull(ThermalMediaProfile.fromMediaId(null))
        assertNull(ThermalMediaProfile.fromMediaId("UNKNOWN_MEDIA"))
    }
}
