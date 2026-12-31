package com.arabaos.launcher.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class MapSessionTest {
    private val calls = mutableListOf<String>()
    private val map = MapSession({ calls.add("start") }, { calls.add("resume") }, { calls.add("pause") },
        { calls.add("stop") }, { calls.add("destroy") })
    @Test fun activityEndsBeforeComposition() {
        map.onStart(); map.onResume(); map.onPause(); map.onStop(); map.close(); map.close()
        assertEquals(listOf("start","resume","pause","stop","destroy"), calls)
    }
    @Test fun panelClosesWhileActivityIsForeground() {
        map.onStart(); map.onStart(); map.onResume(); map.onResume(); map.close(); map.onPause(); map.onStop(); map.onResume()
        assertEquals(listOf("start","resume","pause","stop","destroy"), calls)
    }
    @Test fun resumeAfterBackground() {
        map.onResume(); map.onStop(); map.onResume(); map.close()
        assertEquals(listOf("start","resume","pause","stop","start","resume","pause","stop","destroy"), calls)
    }
    @Test fun disposeDuringInitialization() {
        map.close(); map.onStart(); map.close()
        assertEquals(listOf("destroy"), calls)
    }
}
