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

    // Layout recorded with `am stack list` on an Android 9 (API 28) emulator; only the two package names are replaced.
    private fun recorded(id:Int, side:String, activity:String, visible:Boolean, type:String="standard") =
        "Stack id=$id bounds=[0,0][635,640] displayId=0 userId=0\n" +
        " configuration={1.0 310mcc260mnc [en_US] ldltr sw640dp w1280dp h616dp 160dpi lrg long land finger -keyb/v/h tball/v winConfig={ mBounds=Rect(0, 0 - 635, 640) mAppBounds=Rect(0, 0 - 1280, 640) mWindowingMode=split-screen-$side mActivityType=$type} s.9}\n" +
        "  taskId=$id: $activity bounds=[0,0][635,640] userId=0 visible=$visible topActivity=ComponentInfo{$activity}\n\n"
    private val background = recorded(1,"secondary","com.arabaos.launcher/com.arabaos.launcher.MainActivity",false) +
        recorded(0,"secondary","com.android.launcher3/.Launcher",false,"home")
    @Test fun confirmsRecordedAndroid9() = assertTrue(ready(recorded(3,"secondary","$music/.Main",true)+recorded(2,"primary","$navi/.Main",true)+background))
    @Test fun recordedOtherAppIsNotSplit() = assertFalse(ready(recorded(3,"secondary","com.android.dialer/.Main",true)+recorded(2,"primary","$navi/.Main",true)+background))
    @Test fun recordedHiddenMusicIsNotSplit() = assertFalse(ready(recorded(3,"secondary","$music/.Main",false)+recorded(2,"primary","$navi/.Main",true)+background))
}
