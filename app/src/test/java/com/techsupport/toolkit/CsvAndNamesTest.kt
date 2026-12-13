package com.techsupport.toolkit

import org.junit.Assert.*
import org.junit.Test

class CsvAndNamesTest {
    @Test fun csvHandlesQuotedFieldsAndRendersRows() {
        assertEquals(listOf(listOf("name","city"),listOf("A, B","New\nDelhi")),parseCsv("name,city\r\n\"A, B\",\"New\nDelhi\"\r\n"))
        assertEquals(listOf(listOf("a\"b","")),parseCsv("\"a\"\"b\","))
        assertEquals("Row 1 · 1. A   2. B",csvViewer.process!!.invoke(listOf("A,B")))
        assertThrows(IllegalArgumentException::class.java) { parseCsv("\"unfinished") }
    }

    @Test fun picksFromRealNames() {
        assertEquals("आशा",pickName("\n आशा \n"))
        repeat(12) { assertTrue(pickName("आशा\nMira") in setOf("आशा","Mira")) }
        assertThrows(IllegalArgumentException::class.java) { pickName(" \n ") }
    }
}
