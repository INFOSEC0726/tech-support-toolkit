package com.techsupport.toolkit

import com.google.android.play.core.install.model.AppUpdateType
import org.junit.Assert.*
import org.junit.Test

class UpdatePolicyTest {
    @Test fun normalUpdateIsFlexible() =
        assertEquals(AppUpdateType.FLEXIBLE, preferredUpdate(2, 1, true, true))
    @Test fun criticalPriorityCanUseImmediate() =
        assertEquals(AppUpdateType.IMMEDIATE, preferredUpdate(5, null, true, true))
    @Test fun highPriorityUsesStaleness() {
        assertEquals(AppUpdateType.FLEXIBLE, preferredUpdate(4, 6, true, true))
        assertEquals(AppUpdateType.IMMEDIATE, preferredUpdate(4, 7, true, true))
    }
    @Test fun immediateMustBeAllowed() {
        assertEquals(AppUpdateType.FLEXIBLE, preferredUpdate(5, 14, true, false))
        assertNull(preferredUpdate(2, 14, false, true))
        assertNull(preferredUpdate(5, 14, false, false))
    }
}