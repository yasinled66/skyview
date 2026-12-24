package com.arabaos.launcher.apps

import org.junit.Assert.*
import org.junit.Test

class SplitPolicyTest {
    private val maps = SplitPolicy.MAPS
    private val navi = SplitPolicy.NAVI
    private val music = "com.google.android.apps.youtube.music"
    private val installed = setOf(navi, maps)

    @Test fun respectsMapsPreference() = assertEquals(maps, SplitPolicy.preferred("yandexmaps",installed))
    @Test fun defaultsToNavi() = assertEquals(navi, SplitPolicy.preferred("skyayca",installed))
    @Test fun handlesOneApp() = assertEquals(maps, SplitPolicy.preferred("yandexnavi",setOf(maps)))
    @Test fun noImplicitApp() = assertNull(SplitPolicy.preferred("yandexnavi",setOf("other")))

    private fun stack(side:String, pkg:String, visible:Boolean=true) =
        "Stack id=1 windowingMode=split-screen-$side visible=$visible topActivity=ComponentInfo{$pkg/.Main}\n"
    private fun ready(state:String) = SplitPolicy.confirmedStack(state,navi,music)
    @Test fun confirmsBoth() = assertTrue(ready(stack("primary",navi)+stack("secondary",music)))
    @Test fun allowsReversedSides() = assertTrue(ready(stack("secondary",navi)+stack("primary",music)))
    @Test fun missingMusicIsNotSplit() = assertFalse(ready(stack("primary",navi)))
    @Test fun hiddenIsNotSuccess() = assertFalse(ready(stack("primary",navi)+stack("secondary",music,false)))
    @Test fun unrelatedAppsDoNotCount() = assertFalse(ready(stack("primary",maps)+stack("secondary",music)))
    @Test fun taskHistoryIsNotForeground() = assertFalse(ready(stack("primary",navi)+stack("secondary","other")+"taskId=14: $music/.Main"))
    @Test fun multilineAndroid9() = assertTrue(ready("Stack id=4 bounds=[]\n configuration={mWindowingMode=split-screen-primary}\n visible=true topActivity=ComponentInfo{$navi/.Main}\n"+stack("secondary",music)))
    @Test fun unexpectedFormatDoesNotCount() = assertFalse(ready("split-screen-primary $navi $music"))
}
