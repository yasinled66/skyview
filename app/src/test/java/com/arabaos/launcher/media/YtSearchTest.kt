package com.arabaos.launcher.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YtSearchTest {
    private val page = "<script>var ytInitialData = {\"contents\":[" +
        "{\"videoRenderer\":{\"videoId\":\"9n3xmlI0vbE\",\"title\":{\"runs\":[{\"text\":\"Birinci; şarkı\"}]},\"ownerText\":{\"runs\":[{\"text\":\"Kanal\"}]},\"lengthText\":{\"simpleText\":\"5:11\"}}}," +
        "{\"videoRenderer\":{\"videoId\":\"9n3xmlI0vbE\",\"title\":{\"runs\":[{\"text\":\"Yinelenen\"}]}}}," +
        "{\"videoRenderer\":{\"videoId\":\"kisa\",\"title\":{\"runs\":[{\"text\":\"Bozuk kimlik\"}]}}}," +
        "{\"videoRenderer\":{\"videoId\":\"4QQisl6jqQg\",\"title\":{\"simpleText\":\"Canlı\"}}}]};</script>"

    @Test fun readsVideosFromTheSearchPage() {
        assertEquals(listOf(Track("9n3xmlI0vbE", "Birinci; şarkı", "Kanal", "5:11"), Track("4QQisl6jqQg", "Canlı", "", "")), YtSearch.parse(page))
        assertEquals(emptyList<Track>(), YtSearch.parse("<html>onay sayfası</html>"))
        assertEquals(emptyList<Track>(), YtSearch.parse("var ytInitialData = {bozuk;</script>"))
    }

    @Test fun libraryKeepsOrderWithoutDuplicates() {
        val a = Track("aaaaaaaaaaa", "A\tsekme", "k", "1:00"); val b = Track("bbbbbbbbbbb", "B", "", "")
        val list = MediaLibrary.first(MediaLibrary.first(listOf(a), b, 30), a, 30)
        assertEquals(listOf(a.id, b.id), list.map { it.id })
        assertEquals("A sekme", MediaLibrary.decode(MediaLibrary.encode(list)).first().title)
        assertEquals(b, MediaLibrary.decode(MediaLibrary.encode(list))[1])
        assertEquals(listOf(b.id), MediaLibrary.toggled(list, a).map { it.id })
        assertEquals(emptyList<Track>(), MediaLibrary.decode(null))
    }

    @Test fun nextAndPreviousStayInTheList() {
        assertEquals(1, PlayOrder.step(3, 0, 1, false) { 0 })
        assertNull(PlayOrder.step(3, 2, 1, false) { 0 })
        assertNull(PlayOrder.step(3, 0, -1, false) { 0 })
        assertNull(PlayOrder.step(3, -1, 1, false) { 0 })
        assertEquals(2, PlayOrder.step(3, 1, 1, true) { 1 })
        assertEquals(0, PlayOrder.step(3, 1, 1, true) { 0 })
    }
}
