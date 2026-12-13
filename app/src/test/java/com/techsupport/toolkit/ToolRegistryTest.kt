package com.techsupport.toolkit
import org.junit.Assert.*
import org.junit.Test
class ToolRegistryTest {
    @Test fun eachImplementedToolHasOneNavigableRoute() {
        assertEquals(tools.size,toolByRoute.size)
        assertTrue(tools.all {
            it.id in 1..150 && it.en.isNotBlank() && it.hi.isNotBlank() &&
                it.vectorIcon.isNotBlank() && (it.file!=null || it.process!=null) && toolByRoute[it.route]===it
        })
        assertEquals("Random Name Picker",toolByRoute["tool/149"]?.en)
    }
}
