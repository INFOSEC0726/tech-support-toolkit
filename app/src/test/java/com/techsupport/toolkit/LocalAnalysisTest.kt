package com.techsupport.toolkit
import org.junit.Assert.*
import org.junit.Test
class LocalAnalysisTest {
    @Test fun identifiesCommonAndLongPasswords() {
        assertTrue(assessPassword("password123!").startsWith("Weak"))
        assertTrue(assessPassword("cider dwarf orbit marble").startsWith("Stronger"))
        assertThrows(IllegalArgumentException::class.java) { assessPassword("") }
    }
    @Test fun reportsRealRegexRangesAndRejectsInvalidPattern() {
        assertEquals("1. [1, 3) 12\n2. [4, 5) 3",regexReport("[0-9]+","a12b3"))
        assertEquals("No matches.",regexReport("[0-9]+","abc"))
        assertThrows(com.google.re2j.PatternSyntaxException::class.java) { regexReport("(","abc") }
    }
}
