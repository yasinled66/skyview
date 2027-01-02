package com.arabaos.launcher.data

import com.arabaos.launcher.data.RunLog.Beat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RunLogTest {
    private val b = Beat(boot = 4, visible = true, crashed = false, upMs = 60_000, freeMb = 900, totalMb = 2000, low = false, trim = 0, versionCode = 67)
    private fun why(x: Beat?, native: Boolean = false, boot: Int = 4, code: Int = 67) = RunLog.reason(x, boot, code, native)

    @Test fun survivesWritingAndReading() { assertEquals(b, Beat.decode(b.encode())); assertNull(Beat.decode("yarım|kay")); assertNull(Beat.decode(null)) }

    @Test fun normalEndingsAreNotReported() {
        assertNull(why(null)); assertNull(why(b.copy(visible = false))); assertNull(why(b.copy(crashed = true)))
        assertNull(why(b, boot = 5)); assertNull(why(b, code = 68))
    }

    @Test fun namesTheCause() {
        assertEquals("Büyük olasılıkla bellek yetmedi", why(b.copy(freeMb = 150)))
        assertEquals("Büyük olasılıkla bellek yetmedi", why(b.copy(low = true)))
        assertEquals("Harita gibi yerel bir bileşen çöktü", why(b, native = true))
        assertEquals("Android ya da başka bir uygulama SkyView'u kapattı", why(b))
    }

    @Test fun shortensANativeCrash() {
        val t = "*** ***\npid: 1, tid: 2, name: GLThread\nsignal 11 (SIGSEGV), code 1 (SEGV_MAPERR), fault addr 0x0\n" +
            "    #00 pc 000000000001  /data/app/com.arabaos.launcher-1/lib/arm64/libmaplibre.so (x+1)\n    #01 pc 02  /system/lib64/libc.so (y)\n"
        assertEquals("signal 11 (SIGSEGV) libmaplibre.so libc.so", RunLog.summarize(t))
        assertNull(RunLog.summarize("--------- beginning of crash"))
    }
}
