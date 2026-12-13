package com.techsupport.toolkit

import org.junit.Assert.*
import org.junit.Test

class UtilityDeskTest {
    @Test fun clocksUseMonotonicTimeAndClampCountdown() {
        assertEquals(1200L,elapsedTime(500,1000,1700))
        assertEquals(500L,elapsedTime(500,null,1700))
        assertEquals(500L,elapsedTime(500,2000,1700))
        assertEquals(800L,remainingTime(2000,1200))
        assertEquals(0L,remainingTime(2000,2300))
    }
    @Test fun noteAndTaskDataRoundTrip() {
        val rows=listOf(DeskEntry("1","Two\nlines"),DeskEntry("2","आशा",true))
        assertEquals(rows,deserializeDesk(serializeDesk(rows)))
    }
    @Test fun deviceSummaryUsesProvidedPublicValues() {
        assertEquals("Brand Model\nAndroid 16 · API 36\nCPU architectures: arm64-v8a",deviceDescription("Brand","Model","16",36,listOf("arm64-v8a")))
    }
}
