package com.arabaos.launcher.car

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdbFeedTest {
    /** 0.9.45'te vites bu yüzden kayboluyordu: geciken tek yanıt "onay bekleniyor" sayılıp 5 dakika beklenirdi */
    @Test fun lateAnswerIsRetriedAtOnce() {
        assertEquals(300, AdbFeed.retryMs(Adb.R.Slow, 40, 0, true, true))
        assertTrue(AdbFeed.retryMs(Adb.R.Slow, 0, 1, true, true) <= 2_000)
        assertTrue(AdbFeed.retryMs(Adb.R.Unreachable, 0, 3, true, true) <= 10_000)
    }
    @Test fun approvalWindowIsNotRepeated() = assertEquals(300_000, AdbFeed.retryMs(Adb.R.Approval, 0, 1, false, true))
    @Test fun closedAdbIsTriedRarely() = assertEquals(30_000, AdbFeed.retryMs(Adb.R.Unreachable, 0, 1, false, true))
    @Test fun slowIsNotCalledApproval() = assertTrue("onay" !in AdbFeed.status(Adb.R.Slow, 0))
    @Test fun splitsPartialText() {
        val got = mutableListOf<String>(); val s = AdbFeed.Splitter { got += it }
        "bir${AdbFeed.MARK}\niki${AdbFeed.MARK}\nyar".chunked(5).forEach(s::add)
        assertEquals(listOf("bir", "\niki"), got)
    }
    @Test fun readsOnceWhenAsleep() = assertTrue("-lt 1 ]" in AdbFeed.command("oku", "5", 1))
}
