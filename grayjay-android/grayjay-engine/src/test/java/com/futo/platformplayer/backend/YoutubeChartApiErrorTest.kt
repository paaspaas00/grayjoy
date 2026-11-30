package com.futo.platformplayer.backend

import org.junit.Assert.*
import org.junit.Test

class YoutubeChartApiErrorTest {
    @Test fun permissionErrorsCannotMasqueradeAsSuccessfulEmptyCharts() {
        val error = youtubeChartApiError("""{"error":{"code":403,"status":"PERMISSION_DENIED","message":"The caller does not have permission"}}""")
        assertNotNull(error)
        assertEquals(403, error!!.statusCode)
        assertTrue(error.message.orEmpty().contains("PERMISSION_DENIED"))
    }
    @Test fun successfulMalformedAndUnrelatedPayloadsAreNotReclassified() {
        listOf(null, "<html>hello</html>", "{", "{}", """{"contents":{}}""", """{"error":{"code":200}}""").forEach {
            assertNull(youtubeChartApiError(it))
        }
    }
}
