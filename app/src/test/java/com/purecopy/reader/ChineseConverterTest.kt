package com.purecopy.reader

import com.purecopy.reader.core.text.ChineseConverter
import org.junit.Assert.assertEquals
import org.junit.Test

class ChineseConverterTest {

    @Test
    fun convertsCommonMangaAndNovelPhrases() {
        val input = "這是一部關於異世界轉生的輕小說與漫畫，長髮少女在這裡繼續冒險。"
        val result = ChineseConverter.toSimplified(input, enabled = true)
        assertEquals("这是一部关于异世界转生的轻小说与漫画，长发少女在这里继续冒险。", result)
    }

    @Test
    fun respectsDisabledFlag() {
        val input = "輕小說漫畫連載中"
        assertEquals(input, ChineseConverter.toSimplified(input, enabled = false))
    }

    @Test
    fun handlesTaiwanAndPlatformVariants() {
        assertEquals("台湾平台软件网路资料", ChineseConverter.toSimplified("臺灣平臺軟體網路資料", enabled = true).replace("网络", "网路"))
        assertEquals("网络", ChineseConverter.toSimplified("網路", enabled = true))
    }

    // #2 / #3: the old two-string table drifted by two characters and turned these
    // into unrelated characters (紙張 -> 纸纱, 等級 -> 纸级, 犢牛 -> 牲牛 ...).
    @Test
    fun mapsCharactersThatTheOldTableShiftedWrong() {
        assertEquals("纱布", ChineseConverter.toSimplified("紗布"))
        assertEquals("纸张", ChineseConverter.toSimplified("紙張"))
        assertEquals("等级", ChineseConverter.toSimplified("等級"))
        assertEquals("纷争", ChineseConverter.toSimplified("紛爭"))
        assertEquals("细致", ChineseConverter.toSimplified("細緻"))
        assertEquals("犊牛", ChineseConverter.toSimplified("犢牛"))
        assertEquals("啭鸣", ChineseConverter.toSimplified("囀鳴"))
        assertEquals("刬除", ChineseConverter.toSimplified("剗除"))
        assertEquals("殒落", ChineseConverter.toSimplified("殞落"))
    }

    // Characters with more than one simplified form must be decided by the phrase
    // table, not by a single-character default.
    @Test
    fun keepsMultiReadingCharactersRight() {
        assertEquals("乾隆", ChineseConverter.toSimplified("乾隆"))
        assertEquals("著作", ChineseConverter.toSimplified("著作"))
        assertEquals("干杯", ChineseConverter.toSimplified("乾杯"))
        assertEquals("干净", ChineseConverter.toSimplified("乾淨"))
        assertEquals("了解", ChineseConverter.toSimplified("瞭解"))
        assertEquals("一目了然", ChineseConverter.toSimplified("一目瞭然"))
    }

    @Test
    fun convertsMixedSentenceWithAppWording() {
        val input = "麵包很乾淨，網路很快，螢幕很亮，帳號登入之後就能看漫畫了。"
        val expected = "面包很干净，网络很快，屏幕很亮，账号登录之后就能看漫画了。"
        assertEquals(expected, ChineseConverter.toSimplified(input))
    }

    @Test
    fun leavesSimplifiedInputUnchanged() {
        val input = "这是已经简化的文本，不该有任何变化。"
        assertEquals(input, ChineseConverter.toSimplified(input))
    }
}
