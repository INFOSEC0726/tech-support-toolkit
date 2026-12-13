package com.techsupport.toolkit
import org.junit.Assert.*
import org.junit.Test
class MediaRemuxTest {
    @Test fun normalizesValidTimestampRange() = assertEquals(1000L..3500L,trimMilliseconds("1000, 3500"))
    @Test fun rejectsReversedAndExcessiveRanges() {
        assertThrows(IllegalArgumentException::class.java) { trimMilliseconds("1000,999") }
        assertThrows(IllegalArgumentException::class.java) { trimMilliseconds("-1,100") }
        assertThrows(IllegalArgumentException::class.java) { trimMilliseconds("0,90000000") }
    }
}
