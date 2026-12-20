package com.agupta07505.smartisland.util

import org.junit.Assert.assertEquals
import org.junit.Test

class BatteryReportFormatTest {
    @Test fun duration() {
        assertEquals("45 s", BatteryReportFormat.duration(45))
        assertEquals("10 min 5 s", BatteryReportFormat.duration(605))
        assertEquals("1 h 2 min 3 s", BatteryReportFormat.duration(3723))
    }

    @Test fun line() {
        assertEquals("- Posts : 120 (12,0/min)",
            BatteryReportFormat.line("Posts", 120, 600))
        assertEquals("- Posts : 0 (—/min)",
            BatteryReportFormat.line("Posts", 0, 0))
    }
}
